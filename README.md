# Yemen Maps Hafeedh

مشروع خرائط مدني يحتوي على واجهة عربية RTL وعميل Android مع خرائط MBTiles محلية.

## Android

مشروع Android Studio ومصدر Kotlin موجودان داخل:

```text
YMH_GEO_ENGINE_V4/android/
```

زر مكتبة الخرائط يفتح منتقي ملفات Android لاختيار `.mbtiles`. يُتحقق من بنية SQLite، ثم يُحفظ الملف في مساحة التطبيق الخاصة وتُقرأ البلاطات مباشرة دون اتصال.

```bash
cd YMH_GEO_ENGINE_V4/android
./gradlew assembleDebug
```

يتطلب البناء Android SDK 35 وJDK 17. يتضمن التطبيق مساعد بحث محلياً للنقاط المحفوظة وخصائص البلاطات المتجهة؛ بلاطات Raster لا تحمل عادةً بيانات نصية قابلة للبحث. زر التراجع يستعيد حتى 30 حالة محفوظة.

الأيقونة تستخدم صورة البوصلة المرفقة.

## التحقق

```bash
cd YMH_GEO_ENGINE_V4
python -m unittest discover -s tests -v
node tests/test_shortbread.js
node tests/test_local_map_assistant.js
node --check engine/shortbread-gridlayer.js
node --check engine/mbtiles-android-layer.js
```
