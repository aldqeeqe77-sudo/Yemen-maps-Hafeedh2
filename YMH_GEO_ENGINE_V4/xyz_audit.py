#!/usr/bin/env python3
"""Validate XYZ tile trees, create SHA-256 inventory and deterministic ZIP."""
import argparse, hashlib, json, zipfile
from pathlib import Path

MAGIC = {'.png': (b'\x89PNG\r\n\x1a\n',), '.jpg': (b'\xff\xd8\xff',),
         '.jpeg': (b'\xff\xd8\xff',), '.webp': (b'RIFF',)}

def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as f:
        for block in iter(lambda: f.read(1024 * 1024), b''): h.update(block)
    return h.hexdigest()

def audit(root):
    root = Path(root); records = []; errors = []
    if not root.is_dir(): return {'root': str(root), 'file_count': 0, 'tile_count': 0, 'total_bytes': 0, 'files': [], 'errors': ['Directory does not exist'], 'ok': False}
    for p in sorted(root.rglob('*')):
        if not p.is_file() or p.name == 'SHA256SUMS.json': continue
        rel = p.relative_to(root).as_posix(); suffix = p.suffix.lower()
        if suffix in MAGIC:
            parts = p.relative_to(root).parts
            if len(parts) != 3 or not parts[0].isdigit() or not parts[1].isdigit() or not p.stem.isdigit():
                errors.append(f'Invalid XYZ path: {rel}')
            else:
                z, x, y = map(int, (parts[0], parts[1], p.stem)); limit = 1 << z
                if x >= limit or y >= limit: errors.append(f'Tile coordinate outside zoom range: {rel}')
            with p.open('rb') as f: head = f.read(12)
            valid = (head[:4] == b'RIFF' and head[8:12] == b'WEBP') if suffix == '.webp' else any(head.startswith(s) for s in MAGIC[suffix])
            if not valid: errors.append(f'Image signature mismatch: {rel}')
        records.append({'path': rel, 'size_bytes': p.stat().st_size, 'sha256': digest(p)})
    return {'root': str(root), 'file_count': len(records), 'tile_count': sum(Path(x['path']).suffix.lower() in MAGIC for x in records),
            'total_bytes': sum(x['size_bytes'] for x in records), 'files': records, 'errors': errors, 'ok': not errors}

def main():
    ap = argparse.ArgumentParser(); ap.add_argument('xyz_dir'); ap.add_argument('--zip'); ap.add_argument('--manifest', default='SHA256SUMS.json'); a = ap.parse_args()
    root = Path(a.xyz_dir); result = audit(root)
    if not root.is_dir(): print(json.dumps(result, ensure_ascii=False, indent=2)); return 2
    (root / a.manifest).write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
    if a.zip:
        with zipfile.ZipFile(a.zip, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
            for p in sorted(root.rglob('*')):
                if p.is_file(): z.write(p, p.relative_to(root).as_posix())
        with zipfile.ZipFile(a.zip) as z:
            bad = z.testzip()
            if bad: result['errors'].append('ZIP CRC error: ' + bad); result['ok'] = False
    result.pop('files', None); print(json.dumps(result, ensure_ascii=False, indent=2)); return 0 if result['ok'] else 2
if __name__ == '__main__': raise SystemExit(main())
