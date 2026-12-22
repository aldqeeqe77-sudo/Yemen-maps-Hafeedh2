# مصادر البيانات المرشحة — حالة التحقق 22 ديسمبر 2026

| البيانات | المصدر | الحجم/الدقة المنشورة | الحالة |
|---|---|---:|---|
| Yemen OSM PBF | https://download.geofabrik.de/asia/yemen-latest.osm.pbf | نحو 41.6 MB | صفحة Geofabrik تعرض الملف المحدث يومياً |
| Yemen Shortbread MBTiles | https://download.geofabrik.de/asia/yemen-shortbread-1.0.mbtiles | نحو 115 MB | حزمة تجريبية متجهة؛ تحتاج MapLibre أو renderer MVT متوافقاً |
| Yemen Shapefile | https://download.geofabrik.de/asia/yemen-latest-free.shp.zip | نحو 98.5 MB | متاح كمصدر للبيانات المتجهة |
| Yemen GeoPackage | https://download.geofabrik.de/asia/yemen-latest-free.gpkg.zip | نحو 101 MB | بديل حديث للبيانات المتجهة |
| Copernicus DEM GLO-30 / GLO-90 | https://dataspace.copernicus.eu/explore-data/data-collections/copernicus-contributing-missions/collections-description/COP-DEM | عالمي، 30m/90m | يتطلب حساباً مسجلاً وصلاحية CCM للتنزيل؛ DSM وليس bare-earth DTM |
| Sentinel-2 | https://dataspace.copernicus.eu/ | بيانات مرئية متعددة الأطياف | يجب اختيار المنتجات حسب تاريخ الالتقاط والغيوم، ثم معالجة mosaics؛ لم تُنزّل هنا |

## قيود مهمة
- بيانات OSM/Shortbread ليست صور أقمار صناعية.
- لا يمكن الادعاء بأن ملف 1 GB يوفّر صوراً فضائية عالمية عالية الدقة؛ يلزم فصل خريطة عالمية عامة منخفضة التفاصيل عن حزم يمنية محلية أكبر.
- Copernicus DEM GLO-30 وGLO-90 هما Digital Surface Model ويشملان المباني والغطاء النباتي؛ لا ينبغي تسميتهما نموذج أرض عارياً.
- شروط الوصول والتنزيل وإعادة التوزيع يجب التحقق منها لكل منتج. توفر المشاهدة لا يعني تلقائياً حق إعادة توزيع ملفات مشتقة.
- حاولت بيئة البناء تنزيل ملف Shortbread مباشرة، لكن اتصال الشبكة في بيئة التنفيذ لم ينجح؛ لذلك لم أدرج أي بيانات غير متحقق من سلامتها أو مصدرها.
