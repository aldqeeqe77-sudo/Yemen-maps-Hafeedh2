# Android integration

Open this `android` directory as an Android Studio project.

## Build requirements

- JDK 17
- Android SDK 35
- Android Gradle Plugin 8.7.3

## Runtime behavior

`MainActivity` hosts the bundled WebView application, requests location permissions, and registers `MbtilesBridge` as `AndroidMbtiles`.

The bridge:

- Opens MBTiles files through the Storage Access Framework.
- Copies imports into app-private storage.
- Runs `PRAGMA quick_check` before accepting a file.
- Reads flat `tiles` and normalized `map/images` schemas.
- Converts TMS row numbers to Leaflet XYZ coordinates.
- Returns raster and MVT/PBF tile payloads to JavaScript.

The library button in the WebView calls `AndroidMbtiles.openMbtilesPicker()`. After import succeeds, the Activity activates the native MBTiles Leaflet layer.

## Current limitation

The WebView still depends on several CDN resources in the supplied HTML prototype. Android device testing and a full local asset bundle are required before an offline release.
