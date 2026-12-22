# YEMEN MAPS HAFEEDH — ALPINEQUEST EDITION

## Project structure
- `app/index.html`: unified Arabic RTL web application, preserving the supplied interface and adding a local IndexedDB file library.
- `app/aq-web-bridge.js`: format classification and WebBridge contract.
- `resources/alpinequest_original/`: complete previously extracted APK tree, preserving internal paths, filenames, original APK and indexes.
- `docs/Index_original_reference.html`: untouched copy of the supplied source HTML.
- `docs/COMPATIBILITY_MATRIX.md`: implemented vs pending functionality.
- `tests/SMOKE_TESTS.md`: manual verification plan.

## Run
Open `app/index.html` in a modern browser. For reliable GPS and browser storage permissions, serve it from localhost or HTTPS. The supplied HTML still references third-party CDN assets for Leaflet, Font Awesome, MathJax, JSZip, QR code and fonts; therefore this build is not yet a fully air-gapped/offline single-file distribution.

## Data handling
The new local file library stores imported files as Blob records in IndexedDB and restores the list after reopening. It does not falsely claim that MBTiles, GeoTIFF, SHP or RMAP are rendered. Their full readers remain separate engineering tasks. Keep sidecar files together for Shapefile datasets (`.shp`, `.shx`, `.dbf`, `.prj`, optional `.cpg`).

## Original APK resources
All APK entries are retained under `resources/alpinequest_original/APK_Extracted/`, along with the original APK and the prior file indexes. DEX files remain byte-for-byte Android bytecode; browsers cannot execute them.

## Civilian-use boundary
The integrated web interface suppresses the supplied prototype's artillery/ballistic UI entry points. This project is for civilian mapping, navigation, GIS data management, tracks, waypoints and offline map storage.
