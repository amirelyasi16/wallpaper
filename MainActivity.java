package ir.wallpaper.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.webkit.WebViewAssetLoader;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;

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
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void save(String b64, String name) {
                try {
                    byte[] data = Base64.decode(b64, Base64.DEFAULT);
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Wallpaper");
                    ContentResolver cr = getContentResolver();
                    Uri u = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    try (OutputStream o = cr.openOutputStream(u)) { o.write(data); }
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "ذخیره نشد", Toast.LENGTH_SHORT).show());
                }
            }
        }, "AndroidSave");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    @Override public void onBackPressed() {
        // let the page handle Escape-like back: close detail/sheet if open
        web.evaluateJavascript("(function(){var d=document.getElementById('det'),l=document.getElementById('list'),u=document.getElementById('upd'),s=document.getElementById('sheet');"
            + "if(s&&s.classList.contains('open')){A.sx();return 1}if(l&&l.classList.contains('open')){A.lx();return 1}"
            + "if(u&&u.classList.contains('open')){A.updx();return 1}if(d&&d.classList.contains('open')){A.close();return 1}return 0})()",
            r -> { if (!"1".equals(r)) finish(); });
    }
}
