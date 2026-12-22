# Android integration

Open this `android` directory as an Android Studio project. The published project ZIP includes a Gradle wrapper and a copy of the APK at `android/app-debug.apk`.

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
- Keeps imported databases in app-private storage and restores the most recently active map after restart.

The library button opens Android's Storage Access Framework picker. The layer panel lists imported databases and allows switching between them. Selecting a local map replaces the online base layer.

The local assistant searches saved map annotations and nearby MVT/PBF feature properties. Raster images do not contain searchable feature attributes; the assistant explains this rather than inventing answers. It is an offline local search assistant, not a generative language model.

The Undo button restores up to 30 previous persisted app-state edits, including saved points, tracks, areas, center, zoom, selected base map, and settings. It does not undo file imports, transient panel visibility, or every temporary layer toggle.

## Current limitation

The Android WebView and its JavaScript/CSS dependencies are bundled locally. Internet tile providers still require connectivity; offline use applies to imported MBTiles only. Kotlin compilation and performance on large MBTiles files should be verified by the Android build/device workflow.
