package com.capitano.academy;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.onesignal.Continue;
import com.onesignal.OneSignal;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private static final String APP_URL = "https://capitano-academy.saiedm1987.workers.dev";
    private String currentExternalId = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable retryScanRunnable;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String oneSignalAppId = BuildConfig.ONESIGNAL_APP_ID;
        if (oneSignalAppId != null && !oneSignalAppId.trim().isEmpty()) {
            OneSignal.initWithContext(this, oneSignalAppId.trim());
            OneSignal.getNotifications().requestPermission(false, Continue.none());
        }

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new CapitanoBridge(), "CapitanoBridge");

        webView.setWebViewClient(new WebViewClient() {
            private boolean handleExternalUrl(String url) {
                if (url == null) return false;
                if (url.startsWith("whatsapp://") || url.contains("api.whatsapp.com") || url.contains("wa.me/")) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        startActivity(intent);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(MainActivity.this, "واتساب غير مثبت على الجهاز", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                return false;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleExternalUrl(request.getUrl().toString());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternalUrl(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                runExternalIdScan(view);

                if (retryScanRunnable != null) {
                    mainHandler.removeCallbacks(retryScanRunnable);
                }
                retryScanRunnable = () -> {
                    if (webView != null && currentExternalId == null) {
                        runExternalIdScan(webView);
                    }
                };
                mainHandler.postDelayed(retryScanRunnable, 2000);
            }
        });

        webView.setWebChromeClient(new WebChromeClient());
        webView.loadUrl(APP_URL);
    }

    private void runExternalIdScan(WebView view) {
        String js = "(function() {"
            + "try {"
            + "  var found = null;"
            + "  var keys = ['parent_id', 'parentId', 'capitano_parent_id', 'user_id', 'userId'];"
            + "  var storages = [localStorage, sessionStorage];"
            + "  for (var s = 0; s < storages.length && !found; s++) {"
            + "    var st = storages[s];"
            + "    if (!st) continue;"
            + "    for (var i = 0; i < keys.length; i++) {"
            + "      var v = st.getItem(keys[i]);"
            + "      if (v && String(v).trim() !== '') { found = String(v).trim(); break; }"
            + "    }"
            + "    if (found) break;"
            + "    for (var j = 0; j < st.length; j++) {"
            + "      var k = st.key(j) || '';"
            + "      var raw = st.getItem(k) || '';"
            + "      if (/parent/i.test(k) && raw && raw.length < 120) {"
            + "        try { var obj = JSON.parse(raw); raw = obj.parent_id || obj.parentId || obj.id || raw; } catch (e) {}"
            + "        var cleanKeyVal = String(raw).replace(/[\"']/g, '').trim();"
            + "        if (cleanKeyVal) { found = cleanKeyVal; break; }"
            + "      }"
            + "      if (/parent_id|parentId/i.test(raw)) {"
            + "        var m = raw.match(/(?:parent_id|parentId)[\"']?\\s*[:=]\\s*[\"']?([^\"',}\\s&]+)/i);"
            + "        if (m && m[1]) { found = m[1].trim(); break; }"
            + "      }"
            + "    }"
            + "  }"
            + "  if (found && window.CapitanoBridge && window.CapitanoBridge.setExternalId) {"
            + "    window.CapitanoBridge.setExternalId(found);"
            + "  }"
            + "} catch (e) {}"
            + "})();";
        view.evaluateJavascript(js, null);
    }

    public class CapitanoBridge {
        @JavascriptInterface
        public void setExternalId(String parentId) {
            if (parentId == null) return;
            final String cleanId = parentId.trim();
            if (cleanId.isEmpty() || cleanId.equals(currentExternalId)) return;

            runOnUiThread(() -> {
                currentExternalId = cleanId;
                OneSignal.login(cleanId);
            });
        }

        @JavascriptInterface
        public void clearExternalId() {
            runOnUiThread(() -> {
                if (currentExternalId != null) {
                    currentExternalId = null;
                    OneSignal.logout();
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (retryScanRunnable != null) {
            mainHandler.removeCallbacks(retryScanRunnable);
        }
        super.onDestroy();
    }
}
