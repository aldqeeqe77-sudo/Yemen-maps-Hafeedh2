# مشروع أندرويد الاحترافي — خرائط اليمن (حفيظ)

مشروع Android Studio متكامل (Kotlin + Gradle Kotlin DSL + Material 3) جاهز لتحويل واجهة الخرائط `index.html` إلى تطبيق **APK** مستقر مع دعم الأوفلاين وGPS وتصدير الملفات.

## أبرز التحسينات الهندسية المدمجة
- **تشغيل عبر `WebViewAssetLoader`**: يحمّل ملفات التطبيق من `https://appassets.androidplatform.net/` بدلاً من `file://`، مما يضمن عمل `IndexedDB`، `localStorage`، `GPS`، و`Clipboard` بصلاحيات HTTPS كاملة.
- **حفظ الملفات مباشرة في الهاتف (`AndroidBridge.saveBase64File`)**: ملفات `KML` و`GPX` و`GeoJSON` و`CSV` تُحفظ فعلياً في مجلد `Downloads/YemenMaps/` عبر `MediaStore` (يدعم Android 7 حتى Android 15).
- **إدارة GPS ذكية**: طلب صلاحيات الموقع وقت التشغيل + تنبيه مباشر لفتح إعدادات الموقع إذا كان GPS مغلقاً.
- **مراقبة الإنترنت الحية**: شريط تلقائي ينبه عند الانتقال لوضع الأوفلاين وإرسال حدث `android-connectivity` لصفحة الخرائط.
- **استيراد الملفات والصور**: دعم كامل لاختيار ملفات متعددة (`KML`, `KMZ`, `GPX`, `GeoJSON`, `AQX`, `ZIP`, الصور) عبر `onShowFileChooser`.
- **أمان واستقرار**: رفض شهادات SSL غير الموثوقة، منع `Mixed Content`، إبقاء الشاشة مضاءة أثناء الملاحة، شاشة بداية Splash Screen، وتأكيد مزدوج عند الضغط على زر الرجوع للخروج.

## خطوات بناء ملف APK في Android Studio
1. فك ضغط هذا المجلد وافتحه في **Android Studio**.
2. انسخ ملف `index.html` إلى المسار:
   `app/src/main/assets/www/index.html`
3. أضف السطر التالي قبل `</body>` في `index.html`:
   ```html
   <script src="android-bridge-patch.js"></script>
   ```
4. انتظر انتهاء مزامنة Gradle، ثم اختر من القائمة العلوية:
   **Build ← Build Bundle(s) / APK(s) ← Build APK(s)**
5. ستجد ملف APK الجاهز في:
   `app/build/outputs/apk/debug/app-debug.apk`

## ملاحظة حول الأيقونة (`ic_launcher`)
قبل التجميع النهائي، أضف أيقونة تطبيقك من داخل Android Studio:
**انقر بزر الفأرة الأيمن على مجلد `res` ← New ← Image Asset ← Launcher Icons**.

## ملاحظة حول الوضع الأوفلاين الكامل
لضمان فتح التطبيق بدون إنترنت من أول تشغيل، نزّل مكتبات `Leaflet` و`Font Awesome` و`JSZip` و`QRCode` وخط `Cairo` وضعها في `app/src/main/assets/www/libs/` وغيّر روابط `<link>` و`<script>` في `index.html` إلى مسارات محلية.
