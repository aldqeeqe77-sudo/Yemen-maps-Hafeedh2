package com.hafeedh.ymhmaps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    companion object {
        const val REQUEST_IMPORT_MBTILES = 4101
        private const val REQUEST_LOCATION = 4102
    }

    private lateinit var webView: WebView
    private lateinit var mbtilesBridge: MbtilesBridge
    private val importExecutor = Executors.newSingleThreadExecutor()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        webView = WebView(this)
        setContentView(webView)

        mbtilesBridge = MbtilesBridge(this).also { it.webView = webView }
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(true)
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                view.evaluateJavascript("window.YMHRestoreNativeMaps && window.YMHRestoreNativeMaps()", null)
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                android.util.Log.d("YMHWebView", "${consoleMessage.message()} @ ${consoleMessage.sourceId()}:${consoleMessage.lineNumber()}")
                return true
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                callback.invoke(origin, granted, false)
            }
        }
        webView.addJavascriptInterface(mbtilesBridge, "AndroidMbtiles")
        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")

        requestLocationPermission()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMPORT_MBTILES || resultCode != RESULT_OK) return
        val uri = data?.data ?: run {
            Toast.makeText(this, "لم يتم اختيار ملف", Toast.LENGTH_SHORT).show()
            return
        }
        val displayName = queryDisplayName(uri)
        val assetId = "yemen_" + System.currentTimeMillis().toString()
        importExecutor.execute {
            try {
                val imported = mbtilesBridge.importFromUri(uri, assetId, displayName)
                runOnUiThread {
                    webView.evaluateJavascript(
                        "window.YMHAddNativeMBTiles && window.YMHAddNativeMBTiles('$assetId')",
                        null
                    )
                    webView.evaluateJavascript("window.YMHRefreshNativeMaps && window.YMHRefreshNativeMaps()", null)
                    Toast.makeText(this, "تم استيراد: ${imported.name}", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "فشل استيراد MBTiles: ${error.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        importExecutor.shutdown()
        if (this::mbtilesBridge.isInitialized) mbtilesBridge.close()
        if (this::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_LOCATION) {
            val granted = grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            webView.evaluateJavascript(
                "window.YMHLocationPermission = ${granted};",
                null
            )
        }
    }

    private fun requestLocationPermission() {
        val missing = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ).filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing, REQUEST_LOCATION)
        } else {
            webView.evaluateJavascript("window.YMHLocationPermission = true;", null)
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else {
                "خريطة MBTiles"
            }
        } catch (error: Exception) {
            android.util.Log.w("YMHMaps", "Unable to read selected map name", error)
            "خريطة MBTiles"
        } finally {
            cursor?.close()
        }
    }
}
