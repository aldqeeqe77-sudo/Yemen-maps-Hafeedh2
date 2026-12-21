# Yemen Maps Hafeedh

مشروع خرائط مدني وبحري يحتوي على محرك HTML وعميل Android تجريبي.

## Android

مشروع Android Studio موجود داخل:

```text
YMH_GEO_ENGINE_V4/android/
```

افتح المجلد `android` في Android Studio، ثم نفّذ تشغيل التطبيق على جهاز أو محاكٍ. زر مكتبة الخرائط يفتح منتقي SAF لاختيار ملف `.mbtiles`، ثم يُنقل الملف إلى التخزين الخاص بالتطبيق ويُضاف إلى الخريطة عبر جسر SQLite الأصلي.

```bash
cd YMH_GEO_ENGINE_V4/android
gradle --no-daemon assembleDebug
```

يتطلب البناء Android SDK 35 وJDK 17.

## التحقق

```bash
cd YMH_GEO_ENGINE_V4
python -m unittest discover -s tests -v
node tests/test_shortbread.js
node --check engine/shortbread-gridlayer.js
node --check engine/mbtiles-android-layer.js
```
