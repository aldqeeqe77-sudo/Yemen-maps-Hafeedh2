'use strict';

const assert = require('node:assert/strict');
const assistantModule = require('../android/app/src/main/assets/js/local-map-assistant.js');

function mapStub() {
  return {
    zoom: 10,
    center: { lat: 15.3, lng: 44.2 },
    getCenter() { return this.center; },
    getZoom() { return this.zoom; },
    setView(center, zoom) {
      this.center = { lat: center[0], lng: center[1] };
      this.zoom = zoom;
    }
  };
}

async function run() {
  assert.deepEqual(assistantModule.parseCoordinates('15.25, 44.5'), [15.25, 44.5]);
  assert.deepEqual(assistantModule.parseCoordinates('١٥٫٢٥، ٤٤٫٥'), [15.25, 44.5]);
  assert.equal(assistantModule.parseCoordinates('95, 44'), null);
  assert.match(assistantModule.normalizeArabic('إحداثيات المدرسة'), /احداثيات المدرسه/);

  const map = mapStub();
  const assistant = assistantModule.createAssistant({
    getMap: () => map,
    getBridge: () => null,
    getActiveMapId: () => null,
    getActiveMapFormat: () => 'png',
    getImportedMaps: () => [{ name: 'خريطة المدينة', format: 'png', tileCount: 100 }],
    getSavedItems: () => [{ name: 'مدرسة النور', coordinate: [15.5, 44.6] }]
  });
  const pointResult = await assistant.ask('أين مدرسة النور؟');
  assert.match(pointResult.text, /مدرسة النور/);
  assert.deepEqual(map.center, { lat: 15.5, lng: 44.6 });

  const coordinateResult = await assistant.ask('انتقل إلى 15.25, 44.5');
  assert.deepEqual(coordinateResult.coordinate, [15.25, 44.5]);
  assert.deepEqual(map.center, { lat: 15.25, lng: 44.5 });

  const rasterResult = await assistant.ask('ما اسم المكان هنا؟');
  assert.match(rasterResult.text, /Raster/);
  const mapsResult = await assistant.ask('كم عدد الخرائط المستوردة؟');
  assert.match(mapsResult.text, /خريطة المدينة/);

  const vectorMap = mapStub();
  let vectorTileReads = 0;
  const vectorAssistant = assistantModule.createAssistant({
    getMap: () => vectorMap,
    getBridge: () => ({
      getTileFormat: () => 'pbf',
      getTileBase64: () => vectorTileReads++ === 0 ? Buffer.from([1]).toString('base64') : ''
    }),
    getActiveMapId: () => 'offline_vector',
    getActiveMapFormat: () => 'pbf',
    getSavedItems: () => [],
    decoder: {
      maybeGunzip: async bytes => bytes,
      decodeTile: () => [{
        name: 'places',
        extent: 4096,
        features: [{
          properties: { name: 'مدرسة الوحدة', amenity: 'school' },
          geometry: { paths: [[[2048, 2048]]] }
        }]
      }]
    }
  });
  const vectorResult = await vectorAssistant.ask('ابحث عن مدرسة');
  assert.match(vectorResult.text, /مدرسة الوحدة/);
  assert.equal(vectorResult.results.length, 1);
  assert.ok(Number.isFinite(vectorResult.results[0].coordinate[0]));
}

run().then(() => {
  console.log('Offline map assistant tests: PASS');
}).catch(error => {
  console.error(error);
  process.exitCode = 1;
});
