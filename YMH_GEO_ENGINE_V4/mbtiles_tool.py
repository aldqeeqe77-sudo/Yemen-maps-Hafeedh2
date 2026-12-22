#!/usr/bin/env python3
"""Inspect, verify and export raster/vector MBTiles using Python's stdlib."""
from __future__ import annotations
import argparse, gzip, hashlib, json, os, sqlite3, sys
from pathlib import Path

REQUIRED = {'zoom_level', 'tile_column', 'tile_row'}

def sha256_file(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for block in iter(lambda: f.read(1024 * 1024), b''):
            h.update(block)
    return h.hexdigest()

def open_db(path):
    if not os.path.isfile(path):
        raise FileNotFoundError(path)
    uri = Path(path).resolve().as_uri() + '?mode=ro'
    db = sqlite3.connect(uri, uri=True)
    db.row_factory = sqlite3.Row
    tables = {r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    if 'tiles' in tables:
        cols = {r[1] for r in db.execute('PRAGMA table_info(tiles)')}
        if not REQUIRED.union({'tile_data'}).issubset(cols):
            db.close(); raise ValueError('The tiles table is missing required MBTiles columns')
        schema = 'flat'
    elif {'map', 'images'}.issubset(tables):
        map_cols = {r[1] for r in db.execute('PRAGMA table_info(map)')}
        image_cols = {r[1] for r in db.execute('PRAGMA table_info(images)')}
        if not {'zoom_level','tile_column','tile_row','tile_id'}.issubset(map_cols) or not {'tile_id','tile_data'}.issubset(image_cols):
            db.close(); raise ValueError('Unsupported normalized MBTiles schema')
        schema = 'normalized'
    else:
        db.close(); raise ValueError('SQLite database is not a recognized MBTiles tiles or map/images schema')
    return db, tables, schema

def metadata(db):
    try: return {r['name']: r['value'] for r in db.execute('SELECT name,value FROM metadata')}
    except sqlite3.Error: return {}

def tile_query(schema):
    if schema == 'flat':
        return 'SELECT zoom_level,tile_column,tile_row,tile_data FROM tiles'
    return ('SELECT map.zoom_level,map.tile_column,map.tile_row,images.tile_data '
            'FROM map JOIN images ON map.tile_id=images.tile_id')

def _read_varint(buf, pos):
    value = shift = 0
    while pos < len(buf):
        b = buf[pos]; pos += 1
        value |= (b & 0x7f) << shift
        if not b & 0x80: return value, pos
        shift += 7
        if shift > 63: raise ValueError('Invalid protobuf varint')
    raise ValueError('Truncated protobuf varint')

def _skip_wire(buf, pos, wire):
    if wire == 0: return _read_varint(buf, pos)[1]
    if wire == 1: return pos + 8
    if wire == 2:
        n, pos = _read_varint(buf, pos); return pos + n
    if wire == 5: return pos + 4
    raise ValueError(f'Unsupported protobuf wire type: {wire}')

def _fields(buf):
    pos = 0
    while pos < len(buf):
        key, pos = _read_varint(buf, pos)
        field, wire = key >> 3, key & 7
        if field == 0: raise ValueError('Invalid protobuf field number 0')
        start = pos
        if wire == 2:
            n, pos = _read_varint(buf, pos); end = pos + n
            if end > len(buf): raise ValueError('Truncated protobuf field')
            yield field, wire, buf[pos:end]; pos = end
        elif wire == 0:
            val, pos = _read_varint(buf, pos); yield field, wire, val
        else:
            pos = _skip_wire(buf, pos, wire)
            if pos > len(buf): raise ValueError('Truncated protobuf field')
            yield field, wire, buf[start:pos]

def inspect_mvt(data):
    """Read MVT top-level layer names and feature counts; not a renderer."""
    raw = data
    if raw[:2] == b'\x1f\x8b': raw = gzip.decompress(raw)
    layers = []
    for field, wire, payload in _fields(raw):
        if field != 3 or wire != 2: continue
        name = None; features = 0; extent = None; version = None
        for lf, lw, value in _fields(payload):
            if lf == 1 and lw == 2: name = value.decode('utf-8', 'replace')
            elif lf == 2 and lw == 2: features += 1
            elif lf == 5 and lw == 0: extent = value
            elif lf == 15 and lw == 0: version = value
        layers.append({'name': name, 'feature_count': features, 'extent': extent, 'version': version})
    return {'compressed_gzip': raw is not data, 'layers': layers}

def inspect(path):
    db, tables, schema = open_db(path); md = metadata(db)
    rows = db.execute(f'SELECT zoom_level,COUNT(*) n,MIN(tile_column) minx,MAX(tile_column) maxx,MIN(tile_row) minrow,MAX(tile_row) maxrow FROM ({tile_query(schema)}) GROUP BY zoom_level ORDER BY zoom_level').fetchall()
    fmt = str(md.get('format', '')).lower()
    total = sum(r['n'] for r in rows)
    result = {'file': Path(path).name, 'size_bytes': os.path.getsize(path), 'sha256': sha256_file(path),
              'schema': schema, 'metadata': md, 'tables': sorted(tables), 'tile_format': fmt or 'unspecified',
              'tile_count': total, 'zoom_levels': [dict(r) for r in rows]}
    if fmt in ('pbf', 'mvt'):
        sample = db.execute(tile_query(schema) + ' LIMIT 1').fetchone()
        result['vector_sample'] = inspect_mvt(sample['tile_data']) if sample else {'layers': []}
    db.close(); return result

def verify(path):
    db, tables, schema = open_db(path)
    check = [r[0] for r in db.execute('PRAGMA quick_check')]
    fk = [dict(r) for r in db.execute('PRAGMA foreign_key_check')]
    db.close()
    info = inspect(path)
    errors = []
    if check != ['ok']: errors.append('SQLite quick_check failed: ' + '; '.join(check))
    if fk: errors.append('SQLite foreign_key_check found violations')
    if info['tile_count'] == 0: errors.append('MBTiles contains no tile records')
    return {'ok': not errors, 'errors': errors, 'sqlite_quick_check': check, 'foreign_key_violations': fk, **info}

def export_xyz(src, dst, overwrite=False, vector=False):
    info = inspect(src); fmt = info['tile_format']
    is_vector = fmt in ('pbf', 'mvt')
    if is_vector != vector:
        raise ValueError('Tile format does not match requested export type (use --vector for PBF/MVT)')
    if is_vector: ext = 'pbf'
    else:
        ext = {'jpg':'jpg','jpeg':'jpg','png':'png','webp':'webp'}.get(fmt)
        if not ext: raise ValueError(f'Unsupported raster MBTiles tile format: {fmt}')
    out = Path(dst)
    if out.exists() and any(out.iterdir()) and not overwrite: raise FileExistsError(f'{dst} is not empty; use --overwrite')
    out.mkdir(parents=True, exist_ok=True)
    db, _, schema = open_db(src); count = 0
    for r in db.execute(tile_query(schema) + ' ORDER BY zoom_level,tile_column,tile_row'):
        z, x, tms_y, data = r; y = (1 << z) - 1 - tms_y
        target = out / str(z) / str(x); target.mkdir(parents=True, exist_ok=True)
        (target / f'{y}.{ext}').write_bytes(data); count += 1
    db.close()
    manifest = {'source': Path(src).name, 'source_sha256': info['sha256'], 'metadata': info['metadata'],
                'format': ext, 'tiles_exported': count, 'scheme': 'XYZ', 'row_conversion': 'TMS to XYZ',
                'tile_kind': 'vector MVT/PBF' if is_vector else 'raster',
                'generated_by': 'YEMEN MAPS HAFEEDH MBTiles tools'}
    (out / 'tileset-manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
    return manifest

def main():
    ap = argparse.ArgumentParser(description=__doc__); sub = ap.add_subparsers(dest='cmd', required=True)
    for cmd in ('inspect','verify'):
        q = sub.add_parser(cmd); q.add_argument('mbtiles')
    for cmd in ('export-xyz','export-vector-xyz'):
        q = sub.add_parser(cmd); q.add_argument('mbtiles'); q.add_argument('output'); q.add_argument('--overwrite', action='store_true')
    a = ap.parse_args()
    try:
        if a.cmd == 'inspect': result = inspect(a.mbtiles)
        elif a.cmd == 'verify': result = verify(a.mbtiles)
        else: result = export_xyz(a.mbtiles, a.output, a.overwrite, vector=(a.cmd == 'export-vector-xyz'))
        print(json.dumps(result, ensure_ascii=False, indent=2)); return 0 if result.get('ok', True) else 2
    except Exception as e:
        print(f'ERROR: {e}', file=sys.stderr); return 2
if __name__ == '__main__': sys.exit(main())
