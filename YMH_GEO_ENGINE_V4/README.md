# YEMEN MAPS HAFEEDH — Geo Engine V3 (Development Build)

هذه دفعة تطوير فعلية فوق مشروع HTML السابق. لا تمثل نسخة مطابقة أو مكتملة من AlpineQuest، ولا تدّعي أن كل الصيغ المذكورة أصبحت مدعومة.

## ما أضيف في هذه الدفعة

1. **عارض MVT/PBF أساسي داخل Leaflet** في `engine/shortbread-gridlayer.js`:
   - فك بنية protobuf لطبقات MVT، وقراءة المعالم والهندسة النقطية والخطية والمضلعية.
   - دعم gzip عند توفر `DecompressionStream` في المتصفح.
   - رسم Canvas أساسي مع ألوان افتراضية للطرق والمياه والغطاء النباتي والمباني.
   - إنشاء الطبقة عبر `YMHAddShortbreadLayer(url, style)` أو `L.gridLayer.shortbread(url, options)`.
   - ليس محرك MapLibre ولا يطبق كل مواصفات Shortbread أو أنماطها أو التسميات/الرموز المتقدمة.

2. **مسار قراءة MBTiles مباشر على Android** في `android/.../MbtilesBridge.kt`:
   - يستخدم SQLite الأصلي في Android بدلاً من محاولة تشغيل SQLite داخل المتصفح.
   - استيراد ملف MBTiles من SAF إلى مجلد التطبيق الخاص والتحقق من `quick_check`.
   - قراءة البلاطات باستخدام TMS row conversion ودعم مخطط `tiles` والمخطط `map/images`.
   - طبقة JavaScript في `engine/mbtiles-android-layer.js` تعرض Raster وتستخدم عارض MVT للبلاطات المتجهة.
   - يتطلب دمج Kotlin داخل مشروع Android فعلي وتسجيل `addJavascriptInterface`؛ ملف HTML وحده لا يملك هذا الجسر.

3. **تحديث واجهة HTML**:
   - شريط علوي بأزرار مكتبة الخرائط المحلية، مركز الخرائط والطبقات، والإعدادات.
   - زرا التكبير والتصغير على يسار الخريطة في المنتصف.
   - تضمين ملفات محرك MVT محلياً بمسارات نسبية داخل الحزمة.

4. الاحتفاظ بأدوات Python من V2 لفحص MBTiles وتصدير XYZ وفحص XYZ وإنشاء ZIP وSHA-256.

## التشغيل والاختبار

```bash
python -m unittest discover -s tests -v
node tests/test_shortbread.js
node --check engine/shortbread-gridlayer.js
node --check engine/mbtiles-android-layer.js
```

الاختبارات الحالية: 5 اختبارات Python على قواعد صغيرة اصطناعية + اختبار JavaScript لبنية MVT النقطية والخطية. لا تختبر هذه المجموعة كل مزودي MBTiles أو كل أنماط Shortbread.

## ربط Android

في Activity بعد إنشاء WebView:

```kotlin
webView.settings.javaScriptEnabled = true
val mbtilesBridge = MbtilesBridge(this)
webView.addJavascriptInterface(mbtilesBridge, "AndroidMbtiles")
```

استخدم Storage Access Framework لاختيار ملف `.mbtiles`، ثم نفّذ من Activity:

```kotlin
val imported = mbtilesBridge.importFromUri(selectedUri, "yemen_base")
```

في HTML بعد تحميل الخريطة:

```javascript
YMHAddNativeMBTiles('yemen_base');
```

يجب استخدام نفس كائن `MbtilesBridge` المسجل في WebView عند الاستيراد والقراءة. في تطبيق حقيقي يُنشأ مرة واحدة ويُحتفظ به في Activity. لا تُعرّض مسارات ملفات عشوائية إلى JavaScript.

لإضافة MVT من خادم/مجلد XYZ:

```javascript
YMHAddShortbreadLayer('./vector/{z}/{x}/{y}.pbf');
```

## ما لا يزال غير مكتمل

- لا يوجد APK Android جاهز في هذه الحزمة، ولم يتم بناء أو اختبار Kotlin على جهاز فعلي.
- جسر Android هو مصدر Kotlin يحتاج دمجاً وبناءً داخل Android Studio. لا يعمل عند فتح HTML مباشرة في متصفح عادي.
- عارض MVT أساسي، وليس محرك Shortbread كامل المواصفات أو بديل MapLibre؛ لا توجد معالجة متقدمة للـ sprites/fonts/symbol placement/line patterns/filters/expressions.
- قارئ GeoTIFF/BigTIFF وLZW/Deflate والإسقاطات لم ينفذ.
- قارئ SHP/SHX/DBF/PRJ/CPG لم ينفذ.
- قارئ RMAP لم ينفذ لغياب مواصفة موثوقة.
- لم تُضمّن صور أقمار صناعية حقيقية لليمن أو DEM أو حزمة عالمية. لا توجد ملفات بيانات جغرافية حقيقية في هذا الإصدار.
- لم تُزل جميع اعتمادات CDN من HTML؛ تشغيل الصفحة مستقلة تماماً عن الإنترنت غير مثبت.
- لم يُجر اختبار Android حقيقي أو اختبار أداء على بيانات كبيرة.

## السلامة والنطاق

المشروع مخصص للخرائط وGIS والملاحة المدنية وإدارة النقاط والمسارات. لا يُعاد تفعيل وحدات حساب الرماية أو توجيه الأسلحة من النموذج السابق.


## V4 — compact interface and duplicate cleanup (2026-12-22)

- Replaced the oversized legacy top action strip with three compact primary controls: local map library, map/layer center, and settings.
- Kept GPS, waypoints, and field tools in a smaller right-side rail. The duplicate layer entry was removed from that rail.
- Kept zoom +/− centered on the left edge, with smaller touch targets and safe-area spacing.
- Hid the old standalone library launcher and legacy full-width toolbar to avoid duplicate entry points and screen obstruction.
- Added responsive portrait/landscape sizing and scroll limits for modal content.
- Suppressed legacy weapon/fire-control launchers; this build is scoped to civilian mapping/GIS.

This is a UI/layout update, not a claim that all AlpineQuest features or all GIS readers are complete. Android device testing is still required.
