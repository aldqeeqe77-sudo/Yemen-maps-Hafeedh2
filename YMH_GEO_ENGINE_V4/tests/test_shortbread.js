const assert=require('node:assert/strict');
const m=require('../engine/shortbread-gridlayer.js');
function vi(n){const a=[];while(n>127){a.push((n&127)|128);n>>>=7;}a.push(n);return Buffer.from(a);}
function fb(n,b){b=Buffer.from(b);return Buffer.concat([vi((n<<3)|2),vi(b.length),b]);}
function fv(n,v){return Buffer.concat([vi(n<<3),vi(v)]);}
// Point feature: MoveTo(1), delta x=20->10, delta y=40->20.
const geom=Buffer.concat([vi(9),vi(20),vi(40)]);
const feature=Buffer.concat([fv(3,1),fb(4,geom)]);
const layer=Buffer.concat([fb(1,Buffer.from('place')),fb(2,feature),fv(5,4096),fv(15,2)]);
const tile=fb(3,layer);
const layers=m.decodeTile(new Uint8Array(tile));
assert.equal(layers.length,1);
assert.equal(layers[0].name,'place');
assert.equal(layers[0].features.length,1);
assert.equal(layers[0].features[0].type,1);
assert.deepEqual(layers[0].features[0].geometry.paths[0],[[10,20]]);
// Line feature with two points.
const lineGeom=Buffer.concat([vi(9),vi(2),vi(4),vi(10),vi(10),vi(4)]); // (1,2), then +5,+2
const line=m.decodeGeometry(2,new Uint8Array(lineGeom));
assert.deepEqual(line.paths[0],[[1,2],[6,4]]);
console.log('Shortbread/MVT parser tests: PASS');
