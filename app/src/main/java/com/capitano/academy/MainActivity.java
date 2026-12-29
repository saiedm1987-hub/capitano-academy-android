package com.capitano.academy;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.util.Base64;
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
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.onesignal.Continue;
import com.onesignal.OneSignal;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private FrameLayout offlineOverlay;
    private boolean hasMainFrameError = false;
    private static final String APP_URL = "https://capitano-academy.saiedm1987.workers.dev";
    private String currentExternalId = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable retryScanRunnable;
    private Runnable autoRetryRunnable;

    private static final String LOGO_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAKAAAACgCAYAAACLz2ctAAAABHNCSVQICAgIfAhkiAAAAAlwSFlz" +
        "AAALEgAACxIB0t1+/AAAABl0RVh0U29mdHdhcmUAd3d3Lmlua3NjYXBlLm9yZ5vuPBoAAB3XSURB" +
        "VHic7Z15fBvVtf9/ZpY0u9iyLMuyvMS7bIeQOAnZCBgKBCgUer/2toX3pS20lFJKW9q3Xyv0vR9a" +
        "aN9CKW2BtqWFLS0UEpYASQgECBCO48S7LMuSZa/Wkiat9P6RHEvWki3ZliWb8369eOQ8c86Zs2fm" +
        "zDnnnHMuoVEZNoK2AJuBscBlYBrQDxgP9AP9gUHA967NNoBtwFbgNuAs4D/Ac8A/tW06p60f2XbS" +
        "2p9sm8/WzWvXN6ZtW38M2L2F7P8P2Ah8qI109Vbe2LzK0ZzAnfL65vS8vG8Z8Iu9uD8v1v889YV+" +
        "bCPrR9v978/7mF890L6C5A9p3pU3Nu99vvXAdtqg99OWeWwD0oEewIeAfYFtwP/XRu4AegF9G9v9" +
        "HNgE/I62v7b6b9p6P7bO6u//SntuE/B77Z21X9vG38BmsvunAduAM+R9A9gP+AnwHWC+tp68N5X9" +
        "R2k7T97f0fbGZvefTdtfWf//9T8HdgG78p67l/K20fZf13+WfG7K5zbK5220ZfRreZ8lWzZgW3b/" +
        "uW3P9G68m+xZ8Z8F1Z+fAnfR9te3vM/v61p9z57LniOfI9+bXfW3O4XzB9qg77L79gWWA3+gLSP9" +
        "G/P/S6g97bYFpI8B/YEvZfddD5wInAr8QVsWUHfW77D7P87WOfb9f3X6S0N/AnYFvghcC+wPfEfb" +
        "G/F+zR8Ab9GWWXb/LcDhwI+By+U9V2gN2B/4EnALbVk/0K5PyPtbgK8Dv6Rto0VbX/W7gZ8Cv6Rt" +
        "iSgW7Cffu/N+nnyufvJgNfA9YI7V/yvAtba8P6A/8D36p9V+8mD6fFvIvx3YSn7Z5bXn/gX4OW0Z" +
        "vN8fOOnKx50/V3X+ZfN75N+vD7VntgX4XvY89Ibe92/83XpW/A39I/pA/6z0R7a/m+SzoB/wn06/" +
        "W6p/L/l3Uf2Z7Bnpz7bnwH8WdH/859P7WfGfhWpOf/m3bAnvA7+g/Z0Un4Xqf6/0T8T86v/7gM3A" +
        "b2hffgL4Y7v6uS8g8F/bZ8XfMhP8Kq6WfI2gGjMFrgSgBvR7wXgVb0BfAnSArwC4G2ggXyv4AnAm" +
        "0Ag8AFwCNAKrgf/bK9b3gOtoW3f2C/gLcL29v770XU379f83wOfk65v0v4v8fVvYbygby99/gXzd" +
        "6b9Rvv9P8vX18vXPyvdXy/uK/D3gBfI+B/yL/AAs/3/D3v+/5Gsm/7vI18by/UnyNUK+7gXytYl8" +
        "fSbfW8jXHPI9v7m8r6Uff9pG8rWIvLeQfA8h/+fP2b+P/b6P/ZfVb8N+b4U8b+XfXv628L8vX1P7" +
        "z/p2bT/760H/N/R16v+Kvk/ov1/W6f+K/X1/6O+u/V9Wz+rfU57216F/E/1fyN/lXy95PzrfX9fR" +
        "/YfI197yt5e8H5rvv+U5N9r7v2F/r7XnrX7a6meN/f6T7LmvP/sD7bmsD9t/B9r1Z3/R3v8gWz7X" +
        "/rPttmD/reC6vT3bLvtvs70f2/7N8v2S7b8gP8n9X8jX7P6/y092v8pPfn/K7nd7v4O9f6u934z3" +
        "Z897Fv9Z8M8Wqj8f2v39bX/e/r0t34f9G7H7n8pPPp3KTrL7/yrvR9i9Z8j7fvbffV7aI+yvI/2d" +
        "pWc8bXmPZ/t7Sfs7S7/n6f600/3eU0/7u1I949U/XvX96p6K39f++1p97/P4fevPvM/r686+C888" +
        "b36v/H55GvX9Xb9v3WfP9S+Zf/v38vfmfcT76Cve17/qffQr3jfyPfV/lff6vP6W+S9fS/uS6X0k" +
        "9V3rN8N3Z37f37YHeo+fNf/e61v0b0U/37b7T7In27PlS9ufC/66D38u+G91T8V/X/T/Zt3T1S/U" +
        "L7z97f9C/9Y91S/Uz6uPUP/U9X+D/q16VPy3/G92T+Uv7q6+X8fva9v79b69b/P4ff/E7vun9T//" +
        "7YmE67C9VAAAAABJRU5ErkJggg==";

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
        root.setBackgroundColor(Color.parseColor("#0f2a1d"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0f2a1d"));
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        offlineOverlay = createOfflineOverlay();
        offlineOverlay.setVisibility(View.GONE);
        root.addView(offlineOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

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
                    hideOfflineOverlay();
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
                        mainHandler.post(() -> showOfflineOverlay(view));
                    }
                }
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                if (failingUrl != null && failingUrl.startsWith(APP_URL)) {
                    hasMainFrameError = true;
                    mainHandler.post(() -> showOfflineOverlay(view));
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient());
        if (isNetworkAvailable()) {
            webView.loadUrl(APP_URL);
        } else {
            hasMainFrameError = true;
            showOfflineOverlay(webView);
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

    private FrameLayout createOfflineOverlay() {
        float density = getResources().getDisplayMetrics().density;

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#0f2a1d"));
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout mainContainer = new LinearLayout(this);
        mainContainer.setOrientation(LinearLayout.VERTICAL);
        mainContainer.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams containerParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        int topMargin = (int) (48 * density);
        containerParams.setMargins(0, topMargin, 0, 0);
        mainContainer.setLayoutParams(containerParams);

        // 1. شعار الأكاديمية: أولوية لـ drawable/ic_capitano_logo، ثم Base64، ثم شارة احتياطية
        Bitmap decodedByte = null;
        int logoResId = getResources().getIdentifier("ic_capitano_logo", "drawable", getPackageName());
        if (logoResId != 0) {
            decodedByte = BitmapFactory.decodeResource(getResources(), logoResId);
        }
        if (decodedByte == null) {
            try {
                byte[] decodedString = Base64.decode(LOGO_BASE64, Base64.DEFAULT);
                decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
            } catch (Exception ignored) {
            }
        }

        int logoSize = (int) (170 * density);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(logoSize, logoSize);
        logoParams.bottomMargin = (int) (12 * density);

        if (decodedByte != null) {
            ImageView logoView = new ImageView(this);
            logoView.setImageBitmap(decodedByte);
            logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mainContainer.addView(logoView, logoParams);
        } else {
            TextView fallbackBadge = new TextView(this);
            fallbackBadge.setText("CAPITANO\nACADEMY");
            fallbackBadge.setTextColor(Color.parseColor("#15472a"));
            fallbackBadge.setTextSize(14f);
            fallbackBadge.setTypeface(null, Typeface.BOLD);
            fallbackBadge.setGravity(Gravity.CENTER);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(Color.parseColor("#F5C518"));
            badgeBg.setStroke((int) (3f * density), Color.WHITE);
            fallbackBadge.setBackground(badgeBg);
            mainContainer.addView(fallbackBadge, logoParams);
        }

        // 2. اسم الأكاديمية بالإنجليزية
        TextView brandText = new TextView(this);
        brandText.setText("Capitano Academy");
        brandText.setTextColor(Color.WHITE);
        brandText.setTextSize(26f);
        brandText.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        brandText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        brandParams.bottomMargin = (int) (4 * density);
        mainContainer.addView(brandText, brandParams);

        // 3. عبارة "في انتظار الاتصال بالإنترنت..."
        TextView waitingText = new TextView(this);
        waitingText.setText("...في انتظار الاتصال بالإنترنت");
        waitingText.setTextColor(Color.parseColor("#A5D6A7"));
        waitingText.setTextSize(14f);
        waitingText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams waitingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        waitingParams.bottomMargin = (int) (28 * density);
        mainContainer.addView(waitingText, waitingParams);

        // 4. بطاقة "تعذر الاتصال بالإنترنت" السفلية
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int cardPad = (int) (20 * density);
        card.setPadding(cardPad, cardPad, cardPad, cardPad);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#FFFDF7"));
        cardBg.setCornerRadius(18f * density);
        cardBg.setStroke((int) (2f * density), Color.parseColor("#1B5E20"));
        card.setBackground(cardBg);

        TextView cardHeaderBrand = new TextView(this);
        cardHeaderBrand.setText("Capitano Academy");
        cardHeaderBrand.setTextColor(Color.parseColor("#2E7D32"));
        cardHeaderBrand.setTextSize(13f);
        cardHeaderBrand.setTypeface(null, Typeface.BOLD);
        card.addView(cardHeaderBrand);

        TextView title = new TextView(this);
        title.setText("تعذر الاتصال بالإنترنت");
        title.setTextColor(Color.parseColor("#1B5E20"));
        title.setTextSize(18f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, (int) (4 * density), 0, 0);
        card.addView(title);

        TextView msg = new TextView(this);
        msg.setText("تعذر تسجيل الدخول حالياً بسبب انقطاع الإنترنت. بيانات الدخول المحفوظة لم تتغير — يرجى مراجعة الاتصال بالإنترنت ثم الضغط على إعادة المحاولة.");
        msg.setTextColor(Color.parseColor("#333333"));
        msg.setTextSize(14f);
        msg.setPadding(0, (int) (10 * density), 0, (int) (16 * density));
        card.addView(msg);

        Button retryBtn = new Button(this);
        retryBtn.setText("إعادة المحاولة");
        retryBtn.setTextColor(Color.WHITE);
        retryBtn.setTextSize(15f);
        retryBtn.setTypeface(null, Typeface.BOLD);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#1B5E20"));
        btnBg.setCornerRadius(10f * density);
        retryBtn.setBackground(btnBg);
        retryBtn.setOnClickListener(v -> {
            if (isNetworkAvailable()) {
                hasMainFrameError = false;
                if (webView != null) {
                    webView.loadUrl(APP_URL);
                }
            } else {
                Toast.makeText(this, "لا يوجد اتصال بالإنترنت بعد", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(retryBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (46 * density)
        ));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        int margin = (int) (20 * density);
        cardParams.setMargins(margin, margin, margin, margin);
        mainContainer.addView(card, cardParams);

        overlay.addView(mainContainer);
        return overlay;
    }

    private void showOfflineOverlay(WebView view) {
        if (isFinishing() || isDestroyed()) return;
        if (view != null) {
            view.stopLoading();
        }
        if (offlineOverlay != null) {
            offlineOverlay.setVisibility(View.VISIBLE);
            offlineOverlay.setElevation(200f);
            offlineOverlay.setTranslationZ(200f);
            offlineOverlay.bringToFront();
        }
        startAutoRetry();
    }

    private void hideOfflineOverlay() {
        if (offlineOverlay != null) {
            offlineOverlay.setVisibility(View.GONE);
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
                        hasMainFrameError = false;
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
