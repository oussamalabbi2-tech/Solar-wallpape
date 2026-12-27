# Keep JavaScript bridge methods used by index.html
-keepclassmembers class com.superwallpapersolar.app.MainActivity$WallpaperBridge {
    @android.webkit.JavascriptInterface <methods>;
}
