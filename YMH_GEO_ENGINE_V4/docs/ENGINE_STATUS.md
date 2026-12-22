# Engine status — Android V4.1 development snapshot (2026-12-22)

## Implemented in this snapshot
- Python MBTiles inspection/verification and Raster/Vector XYZ export.
- XYZ auditing, SHA-256 manifest and ZIP integrity helper.
- Browser-side MVT protobuf parser and basic Canvas renderer, with Leaflet GridLayer integration for PBF XYZ URLs.
- Android Kotlin SQLite bridge source for direct MBTiles tile reads in a WebView host, including flat and normalized schemas.
- Android Studio project shell with Activity, WebView, SAF import, location permissions and native bridge registration.
- Local SVG POI icon registry added for the native map asset engine. The China coordinate-offset dataset is intentionally not enabled because it is regional and does not apply to Yemen.
- Bundled 41 civilian SVG POI icons, 8 WAV alert assets, and OSM/USGS map definitions for the Android asset engine.
- Added a local Arabic map-query assistant for saved annotations and nearby vector-tile attributes; raster-only content is explicitly not searchable by labels.
- Added bounded Undo history for serialized app-state changes and a launcher icon from the supplied compass image.
- Added a dedicated Save control, Ctrl/Cmd+S, and Ctrl/Cmd+Z shortcuts in the Arabic Android UI.
- Android MBTiles imports are schema-checked, stored privately, listed after restart, and selected as an offline base layer.
- Top toolbar and left-center +/- map zoom controls added to the HTML application.

## Verified here
- 5 Python unit tests pass.
- JavaScript MVT parser and local map-assistant tests pass.
- `node --check` passes for the engine modules and Android map-asset/assistant modules.
- 14 inline script blocks extracted from app/index.html pass `node --check`.
- Required toolbar and zoom element IDs each occur exactly once.
- ZIP integrity is checked after archive creation.

## Not verified / not complete
- Kotlin compilation and Android runtime integration require the GitHub Android build/device workflow.
- No large or real-world MBTiles dataset tested; automated tests use synthetic fixtures.
- MVT renderer does not implement full Shortbread styles or MapLibre behavior.
- GeoTIFF/BigTIFF, SHP family and RMAP readers absent.
- No actual Yemen imagery or DEM tiles included.
- The legacy browser HTML still references online map providers; Android app scripts/styles are bundled locally.
- No offline airplane-mode test and no physical Android device test.
