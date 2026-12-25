/**
 * جسر توافق تلقائي لربط صفحة HTML بمزايا تطبيق أندرويد الأصلية (AndroidBridge).
 * أضف هذا السطر قبل </body> في ملف index.html:
 * <script src="android-bridge-patch.js"></script>
 */
(() => {
  'use strict';
  if (!window.AndroidBridge || !window.AndroidBridge.isAndroidApp()) return;

  // إبقاء الشاشة مضاءة أثناء الملاحة الميدانية
  try { window.AndroidBridge.setKeepScreenOn(true); } catch (_) {}

  // تحويل دالة تنزيل الملفات (KML/GPX/GeoJSON/CSV) للحفظ مباشرة في مجلد Downloads/YemenMaps
  const originalDownload = window.downloadFileContent;
  window.downloadFileContent = function (filename, content, mimeType) {
    try {
      const encoder = new TextEncoder();
      const bytes = encoder.encode(String(content ?? ''));
      let binary = '';
      for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
      const base64 = btoa(binary);
      const ok = window.AndroidBridge.saveBase64File(filename, mimeType || 'text/plain', base64);
      if (ok) {
        if (typeof window.showNotification === 'function') {
          window.showNotification('تم حفظ الملف في مجلد Downloads/YemenMaps: ' + filename, 'success');
        }
        return;
      }
    } catch (_) {}
    if (typeof originalDownload === 'function') {
      originalDownload(filename, content, mimeType);
    }
  };

  // الاستماع الفوري لتغير حالة الإنترنت (متصل / أوفلاين)
  window.addEventListener('android-connectivity', (ev) => {
    const online = !!(ev.detail && ev.detail.online);
    const netEl = document.getElementById('offlineNetStatus');
    if (netEl) {
      netEl.textContent = online ? 'متصل بالإنترنت' : 'بدون إنترنت (وضع أوفلاين)';
      netEl.style.color = online ? '#34D399' : '#F59E0B';
    }
  });
})();
