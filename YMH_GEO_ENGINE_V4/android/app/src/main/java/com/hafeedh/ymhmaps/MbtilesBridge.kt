package com.hafeedh.ymhmaps

import android.content.Context
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Android-side MBTiles provider. Files are copied into app-private storage via SAF first. */
class MbtilesBridge(private val activity: Activity) {
    private val context: Context = activity
    private val root = File(context.filesDir, "offline-maps/mbtiles").apply { mkdirs() }
    private val mapNames = context.getSharedPreferences("offline_map_names", Context.MODE_PRIVATE)
    private val idPattern = Regex("^[A-Za-z0-9_-]{1,80}$")
    private val openDatabases = ConcurrentHashMap<String, SQLiteDatabase>()
    var webView: android.webkit.WebView? = null

    @JavascriptInterface
    fun openMbtilesPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        activity.runOnUiThread {
            activity.startActivityForResult(intent, MainActivity.REQUEST_IMPORT_MBTILES)
        }
    }

    /** Call from native Activity after ACTION_OPEN_DOCUMENT returns a .mbtiles Uri. */
    fun importFromUri(uri: Uri, assetId: String, displayName: String): File {
        require(idPattern.matches(assetId)) { "Invalid asset id" }
        val target = File(root, "$assetId.mbtiles")
        val temp = File(root, "$assetId.tmp")
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "تعذر فتح الملف المحدد" }
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            SQLiteDatabase.openDatabase(temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = tableNames(db)
                val flatColumns = if ("tiles" in tables) columns(db, "tiles") else emptySet()
                val normalizedMapColumns = if ("map" in tables) columns(db, "map") else emptySet()
                val normalizedImageColumns = if ("images" in tables) columns(db, "images") else emptySet()
                val flat = setOf("zoom_level", "tile_column", "tile_row", "tile_data").all { it in flatColumns }
                val normalized = setOf("zoom_level", "tile_column", "tile_row", "tile_id").all { it in normalizedMapColumns } &&
                    setOf("tile_id", "tile_data").all { it in normalizedImageColumns }
                require(flat || normalized) { "ملف MBTiles لا يحتوي مخطط tiles أو map/images صالحاً" }
                val countTable = if (flat) "tiles" else "map"
                db.rawQuery("SELECT COUNT(*) FROM $countTable", null).use { c ->
                    require(c.moveToFirst() && c.getLong(0) > 0) { "ملف MBTiles لا يحتوي بلاطات" }
                }
                db.rawQuery("PRAGMA quick_check", null).use { c ->
                    require(c.moveToFirst() && c.getString(0) == "ok") { "فشل فحص سلامة قاعدة SQLite" }
                }
            }
            if (target.exists() && !target.delete()) error("تعذر استبدال ملف الخريطة السابق")
            check(temp.renameTo(target)) { "تعذر حفظ الخريطة في مساحة التطبيق" }
            check(mapNames.edit().putString(assetId, displayName.take(240)).commit()) {
                "تعذر حفظ اسم الخريطة"
            }
            return target
        } catch (error: Exception) {
            temp.delete()
            target.delete()
            throw error
        }
    }

    @JavascriptInterface
    fun getImportedMapsJson(): String {
        val result = JSONArray()
        root.listFiles { file -> file.isFile && file.extension.equals("mbtiles", true) }
            ?.sortedBy { it.lastModified() }
            ?.forEach { file ->
                try {
                    val id = file.nameWithoutExtension
                    result.put(readMetadata(openMapDatabase(id, file)).apply {
                        put("id", id)
                        put("name", mapNames.getString(id, file.name))
                    })
                } catch (error: Exception) {
                    Log.e("MbtilesBridge", "Unable to read imported map ${file.name}", error)
                }
            }
        return result.toString()
    }

    @JavascriptInterface
    fun getMapMetadataJson(assetId: String): String {
        val file = mapFile(assetId) ?: return JSONObject().put("error", "الخريطة غير موجودة").toString()
        return try {
            readMetadata(openMapDatabase(assetId, file)).toString()
        } catch (error: Exception) {
            Log.e("MbtilesBridge", "Unable to read map metadata for $assetId", error)
            JSONObject().put("error", "تعذر قراءة بيانات الخريطة").toString()
        }
    }

    @JavascriptInterface
    fun removeImportedMap(assetId: String): Boolean {
        val file = mapFile(assetId) ?: return false
        openDatabases.remove(assetId)?.close()
        val removed = file.delete()
        if (removed) mapNames.edit().remove(assetId).apply()
        return removed
    }

    @JavascriptInterface fun getTileBase64(assetId: String, z: Int, x: Int, yXyz: Int): String {
        if (!idPattern.matches(assetId) || z !in 0..22 || x !in 0 until (1 shl z) || yXyz !in 0 until (1 shl z)) return ""
        val file = mapFile(assetId) ?: return ""
        val tmsY = (1 shl z) - 1 - yXyz
        return try {
            openMapDatabase(assetId, file).let { db ->
                val sql = if (hasFlatTilesTable(db)) {
                    "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1"
                } else {
                    "SELECT images.tile_data FROM map JOIN images ON map.tile_id=images.tile_id WHERE map.zoom_level=? AND map.tile_column=? AND map.tile_row=? LIMIT 1"
                }
                db.rawQuery(sql, arrayOf(z.toString(), x.toString(), tmsY.toString())).use { c ->
                    if (c.moveToFirst()) Base64.encodeToString(c.getBlob(0), Base64.NO_WRAP) else ""
                }
            }
        } catch (error: Exception) {
            Log.w("MbtilesBridge", "Tile read failed for $assetId/$z/$x/$yXyz", error)
            ""
        }
    }

    @JavascriptInterface fun getTileFormat(assetId: String): String {
        if (!idPattern.matches(assetId)) return "png"
        val file = mapFile(assetId) ?: return "png"
        return try {
            openMapDatabase(assetId, file).let { db ->
                db.rawQuery("SELECT value FROM metadata WHERE name='format' LIMIT 1", null).use { c ->
                    if (c.moveToFirst()) c.getString(0).lowercase(Locale.ROOT) else "png"
                }
            }
        } catch (error: Exception) {
            Log.w("MbtilesBridge", "Unable to read tile format for $assetId", error)
            "png"
        }
    }

    private fun hasTable(db: SQLiteDatabase, name: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)).use { it.moveToFirst() }

    private fun mapFile(assetId: String): File? {
        if (!idPattern.matches(assetId)) return null
        val file = File(root, "$assetId.mbtiles")
        return if (file.isFile && file.parentFile?.canonicalPath == root.canonicalPath) file else null
    }

    fun close() {
        openDatabases.values.forEach { database ->
            if (database.isOpen) database.close()
        }
        openDatabases.clear()
    }

    private fun openMapDatabase(assetId: String, file: File): SQLiteDatabase =
        openDatabases.computeIfAbsent(assetId) {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        }

    private fun tableNames(db: SQLiteDatabase): Set<String> =
        db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }

    private fun columns(db: SQLiteDatabase, table: String): Set<String> =
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(1)) }
        }

    private fun hasFlatTilesTable(db: SQLiteDatabase): Boolean =
        hasTable(db, "tiles") &&
            setOf("zoom_level", "tile_column", "tile_row", "tile_data").all { it in columns(db, "tiles") }

    private fun readMetadata(db: SQLiteDatabase): JSONObject {
        val tables = tableNames(db)
        val metadata = mutableMapOf<String, String>()
        if ("metadata" in tables) {
            db.rawQuery("SELECT name,value FROM metadata", null).use { cursor ->
                while (cursor.moveToNext()) {
                    metadata[cursor.getString(0)] = cursor.getString(1) ?: ""
                }
            }
        }
        val schema = if (hasFlatTilesTable(db)) "tiles" else "map"
        val tileCount = db.rawQuery("SELECT COUNT(*) FROM $schema", null).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
        val minZoom = metadata["minzoom"]?.toIntOrNull()
            ?: db.rawQuery("SELECT MIN(zoom_level) FROM $schema", null).use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }
        val maxZoom = metadata["maxzoom"]?.toIntOrNull()
            ?: db.rawQuery("SELECT MAX(zoom_level) FROM $schema", null).use {
                if (it.moveToFirst()) it.getInt(0) else 22
            }
        val bounds = metadata["bounds"]?.takeIf(::isValidBounds) ?: tileBounds(db, schema, minZoom)
        val output = JSONObject()
            .put("format", metadata["format"]?.lowercase(Locale.ROOT) ?: "png")
            .put("minZoom", minZoom.coerceIn(0, 22))
            .put("maxZoom", maxZoom.coerceIn(minZoom.coerceIn(0, 22), 22))
            .put("tileCount", tileCount)
            .put("bounds", bounds ?: JSONObject.NULL)
        metadata["center"]?.split(",")?.takeIf { it.size >= 2 }?.let { parts ->
            val longitude = parts[0].toDoubleOrNull()
            val latitude = parts[1].toDoubleOrNull()
            val zoom = parts.getOrNull(2)?.toIntOrNull()
            if (longitude != null && latitude != null && longitude in -180.0..180.0 && latitude in -90.0..90.0) {
                output.put("center", JSONArray().put(latitude).put(longitude))
                if (zoom != null) output.put("centerZoom", zoom)
            }
        }
        if (!output.has("center") && bounds != null) {
            val values = bounds.split(",").mapNotNull { it.toDoubleOrNull() }
            if (values.size == 4) {
                output.put("center", JSONArray().put((values[1] + values[3]) / 2.0).put((values[0] + values[2]) / 2.0))
            }
        }
        return output
    }

    private fun tileBounds(db: SQLiteDatabase, table: String, zoom: Int): String? {
        if (zoom !in 0..22) return null
        val values = db.rawQuery(
            "SELECT MIN(tile_column),MAX(tile_column),MIN(tile_row),MAX(tile_row) FROM $table WHERE zoom_level=?",
            arrayOf(zoom.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0)) return null
            (0..3).map { cursor.getInt(it) }
        }
        val tileCount = 1 shl zoom
        val westX = values[0].toDouble()
        val eastX = values[1] + 1.0
        val northY = tileCount - 1.0 - values[3]
        val southY = tileCount - values[2].toDouble()
        val west = westX / tileCount * 360.0 - 180.0
        val east = eastX / tileCount * 360.0 - 180.0
        fun latitude(y: Double): Double {
            val n = Math.PI - 2.0 * Math.PI * y / tileCount
            return Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(n)))
        }
        val bounds = "$west,${latitude(southY)},$east,${latitude(northY)}"
        return bounds.takeIf { isValidBounds(it) }
    }

    private fun isValidBounds(value: String): Boolean {
        val bounds = value.split(",").mapNotNull { it.trim().toDoubleOrNull() }
        return bounds.size == 4 && bounds.all { it.isFinite() } &&
            bounds[0] in -180.0..180.0 && bounds[2] in -180.0..180.0 &&
            bounds[1] in -90.0..90.0 && bounds[3] in -90.0..90.0
    }
}
