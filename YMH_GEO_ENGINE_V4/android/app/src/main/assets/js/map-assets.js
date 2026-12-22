(function(root) {
  'use strict';

  const iconNames = [
    'acco_alpinehut', 'acco_bnb', 'acco_camping', 'acco_caravan',
    'acco_hostel', 'acco_hotel', 'acco_motel', 'acco_shelter',
    'amen_atm', 'amen_bank', 'amen_bench', 'amen_college',
    'amen_court', 'amen_currencyexchange', 'amen_embassy',
    'tour_citygate', 'transp_lighthouse', 'transp_marina',
    'transp_motorcycle', 'transp_offroad', 'transp_parking',
    'transp_parkingbicycle', 'transp_parkingcar',
    'transp_parkingcarpaid', 'transp_parkingdisabled',
    'transp_port', 'transp_rickshaw', 'transp_scooter',
    'transp_sled', 'transp_slipway', 'transp_snowmobile',
    'transp_subway', 'transp_taxi', 'transp_train',
    'transp_tram', 'transp_walking', 'worship',
    'worship_shinto', 'worship_sikh'
  ];

  const soundNames = [
    'in_1', 'in_2', 'out_1', 'out_2', 'out_3',
    'prox_1', 'prox_2', 'signal_lost'
  ];

  const mapSources = Object.freeze([
    Object.freeze({
      id: 'osm-standard',
      name: 'OpenStreetMap',
      attribution: 'OpenStreetMap contributors',
      url: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
      subdomains: ['a', 'b', 'c'],
      maxZoom: 19
    }),
    Object.freeze({
      id: 'osm-humanitarian',
      name: 'Humanitarian OSM',
      attribution: 'OpenStreetMap contributors',
      url: 'https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png',
      subdomains: ['a', 'b', 'c'],
      maxZoom: 19
    }),
    Object.freeze({
      id: 'opentopo',
      name: 'OpenTopoMap',
      attribution: 'OpenStreetMap contributors',
      url: 'https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png',
      subdomains: ['a', 'b', 'c'],
      maxZoom: 17
    }),
    Object.freeze({
      id: 'usgs-topo',
      name: 'USGS Topo',
      attribution: 'USGS',
      url: 'https://basemap.nationalmap.gov/arcgis/rest/services/USGSTopo/MapServer/tile/{z}/{y}/{x}',
      maxZoom: 16
    })
  ]);

  function baseUrl() {
    if (root.location && root.location.protocol === 'https:' &&
        root.location.hostname === 'appassets.androidplatform.net') {
      return 'https://appassets.androidplatform.net/assets/icons/';
    }
    return 'icons/';
  }

  function iconUrl(name) {
    const key = String(name || '').toLowerCase();
    if (!iconNames.includes(key)) return null;
    return baseUrl() + 'icon_' + key + '.svg';
  }

  function createLeafletIcon(L, name, options) {
    const url = iconUrl(name);
    if (!L || !url) return null;
    const cfg = options || {};
    return L.icon({
      iconUrl: url,
      iconSize: cfg.iconSize || [32, 32],
      iconAnchor: cfg.iconAnchor || [16, 32],
      popupAnchor: cfg.popupAnchor || [0, -28],
      className: cfg.className || 'ymh-map-icon'
    });
  }

  function assetUrl(folder, name) {
    const cleanName = String(name || '').replace(/[^A-Za-z0-9_.-]/g, '');
    if (!cleanName) return null;
    if (root.location && root.location.protocol === 'https:' &&
        root.location.hostname === 'appassets.androidplatform.net') {
      return 'https://appassets.androidplatform.net/assets/' + folder + '/' + cleanName;
    }
    return folder + '/' + cleanName;
  }

  function soundUrl(name) {
    const key = String(name || '').toLowerCase();
    if (!soundNames.includes(key)) return null;
    return assetUrl('sounds', 'sound_' + key + '.wav');
  }

  function playSound(name) {
    const url = soundUrl(name);
    if (!url || !root.Audio) return Promise.reject(new Error('Unsupported sound'));
    const audio = new root.Audio(url);
    return audio.play();
  }

  root.YMHMapAssets = {
    iconNames: Object.freeze(iconNames.slice()),
    iconUrl: iconUrl,
    createLeafletIcon: createLeafletIcon,
    soundNames: Object.freeze(soundNames.slice()),
    soundUrl: soundUrl,
    playSound: playSound,
    mapSources: mapSources
  };
})(typeof window !== 'undefined' ? window : globalThis);
