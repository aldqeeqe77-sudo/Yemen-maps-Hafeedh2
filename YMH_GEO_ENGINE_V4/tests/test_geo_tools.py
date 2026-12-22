import gzip, sqlite3, tempfile, unittest, zipfile
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import mbtiles_tool, xyz_audit
PNG = b'\x89PNG\r\n\x1a\n' + b'\x00' * 20

def varint(n):
    out = bytearray()
    while n > 127: out.append((n & 127) | 128); n >>= 7
    out.append(n); return bytes(out)
def field_bytes(number, data): return varint((number << 3) | 2) + varint(len(data)) + data
def field_varint(number, value): return varint(number << 3) + varint(value)
def sample_mvt():
    # One layer named transportation with one empty feature, extent 4096, version 2.
    layer = field_bytes(1, b'transportation') + field_bytes(2, b'') + field_varint(5, 4096) + field_varint(15, 2)
    return field_bytes(3, layer)

class GeoToolsTest(unittest.TestCase):
    def make_flat(self, path, fmt='png', data=PNG):
        db = sqlite3.connect(path)
        db.executescript('CREATE TABLE metadata(name text,value text); CREATE TABLE tiles(zoom_level integer,tile_column integer,tile_row integer,tile_data blob);')
        db.execute('INSERT INTO metadata VALUES(?,?)', ('format', fmt))
        db.execute('INSERT INTO tiles VALUES(2,1,0,?)', (data,)); db.commit(); db.close()
    def test_mbtiles_tms_to_xyz_and_verify(self):
        with tempfile.TemporaryDirectory() as td:
            dbp = Path(td) / 'test.mbtiles'; self.make_flat(dbp)
            out = Path(td) / 'xyz'; m = mbtiles_tool.export_xyz(str(dbp), str(out))
            self.assertEqual(m['tiles_exported'], 1); self.assertTrue((out/'2'/'1'/'3.png').exists())
            self.assertTrue(mbtiles_tool.verify(str(dbp))['ok'])
    def test_vector_mvt_layers_and_export(self):
        with tempfile.TemporaryDirectory() as td:
            dbp = Path(td) / 'vector.mbtiles'; self.make_flat(dbp, 'pbf', gzip.compress(sample_mvt()))
            info = mbtiles_tool.inspect(str(dbp))
            self.assertEqual(info['vector_sample']['layers'][0]['name'], 'transportation')
            self.assertEqual(info['vector_sample']['layers'][0]['feature_count'], 1)
            out = Path(td) / 'pbf_xyz'; m = mbtiles_tool.export_xyz(str(dbp), str(out), vector=True)
            self.assertEqual(m['tile_kind'], 'vector MVT/PBF'); self.assertTrue((out/'2'/'1'/'3.pbf').exists())
    def test_normalized_schema(self):
        with tempfile.TemporaryDirectory() as td:
            dbp = Path(td) / 'normalized.mbtiles'; db = sqlite3.connect(dbp)
            db.executescript('CREATE TABLE metadata(name text,value text); CREATE TABLE images(tile_id text,tile_data blob); CREATE TABLE map(zoom_level integer,tile_column integer,tile_row integer,tile_id text);')
            db.execute("INSERT INTO metadata VALUES('format','png')"); db.execute('INSERT INTO images VALUES(?,?)', ('abc', PNG)); db.execute('INSERT INTO map VALUES(2,1,0,?)', ('abc',)); db.commit(); db.close()
            self.assertEqual(mbtiles_tool.inspect(str(dbp))['schema'], 'normalized')
            self.assertTrue(mbtiles_tool.verify(str(dbp))['ok'])
    def test_xyz_audit_and_zip(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td) / 'tiles'; p = root/'1'/'0'/'1.png'; p.parent.mkdir(parents=True); p.write_bytes(PNG)
            r = xyz_audit.audit(root); self.assertTrue(r['ok']); self.assertEqual(r['tile_count'], 1)
            zp = Path(td) / 'tiles.zip'
            with zipfile.ZipFile(zp, 'w') as z: z.write(p, '1/0/1.png')
            with zipfile.ZipFile(zp) as z: self.assertIsNone(z.testzip())
    def test_invalid_xyz_coordinate(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td); p = root/'1'/'2'/'0.png'; p.parent.mkdir(parents=True); p.write_bytes(PNG)
            self.assertFalse(xyz_audit.audit(root)['ok'])

if __name__ == '__main__': unittest.main()
