package com.superwallpapersolar.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public class MainActivity extends Activity {
    public static final String PREFS_NAME = "super_wallpaper_solar_prefs";
    public static final String KEY_CONFIG = "wallpaper_config_json";
    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("intent:")) {
                    openPickerInternal();
                    return true;
                }
                return false;
            }
        });

        webView.addJavascriptInterface(new WallpaperBridge(), "AndroidWallpaper");
        webView.loadUrl("file:///android_asset/index.html");
        setContentView(webView);
    }

    private void openPickerInternal() {
        runOnUiThread(() -> {
            try {
                Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
                intent.putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(MainActivity.this, SolarWallpaperService.class)
                );
                startActivity(intent);
            } catch (ActivityNotFoundException e1) {
                try {
                    Intent chooser = new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER);
                    startActivity(chooser);
                } catch (ActivityNotFoundException e2) {
                    Toast.makeText(
                        MainActivity.this,
                        "هذا الجهاز لا يفتح منتقي الخلفية المتحركة مباشرة.",
                        Toast.LENGTH_LONG
                    ).show();
                }
            }
        });
    }

    public class WallpaperBridge {
        @JavascriptInterface
        public void openSystemLiveWallpaperPicker(String configJson) {
            saveConfig(configJson);
            openPickerInternal();
        }

        @JavascriptInterface
        public void applyLiveWallpaper(String configJson) {
            openSystemLiveWallpaperPicker(configJson);
        }

        private void saveConfig(String configJson) {
            if (configJson == null) return;
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            prefs.edit().putString(KEY_CONFIG, configJson).apply();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
