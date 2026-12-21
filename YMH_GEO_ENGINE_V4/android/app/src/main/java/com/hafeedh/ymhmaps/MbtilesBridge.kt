package com.hafeedh.ymhmaps

import android.content.Context
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.webkit.JavascriptInterface
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream

/** Android-side MBTiles provider. Files are copied into app-private storage via SAF first. */
class MbtilesBridge(private val activity: Activity) {
    private val context: Context = activity
    private val root = File(context.filesDir, "offline-maps/mbtiles").apply { mkdirs() }
    private val idPattern = Regex("^[A-Za-z0-9_-]{1,80}$")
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
    fun importFromUri(uri: Uri, assetId: String): File {
        require(idPattern.matches(assetId)) { "Invalid asset id" }
        val target = File(root, "$assetId.mbtiles")
        val temp = File(root, "$assetId.tmp")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Cannot open selected MBTiles file" }
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        }
        SQLiteDatabase.openDatabase(temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                buildSet { while (c.moveToNext()) add(c.getString(0)) }
            }
            require("tiles" in tables || ("map" in tables && "images" in tables)) { "Not a supported MBTiles database" }
            db.rawQuery("PRAGMA quick_check", null).use { c ->
                require(c.moveToFirst() && c.getString(0) == "ok") { "SQLite integrity check failed" }
            }
        }
        if (target.exists()) target.delete()
        check(temp.renameTo(target)) { "Could not finalize MBTiles import" }
        return target
    }

    @JavascriptInterface fun getTileBase64(assetId: String, z: Int, x: Int, yXyz: Int): String {
        if (!idPattern.matches(assetId) || z !in 0..22 || x !in 0 until (1 shl z) || yXyz !in 0 until (1 shl z)) return ""
        val file = File(root, "$assetId.mbtiles")
        if (!file.isFile || file.parentFile?.canonicalPath != root.canonicalPath) return ""
        val tmsY = (1 shl z) - 1 - yXyz
        return try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val sql = if (hasTable(db, "tiles")) {
                    "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1"
                } else {
                    "SELECT images.tile_data FROM map JOIN images ON map.tile_id=images.tile_id WHERE map.zoom_level=? AND map.tile_column=? AND map.tile_row=? LIMIT 1"
                }
                db.rawQuery(sql, arrayOf(z.toString(), x.toString(), tmsY.toString())).use { c ->
                    if (c.moveToFirst()) Base64.encodeToString(c.getBlob(0), Base64.NO_WRAP) else ""
                }
            }
        } catch (_: Exception) { "" }
    }

    @JavascriptInterface fun getTileFormat(assetId: String): String {
        if (!idPattern.matches(assetId)) return "png"
        val file = File(root, "$assetId.mbtiles")
        if (!file.isFile) return "png"
        return try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT value FROM metadata WHERE name='format' LIMIT 1", null).use { c ->
                    if (c.moveToFirst()) c.getString(0).lowercase() else "png"
                }
            }
        } catch (_: Exception) { "png" }
    }

    private fun hasTable(db: SQLiteDatabase, name: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)).use { it.moveToFirst() }
}
