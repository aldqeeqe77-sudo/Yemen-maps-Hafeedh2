ضع ملف index.html الخاص بك هنا داخل المجلد:
app/src/main/assets/www/index.html

وللعمل بدون إنترنت بالكامل:
1. نزّل ملفات Leaflet وFont Awesome وJSZip وQRCode وخط Cairo داخل:
   app/src/main/assets/www/libs/
2. استبدل روابط CDN في index.html بمسارات محلية مثل: libs/leaflet.js
3. أضف قبل </body> هذا السطر لتفعيل الحفظ المباشر في مجلد التنزيلات وبقاء الشاشة مضاءة:
   <script src="android-bridge-patch.js"></script>
