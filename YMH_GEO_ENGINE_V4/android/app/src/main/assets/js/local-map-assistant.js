(function(root) {
  'use strict';

  const stopWords = new Set([
    'من', 'في', 'على', 'عن', 'الى', 'إلى', 'هو', 'هي', 'ما', 'ماذا',
    'اين', 'أين', 'هل', 'ابحث', 'بحث', 'عن', 'الخريطه', 'الخريطة',
    'قريب', 'قريبة', 'قريباً', 'فضلا', 'لو', 'سمحت', 'اعرض', 'اخبرني',
    'أخبرني', 'موجود', 'توجد', 'الموجودة', 'الموجود'
  ]);

  function normalizeArabic(value) {
    return String(value || '')
      .toLowerCase()
      .replace(/[٠-٩]/g, digit => String('٠١٢٣٤٥٦٧٨٩'.indexOf(digit)))
      .replace(/[أإآ]/g, 'ا')
      .replace(/ى/g, 'ي')
      .replace(/ة/g, 'ه')
      .replace(/[\u064B-\u065F\u0670]/g, '')
      .replace(/[^\p{L}\p{N}.,+\-\s]/gu, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  function tokens(query) {
    return normalizeArabic(query).split(/\s+/).filter(token => token && !stopWords.has(token));
  }

  function parseCoordinates(query) {
    const text = String(query || '')
      .replace(/[٠-٩]/g, digit => String('٠١٢٣٤٥٦٧٨٩'.indexOf(digit)))
      .replace(/٫/g, '.')
      .replace(/،/g, ',');
    const match = text.match(/(-?\d{1,2}(?:\.\d+)?)\s*[,،]\s*(-?\d{1,3}(?:\.\d+)?)/);
    if (!match) return null;
    const lat = Number(match[1]);
    const lng = Number(match[2]);
    if (!Number.isFinite(lat) || !Number.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) return null;
    return [lat, lng];
  }

  function serializeState(state) {
    const copy = JSON.parse(JSON.stringify(state));
    copy.savedAt = 0;
    return JSON.stringify(copy);
  }

  function featureText(properties) {
    return Object.entries(properties || {})
      .filter(([, value]) => ['string', 'number'].includes(typeof value))
      .map(([key, value]) => `${key} ${value}`)
      .join(' ');
  }

  function featureCoordinate(feature, tileX, tileY, zoom, extent) {
    const point = feature && feature.geometry && feature.geometry.paths &&
      feature.geometry.paths[0] && feature.geometry.paths[0][0];
    if (!point) return null;
    const worldSize = 256 * Math.pow(2, zoom);
    const pixelX = tileX * 256 + point[0] / extent * 256;
    const pixelY = tileY * 256 + point[1] / extent * 256;
    const longitude = pixelX / worldSize * 360 - 180;
    const n = Math.PI - 2 * Math.PI * pixelY / worldSize;
    const latitude = 180 / Math.PI * Math.atan(Math.sinh(n));
    return [latitude, longitude];
  }

  async function searchVectorTiles(query, context) {
    const { map, bridge, assetId, decoder } = context;
    if (!map || !bridge || !assetId || !decoder) return [];
    const format = String(bridge.getTileFormat(assetId) || '').toLowerCase();
    if (!['pbf', 'mvt'].includes(format)) return [];

    const zoom = Math.max(0, Math.min(16, Math.floor(map.getZoom())));
    const center = map.getCenter();
    const worldSize = 256 * Math.pow(2, zoom);
    const centerX = Math.floor((center.lng + 180) / 360 * worldSize / 256);
    const sinLat = Math.sin(center.lat * Math.PI / 180);
    const centerY = Math.floor((0.5 - Math.log((1 + sinLat) / (1 - sinLat)) / (4 * Math.PI)) * worldSize / 256);
    const wanted = tokens(query);
    if (!wanted.length) return [];
    const matches = [];

    for (let dy = -1; dy <= 1; dy++) {
      for (let dx = -1; dx <= 1; dx++) {
        const x = centerX + dx;
        const y = centerY + dy;
        if (x < 0 || y < 0 || x >= 2 ** zoom || y >= 2 ** zoom) continue;
        const b64 = bridge.getTileBase64(assetId, zoom, x, y);
        if (!b64) continue;
        const bytes = Uint8Array.from(root.atob(b64), char => char.charCodeAt(0));
        const decoded = await decoder.maybeGunzip(bytes).then(decoder.decodeTile);
        for (const layer of decoded) {
          for (const feature of layer.features || []) {
            const text = normalizeArabic(featureText(feature.properties));
            if (!wanted.some(token => text.includes(token))) continue;
            matches.push({
              name: feature.properties.name || feature.properties.ref || layer.name,
              layer: layer.name,
              coordinate: featureCoordinate(feature, x, y, zoom, layer.extent || 4096)
            });
            if (matches.length >= 12) return matches;
          }
        }
      }
    }
    return matches;
  }

  function createAssistant(context) {
    return {
      async ask(query) {
        const question = String(query || '').trim();
        if (!question) return { text: 'اكتب سؤالاً أو اسماً للبحث عنه.', results: [] };
        const normalized = normalizeArabic(question);
        const map = context.getMap();
        const center = map && map.getCenter();
        const coords = parseCoordinates(question);
        if (coords) {
          if (map) map.setView(coords, Math.max(map.getZoom(), 14));
          return {
            text: `انتقلت إلى الإحداثيات ${coords[0].toFixed(6)}, ${coords[1].toFixed(6)}.`,
            coordinate: coords,
            results: []
          };
        }
        if (/مركز الخريط|موقعي الحالي|احداثيات المركز|احداثيات موقعي/.test(normalized)) {
          return center
            ? { text: `مركز الخريطة: ${center.lat.toFixed(6)}, ${center.lng.toFixed(6)} عند مستوى تكبير ${map.getZoom()}.`, coordinate: [center.lat, center.lng], results: [] }
            : { text: 'الخريطة لم تجهز بعد.', results: [] };
        }
        if (/عدد الخرائط|كم خريط|الخرائط المستورده|الخرائط المستوردة/.test(normalized)) {
          const maps = context.getImportedMaps ? context.getImportedMaps() : [];
          const summary = maps.length
            ? maps.map(item => `${item.name} (${item.format}, ${item.tileCount} بلاطة)`).join('، ')
            : 'لا توجد خرائط مستوردة';
          return { text: `الخرائط المحلية: ${summary}.`, results: maps };
        }

        const queryTokens = tokens(question);
        const saved = (context.getSavedItems() || []).filter(item =>
          queryTokens.some(token => normalizeArabic(item.name).includes(token))
        );
        if (saved.length) {
          const item = saved[0];
          if (item.coordinate && map) map.setView(item.coordinate, Math.max(map.getZoom(), 14));
          return {
            text: `وجدت "${item.name}"${item.folder ? ` ضمن ${item.folder}` : ''}${item.coordinate ? ` عند ${item.coordinate[0].toFixed(6)}, ${item.coordinate[1].toFixed(6)}` : ''}.`,
            results: saved.slice(0, 5)
          };
        }

        const features = await searchVectorTiles(question, {
          map,
          bridge: context.getBridge(),
          assetId: context.getActiveMapId(),
          decoder: context.decoder
        });
        if (features.length) {
          if (features[0].coordinate && map) map.setView(features[0].coordinate, Math.max(map.getZoom(), 14));
          const summary = features.slice(0, 5).map(feature =>
            `${feature.name}${feature.coordinate ? ` (${feature.coordinate[0].toFixed(5)}, ${feature.coordinate[1].toFixed(5)})` : ''}`
          ).join('، ');
          return { text: `نتائج من بلاطات المتجهات المحلية: ${summary}`, results: features };
        }

        if (context.getActiveMapFormat && ['png', 'jpg', 'jpeg', 'webp'].includes(context.getActiveMapFormat())) {
          return {
            text: 'الخريطة النشطة Raster (صورة بلاطات)، ولا تتضمن أسماء أو خصائص قابلة للبحث النصي. أضف نقاطاً محفوظة أو خريطة متجهات PBF/MBTiles لإجراء بحث محلي عنها.',
            results: []
          };
        }
        return {
          text: 'لم أجد هذا الاسم في النقاط المحفوظة أو بيانات الخريطة المتجهة المتاحة حول العرض الحالي. هذا مساعد بحث محلي وليس نموذجاً توليدياً؛ لا يملك بيانات خارج ملفات الخرائط والملاحظات المحفوظة.',
          results: []
        };
      }
    };
  }

  const api = {
    createAssistant,
    normalizeArabic,
    parseCoordinates,
    searchVectorTiles,
    featureCoordinate,
    serializeState
  };
  root.YMHLocalMapAssistant = api;
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(typeof window !== 'undefined' ? window : globalThis);
