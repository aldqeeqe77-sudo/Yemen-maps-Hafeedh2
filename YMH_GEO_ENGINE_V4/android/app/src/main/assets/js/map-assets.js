(function(root) {
  'use strict';

  const iconNames = [
    'acco_alpinehut', 'acco_bnb', 'acco_camping', 'acco_caravan',
    'acco_hostel', 'acco_hotel', 'acco_motel', 'acco_shelter',
    'amen_atm', 'amen_bank', 'amen_bench', 'amen_college',
    'amen_court', 'amen_currencyexchange', 'amen_embassy',
    'tour_citygate'
  ];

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

  root.YMHMapAssets = {
    iconNames: Object.freeze(iconNames.slice()),
    iconUrl: iconUrl,
    createLeafletIcon: createLeafletIcon
  };
})(typeof window !== 'undefined' ? window : globalThis);
