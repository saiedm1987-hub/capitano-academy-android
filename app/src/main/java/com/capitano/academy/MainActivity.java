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
    private String lastDebugSummary = null;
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
                    if (webView != null) {
                        runExternalIdScan(webView);
                    }
                };
                mainHandler.postDelayed(retryScanRunnable, 2500);
            }
        });

        webView.setWebChromeClient(new WebChromeClient());
        webView.loadUrl(APP_URL);
    }

    private void runExternalIdScan(WebView view) {
        String js = "(function() {"
            + "try {"
            + "  var found = null;"
            + "  var lsKeys = [];"
            + "  var ssKeys = [];"
            + "  if (window.localStorage) {"
            + "    for (var i = 0; i < localStorage.length; i++) {"
            + "      var k = localStorage.key(i) || '';"
            + "      lsKeys.push(k);"
            + "      var raw = localStorage.getItem(k) || '';"
            + "      if (/parent/i.test(k) && raw && raw.length < 160) {"
            + "        try { var obj = JSON.parse(raw); raw = obj.parent_id || obj.parentId || obj.id || raw; } catch (e) {}"
            + "        var clean = String(raw).replace(/[\"']/g, '').trim();"
            + "        if (clean && !found) found = clean;"
            + "      } else if (!found && /parent_id|parentId/i.test(raw)) {"
            + "        var m = raw.match(/(?:parent_id|parentId)[\"']?\\s*[:=]\\s*[\"']?([^\"',}\\s&]+)/i);"
            + "        if (m && m[1]) found = m[1].trim();"
            + "      }"
            + "    }"
            + "  }"
            + "  if (window.sessionStorage) {"
            + "    for (var j = 0; j < sessionStorage.length; j++) {"
            + "      var sk = sessionStorage.key(j) || '';"
            + "      ssKeys.push(sk);"
            + "      if (!found && /parent/i.test(sk)) {"
            + "        var sv = sessionStorage.getItem(sk) || '';"
            + "        try { var sobj = JSON.parse(sv); sv = sobj.parent_id || sobj.parentId || sobj.id || sv; } catch (e) {}"
            + "        var sclean = String(sv).replace(/[\"']/g, '').trim();"
            + "        if (sclean) found = sclean;"
            + "      }"
            + "    }"
            + "  }"
            + "  var hasCookie = !!(document.cookie && document.cookie.trim() !== '');"
            + "  if (window.CapitanoBridge) {"
            + "    if (window.CapitanoBridge.reportStorageDebug) {"
            + "      window.CapitanoBridge.reportStorageDebug('LS:' + lsKeys.slice(0,5).join(',') + ' | SS:' + ssKeys.slice(0,4).join(',') + ' | C:' + hasCookie);"
            + "    }"
            + "    if (found && window.CapitanoBridge.setExternalId) {"
            + "      window.CapitanoBridge.setExternalId(found);"
            + "    }"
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
                Toast.makeText(MainActivity.this, "Linked ID: " + cleanId, Toast.LENGTH_SHORT).show();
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

        @JavascriptInterface
        public void reportStorageDebug(String summary) {
            if (summary == null || summary.equals(lastDebugSummary)) return;
            lastDebugSummary = summary;
            runOnUiThread(() ->
                Toast.makeText(MainActivity.this, summary, Toast.LENGTH_LONG).show()
            );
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
