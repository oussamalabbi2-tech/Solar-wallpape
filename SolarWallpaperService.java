package com.superwallpapersolar.app;

import android.annotation.SuppressLint;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.nio.charset.StandardCharsets;

public class SolarWallpaperService extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new SolarEngine();
    }

    private class SolarEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private WebView webView;
        private boolean visible = false;
        private boolean pageReady = false;
        private int width = 0;
        private int height = 0;

        private final Runnable drawLoop = new Runnable() {
            @Override
            public void run() {
                if (!visible) return;
                drawFrame();
                handler.postDelayed(this, 33); // Smooth & battery-safe ~30 FPS for live wallpaper engine
            }
        };

        @SuppressLint("SetJavaScriptEnabled")
        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            setTouchEventsEnabled(true);

            webView = new WebView(getApplicationContext());
            // Force software layer so webView.draw(canvas) renders reliably on detached WallpaperService surface
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            webView.setBackgroundColor(Color.BLACK);

            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setAllowFileAccess(true);

            webView.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageFinished(WebView view, String url) {
                    pageReady = true;
                    applySavedConfig();
                    syncModeWithLockState();
                }
            });

            webView.loadUrl("file:///android_asset/index.html?wallpaper=1");
        }

        private void applySavedConfig() {
            if (webView == null || !pageReady) return;
            SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
            String cfg = prefs.getString(MainActivity.KEY_CONFIG, "");
            if (cfg != null && !cfg.isEmpty()) {
                String b64 = Base64.encodeToString(
                    cfg.getBytes(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                );
                webView.evaluateJavascript(
                    "window.SuperWallpaperNative && window.SuperWallpaperNative.applyConfigBase64('" + b64 + "')",
                    null
                );
            }
        }

        private void syncModeWithLockState() {
            if (webView == null || !pageReady) return;
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            String mode = (km != null && km.isKeyguardLocked()) ? "lock" : "home";
            webView.evaluateJavascript(
                "window.SuperWallpaperNative && window.SuperWallpaperNative.setMode('" + mode + "')",
                null
            );
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            this.width = w;
            this.height = h;
            if (webView != null && w > 0 && h > 0) {
                webView.measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
                );
                webView.layout(0, 0, w, h);
            }
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            this.visible = visible;
            handler.removeCallbacks(drawLoop);
            if (visible) {
                if (webView != null) {
                    webView.onResume();
                    webView.resumeTimers();
                }
                applySavedConfig();
                syncModeWithLockState();
                handler.post(drawLoop);
            } else {
                if (webView != null) {
                    webView.onPause();
                }
            }
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            if (webView != null && event != null) {
                try {
                    webView.dispatchTouchEvent(event);
                } catch (Exception ignored) {}
            }
            super.onTouchEvent(event);
        }

        private void drawFrame() {
            if (webView == null || width <= 0 || height <= 0) return;
            SurfaceHolder holder = getSurfaceHolder();
            if (holder == null || holder.getSurface() == null || !holder.getSurface().isValid()) return;
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas != null) {
                    canvas.drawColor(Color.BLACK);
                    webView.draw(canvas);
                }
            } catch (Exception ignored) {
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas);
                    } catch (Exception ignored) {}
                }
            }
        }

        @Override
        public void onDestroy() {
            visible = false;
            handler.removeCallbacks(drawLoop);
            if (webView != null) {
                webView.destroy();
                webView = null;
            }
            super.onDestroy();
        }
    }
}
