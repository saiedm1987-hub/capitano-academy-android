package com.capitano.academy;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.onesignal.Continue;
import com.onesignal.OneSignal;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private LinearLayout offlineBottomBar;
    private boolean hasMainFrameError = false;
    private boolean isShowingOfflineHtml = false;
    private static final String APP_URL = "https://capitano-academy.saiedm1987.workers.dev";
    private String currentExternalId = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable retryScanRunnable;
    private Runnable autoRetryRunnable;

    private static final String OFFLINE_LOGIN_PREVIEW_HTML =
            "<!DOCTYPE html><html lang='ar' dir='rtl'><head>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1.0'/>"
            + "<style>"
            + "*{box-sizing:border-box;font-family:sans-serif;}"
            + "body{margin:0;background:#eef2ef;color:#1b2e23;min-height:100vh;display:flex;flex-direction:column;}"
            + ".header{background:#15472a;color:#fff;padding:14px 18px;display:flex;align-items:center;justify-content:space-between;}"
            + ".header-title{font-size:18px;font-weight:700;letter-spacing:0.3px;}"
            + ".header-sub{font-size:12px;opacity:0.92;margin-top:3px;}"
            + ".badge{width:52px;height:52px;border-radius:50%;background:radial-gradient(circle,#fff6c2 0%,#f5c518 70%,#b8860b 100%);"
            + "color:#15472a;font-weight:900;font-size:10px;display:flex;align-items:center;justify-content:center;"
            + "border:2px solid #fff;text-align:center;line-height:1.1;box-shadow:0 2px 6px rgba(0,0,0,0.25);}"
            + ".wrap{padding:18px 16px 110px;}"
            + ".card{background:#fff;border-radius:18px;padding:22px;box-shadow:0 6px 20px rgba(0,0,0,0.06);}"
            + ".card-title{font-size:21px;font-weight:700;margin-bottom:18px;color:#15472a;text-align:right;}"
            + ".label{font-size:13px;color:#3f4f46;margin-bottom:6px;font-weight:600;text-align:right;}"
            + ".field{background:#ffffff;border:1px solid #cfd8d3;border-radius:10px;padding:13px 14px;font-size:15px;color:#222;margin-bottom:14px;text-align:right;}"
            + ".row{display:flex;gap:10px;align-items:center;margin-bottom:14px;}"
            + ".btn-show{background:#eef2ef;color:#2c3e33;border-radius:10px;padding:12px 16px;font-size:14px;font-weight:600;}"
            + ".check{font-size:13px;color:#2f4739;margin:8px 0 18px;display:flex;align-items:center;gap:8px;}"
            + ".box{width:18px;height:18px;border-radius:4px;background:#1e63d5;color:#fff;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;}"
            + ".actions{display:flex;justify-content:flex-end;gap:10px;}"
            + ".btn-clear{background:#eff2f0;color:#37473f;border-radius:10px;padding:11px 18px;font-size:14px;font-weight:600;}"
            + ".btn-login{background:#235339;color:#fff;border-radius:10px;padding:11px 24px;font-size:14px;font-weight:700;opacity:0.8;}"
            + "</style></head><body>"
            + "<div class='header'><div><div class='header-title'>CAPITANO ACADEMY</div>"
            + "<div class='header-sub'>تطبيق إدارة قاعدة بيانات الأكاديمية</div></div>"
            + "<div class='badge'>CAPITANO<br/>ACADEMY</div></div>"
            + "<div class='wrap'><div class='card'>"
            + "<div class='card-title'>تسجيل الدخول</div>"
            + "<div class='label'>اسم المستخدم / الكود</div>"
            + "<div class='field'>حساب محفوظ على الجهاز</div>"
            + "<div class='label'>كلمة المرور</div>"
            + "<div class='row'><div class='btn-show'>إظهار</div>"
            + "<div class='field' style='flex:1;margin:0;letter-spacing:3px;'>•••••••••••</div></div>"
            + "<div class='check'><span class='box'>✓</span><span>حفظ بيانات دخولي على هذا الجهاز لتسهيل الدخول لاحقاً</span></div>"
            + "<div class='actions'><div class='btn-clear'>مسح المحفوظ</div><div class='btn-login'>دخول</div></div>"
            + "</div></div></body></html>";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String oneSignalAppId = BuildConfig.ONESIGNAL_APP_ID;
        if (oneSignalAppId != null && !oneSignalAppId.trim().isEmpty()) {
            OneSignal.initWithContext(this, oneSignalAppId.trim());
            OneSignal.getNotifications().requestPermission(false, Continue.none());
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#eef2ef"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#eef2ef"));
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        offlineBottomBar = createOfflineBottomBar();
        offlineBottomBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        barParams.gravity = Gravity.BOTTOM;
        int margin = (int) (14 * getResources().getDisplayMetrics().density);
        barParams.setMargins(margin, margin, margin, margin);
        root.addView(offlineBottomBar, barParams);

        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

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
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && url.startsWith(APP_URL)) {
                    hasMainFrameError = false;
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!hasMainFrameError && url != null && url.startsWith(APP_URL)) {
                    isShowingOfflineHtml = false;
                    hideOfflineBar();
                    stopAutoRetry();
                }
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

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    String failingUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                    if (failingUrl.startsWith(APP_URL)) {
                        hasMainFrameError = true;
                        mainHandler.post(() -> showOfflineBar(view));
                    }
                }
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                if (failingUrl != null && failingUrl.startsWith(APP_URL)) {
                    hasMainFrameError = true;
                    mainHandler.post(() -> showOfflineBar(view));
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient());
        if (isNetworkAvailable()) {
            webView.loadUrl(APP_URL);
        } else {
            hasMainFrameError = true;
            showOfflineBar(webView);
        }
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network network = cm.getActiveNetwork();
            if (network == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            return caps != null && (
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            );
        } else {
            @SuppressWarnings("deprecation")
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnected();
        }
    }

    private LinearLayout createOfflineBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int pad = (int) (14 * getResources().getDisplayMetrics().density);
        bar.setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(14f * getResources().getDisplayMetrics().density);
        bg.setStroke((int) (1.5f * getResources().getDisplayMetrics().density), Color.parseColor("#15472a"));
        bar.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("تعذر الدخول لعدم توفر الإنترنت");
        title.setTextColor(Color.parseColor("#15472a"));
        title.setTextSize(14f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(title);

        TextView msg = new TextView(this);
        msg.setText("يرجى تشغيل الإنترنت وتجربة الدخول مرة لاحقة — بيانات الدخول محفوظة وسيتم الاتصال تلقائياً.");
        msg.setTextColor(Color.parseColor("#37473f"));
        msg.setTextSize(12.5f);
        msg.setPadding(0, (int) (4 * getResources().getDisplayMetrics().density), 0, 0);
        bar.addView(msg);

        return bar;
    }

    private void showOfflineBar(WebView view) {
        if (isFinishing() || isDestroyed()) return;
        if (view != null && !isShowingOfflineHtml) {
            isShowingOfflineHtml = true;
            view.stopLoading();
            view.loadDataWithBaseURL("about:blank", OFFLINE_LOGIN_PREVIEW_HTML, "text/html", "utf-8", null);
        }
        if (offlineBottomBar != null) {
            offlineBottomBar.setVisibility(View.VISIBLE);
            offlineBottomBar.setElevation(200f);
            offlineBottomBar.setTranslationZ(200f);
            offlineBottomBar.bringToFront();
        }
        startAutoRetry();
    }

    private void hideOfflineBar() {
        if (offlineBottomBar != null) {
            offlineBottomBar.setVisibility(View.GONE);
        }
    }

    private void startAutoRetry() {
        stopAutoRetry();
        autoRetryRunnable = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed() || webView == null) return;
                if (hasMainFrameError) {
                    if (isNetworkAvailable()) {
                        isShowingOfflineHtml = false;
                        webView.loadUrl(APP_URL);
                    } else {
                        mainHandler.postDelayed(this, 3000);
                    }
                }
            }
        };
        mainHandler.postDelayed(autoRetryRunnable, 3000);
    }

    private void stopAutoRetry() {
        if (autoRetryRunnable != null) {
            mainHandler.removeCallbacks(autoRetryRunnable);
            autoRetryRunnable = null;
        }
    }

    private void runExternalIdScan(WebView view) {
        String js = "(function() {"
            + "try {"
            + "  var found = null;"
            + "  var storages = [localStorage, sessionStorage];"
            + "  for (var s = 0; s < storages.length && !found; s++) {"
            + "    var st = storages[s];"
            + "    if (!st) continue;"
            + "    var directKeys = ['parent_id', 'parentId', 'capitano_parent_id', 'capitano_parent_login'];"
            + "    for (var k = 0; k < directKeys.length; k++) {"
            + "      var dv = st.getItem(directKeys[k]);"
            + "      if (dv && String(dv).trim() !== '') {"
            + "        try { var dobj = JSON.parse(dv); dv = dobj.parent_id || dobj.parentId || dobj.id || dv; } catch (e) {}"
            + "        found = String(dv).replace(/[\"']/g, '').trim();"
            + "        if (found) break;"
            + "      }"
            + "    }"
            + "    if (found) break;"
            + "    for (var i = 0; i < st.length; i++) {"
            + "      var key = st.key(i) || '';"
            + "      var raw = st.getItem(key) || '';"
            + "      if (/parent_id|parentId/i.test(raw)) {"
            + "        var m = raw.match(/(?:parent_id|parentId)[\"']?\\s*[:=]\\s*[\"']?([^\"',}\\s&]+)/i);"
            + "        if (m && m[1]) { found = m[1].trim(); break; }"
            + "      }"
            + "    }"
            + "  }"
            + "  if (!found && window.localStorage) {"
            + "    var savedLogin = localStorage.getItem('capitano_admin_saved_login');"
            + "    if (savedLogin) {"
            + "      try {"
            + "        var obj = JSON.parse(savedLogin);"
            + "        if (obj && obj.id) found = String(obj.id).trim();"
            + "      } catch (e) {}"
            + "    }"
            + "  }"
            + "  if (!found && document.body) {"
            + "    var el = document.querySelector('[data-parent-id], [data-user-id]');"
            + "    if (el) found = el.getAttribute('data-parent-id') || el.getAttribute('data-user-id');"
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
        stopAutoRetry();
        if (retryScanRunnable != null) {
            mainHandler.removeCallbacks(retryScanRunnable);
        }
        super.onDestroy();
    }
}
