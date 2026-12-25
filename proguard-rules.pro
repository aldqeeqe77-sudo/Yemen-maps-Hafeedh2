# Keep JavaScript interface methods accessible from WebView
-keepclassmembers class com.yemenmaps.hafeedh.MainActivity$AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepattributes *Annotation*
