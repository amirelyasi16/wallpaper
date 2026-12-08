package ir.wallpaper.app;

import android.Manifest;
import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;

    public class Bridge {
        private int[] screen() {
            DisplayMetrics dm = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(dm);
            return new int[]{Math.min(dm.widthPixels, dm.heightPixels), Math.max(dm.widthPixels, dm.heightPixels)};
        }

        @JavascriptInterface public String deviceInfo() {
            int[] s = screen();
            String model = (Build.MANUFACTURER + " " + Build.MODEL).replace("\"", "");
            return "{\"w\":" + s[0] + ",\"h\":" + s[1] + ",\"model\":\"" + model + "\",\"sdk\":" + Build.VERSION.SDK_INT + "}";
        }

        @JavascriptInterface public String save(String b64, String name) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Wallpaper");
                    ContentResolver cr = getContentResolver();
                    Uri u = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    if (u == null) return "err:insert";
                    try (OutputStream o = cr.openOutputStream(u)) { o.write(data); }
                } else {
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        runOnUiThread(new Runnable() { public void run() {
                            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
                        }});
                        return "perm";
                    }
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Wallpaper");
                    dir.mkdirs();
                    File f = new File(dir, System.currentTimeMillis() + "-" + name);
                    try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
                    MediaScannerConnection.scanFile(MainActivity.this, new String[]{f.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
                }
                return "ok";
            } catch (Throwable e) {
                return "err:" + e.getMessage();
            }
        }

        // target: 0 = home, 1 = lock, 2 = both
        @JavascriptInterface public String setWallpaper(String b64, int target) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (src == null) return "err:decode";
                int[] s = screen();
                float want = (float) s[0] / s[1];
                float have = (float) src.getWidth() / src.getHeight();
                Bitmap bmp = src;
                if (Math.abs(want - have) > 0.01f) {
                    int w = src.getWidth(), h = src.getHeight();
                    if (have > want) { w = Math.round(h * want); } else { h = Math.round(w / want); }
                    bmp = Bitmap.createBitmap(src, (src.getWidth() - w) / 2, (src.getHeight() - h) / 2, w, h);
                }
                WallpaperManager wm = WallpaperManager.getInstance(MainActivity.this);
                if (Build.VERSION.SDK_INT >= 24) {
                    if (!wm.isWallpaperSettingAllowed()) return "blocked";
                    int flags = target == 0 ? WallpaperManager.FLAG_SYSTEM
                            : target == 1 ? WallpaperManager.FLAG_LOCK
                            : (WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                    wm.setBitmap(bmp, null, true, flags);
                } else {
                    wm.setBitmap(bmp);
                }
                return "ok";
            } catch (SecurityException e) {
                return "blocked";
            } catch (Throwable e) {
                return "err:" + e.getMessage();
            }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidSave");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("(function(){var d=document.getElementById('det'),l=document.getElementById('list'),u=document.getElementById('upd'),s=document.getElementById('sheet');"
            + "if(s&&s.classList.contains('open')){A.sx();return 1}if(l&&l.classList.contains('open')){A.lx();return 1}"
            + "if(u&&u.classList.contains('open')){A.updx();return 1}if(d&&d.classList.contains('open')){A.close();return 1}return 0})()",
            new android.webkit.ValueCallback<String>() { public void onReceiveValue(String r) { if (!"1".equals(r)) finish(); } });
    }
}
