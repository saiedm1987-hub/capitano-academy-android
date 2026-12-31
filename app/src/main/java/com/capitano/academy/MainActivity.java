package com.capitano.academy;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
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
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    private ValueCallback<Uri[]> fileUploadCallback;
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;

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

        View contactButton = createContactAdminButton();
        FrameLayout.LayoutParams btnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        btnParams.gravity = Gravity.BOTTOM | Gravity.END;
        float density = getResources().getDisplayMetrics().density;
        btnParams.rightMargin = (int) (14 * density);
        btnParams.bottomMargin = (int) (14 * density);
        root.addView(contactButton, btnParams);

        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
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
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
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
                    hasMainFrameError = true;
                    mainHandler.post(() -> showOfflineOverlay(view));
                }
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                hasMainFrameError = true;
                mainHandler.post(() -> showOfflineOverlay(view));
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams
            ) {
                if (fileUploadCallback != null) {
                    fileUploadCallback.onReceiveValue(null);
                    fileUploadCallback = null;
                }
                fileUploadCallback = filePathCallback;

                Intent intent;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && fileChooserParams != null) {
                    intent = fileChooserParams.createIntent();
                } else {
                    intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("image/*");
                }

                if (intent.getType() == null || intent.getType().isEmpty()) {
                    intent.setType("image/*");
                }

                Intent chooser = Intent.createChooser(intent, "اختر صورة اللاعب");
                try {
                    startActivityForResult(chooser, FILE_CHOOSER_REQUEST_CODE);
                } catch (ActivityNotFoundException e) {
                    if (fileUploadCallback != null) {
                        fileUploadCallback.onReceiveValue(null);
                        fileUploadCallback = null;
                    }
                    Toast.makeText(MainActivity.this, "لا يوجد تطبيق لاختيار الصور", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        if (isNetworkAvailable()) {
            webView.loadUrl(APP_URL);
        } else {
            hasMainFrameError = true;
            showOfflineOverlay(webView);
        }
    }

    private View createContactAdminButton() {
        float density = getResources().getDisplayMetrics().density;
        TextView btn = new TextView(this);
        btn.setText("تواصل مع الإدارة");
        btn.setTextColor(Color.parseColor("#0b2016"));
        btn.setTextSize(12.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(
                (int) (14 * density),
                (int) (9 * density),
                (int) (14 * density),
                (int) (9 * density)
        );
        btn.setElevation(8f);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(999f);
        bg.setColor(Color.parseColor("#E6F5C518"));
        bg.setStroke((int) (1 * density), Color.parseColor("#80FFF3B0"));
        btn.setBackground(bg);

        btn.setOnClickListener(v -> showContactAdminDialog());
        return btn;
    }

    private TextView createPillActionButton(
            String text,
            int bgColor,
            int textColor,
            Integer strokeColor,
            float density,
            View.OnClickListener listener
    ) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(15f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(
                (int) (16 * density),
                (int) (13 * density),
                (int) (16 * density),
                (int) (13 * density)
        );

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(16 * density);
        bg.setColor(bgColor);
        if (strokeColor != null) {
            bg.setStroke((int) (1 * density), strokeColor);
        }
        tv.setBackground(bg);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setOnClickListener(listener);
        return tv;
    }

    private void showContactAdminDialog() {
        if (isFinishing() || isDestroyed()) return;
        float density = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = (int) (22 * density);
        box.setPadding(pad, pad, pad, (int) (18 * density));

        GradientDrawable boxBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#133625"), Color.parseColor("#0b2117")}
        );
        boxBg.setCornerRadius(26 * density);
        boxBg.setStroke((int) (1.2f * density), Color.parseColor("#55F5C518"));
        box.setBackground(boxBg);

        int logoResId = getResources().getIdentifier("ic_capitano_contact_logo", "drawable", getPackageName());
        if (logoResId == 0) {
            logoResId = getResources().getIdentifier("ic_capitano_logo", "drawable", getPackageName());
        }
        Bitmap logoBitmap = (logoResId != 0) ? BitmapFactory.decodeResource(getResources(), logoResId) : null;

        if (logoBitmap != null) {
            FrameLayout logoFrame = new FrameLayout(this);
            int frameSize = (int) (118 * density);
            GradientDrawable frameBg = new GradientDrawable();
            frameBg.setShape(GradientDrawable.OVAL);
            frameBg.setColor(Color.parseColor("#1AFFFFFF"));
            frameBg.setStroke((int) (1.5f * density), Color.parseColor("#77F5C518"));
            logoFrame.setBackground(frameBg);
            logoFrame.setPadding(
                    (int) (10 * density),
                    (int) (10 * density),
                    (int) (10 * density),
                    (int) (10 * density)
            );

            ImageView logoView = new ImageView(this);
            logoView.setImageBitmap(logoBitmap);
            logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logoFrame.addView(logoView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));

            LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(frameSize, frameSize);
            frameParams.bottomMargin = (int) (14 * density);
            box.addView(logoFrame, frameParams);
        }

        TextView nameTv = new TextView(this);
        nameTv.setText("كابتن محمد سعيد");
        nameTv.setTextColor(Color.WHITE);
        nameTv.setTextSize(20f);
        nameTv.setTypeface(null, Typeface.BOLD);
        nameTv.setGravity(Gravity.CENTER);
        box.addView(nameTv);

        TextView roleTv = new TextView(this);
        roleTv.setText("إدارة الأكاديمية");
        roleTv.setTextColor(Color.parseColor("#C8E6D5"));
        roleTv.setTextSize(13f);
        roleTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams roleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        roleParams.topMargin = (int) (2 * density);
        box.addView(roleTv, roleParams);

        TextView phoneTv = new TextView(this);
        phoneTv.setText("01008710617");
        phoneTv.setTextColor(Color.parseColor("#F5C518"));
        phoneTv.setTextSize(15f);
        phoneTv.setTypeface(null, Typeface.BOLD);
        phoneTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams phoneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        phoneParams.topMargin = (int) (4 * density);
        phoneParams.bottomMargin = (int) (18 * density);
        box.addView(phoneTv, phoneParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(scroll)
                .setCancelable(true)
                .create();

        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        actionParams.bottomMargin = (int) (10 * density);

        TextView waBtn = createPillActionButton(
                "تواصل عبر واتساب",
                Color.parseColor("#1DA851"),
                Color.WHITE,
                null,
                density,
                v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/201008710617")));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, "واتساب غير مثبت على الجهاز", Toast.LENGTH_SHORT).show();
                    }
                }
        );
        box.addView(waBtn, actionParams);

        TextView callBtn = createPillActionButton(
                "اتصال هاتفي",
                Color.parseColor("#F5C518"),
                Color.parseColor("#0b2016"),
                null,
                density,
                v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:01008710617")));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, "تعذر فتح تطبيق الاتصال", Toast.LENGTH_SHORT).show();
                    }
                }
        );
        box.addView(callBtn, actionParams);

        TextView closeBtn = createPillActionButton(
                "إغلاق",
                Color.TRANSPARENT,
                Color.parseColor("#D6E8DD"),
                Color.parseColor("#4DFFFFFF"),
                density,
                v -> dialog.dismiss()
        );
        box.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        scroll.addView(box);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int margin = (int) (20 * density);
            window.getDecorView().setPadding(margin, margin, margin, margin);
        }
        dialog.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (fileUploadCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    } else if (data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    }
                }
                fileUploadCallback.onReceiveValue(results);
                fileUploadCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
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

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER);
        int pad = (int) (28 * density);
        container.setPadding(pad, pad, pad, pad);

        Bitmap logoBitmap = null;
        int logoResId = getResources().getIdentifier("ic_capitano_logo", "drawable", getPackageName());
        if (logoResId != 0) {
            logoBitmap = BitmapFactory.decodeResource(getResources(), logoResId);
        }

        int logoSize = (int) (180 * density);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(logoSize, logoSize);
        logoParams.bottomMargin = (int) (18 * density);

        if (logoBitmap != null) {
            ImageView logoView = new ImageView(this);
            logoView.setImageBitmap(logoBitmap);
            logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            container.addView(logoView, logoParams);
        } else {
            TextView fallbackBadge = new TextView(this);
            fallbackBadge.setText("CAPITANO\nACADEMY");
            fallbackBadge.setTextColor(Color.parseColor("#0f2a1d"));
            fallbackBadge.setTextSize(16f);
            fallbackBadge.setTypeface(null, Typeface.BOLD);
            fallbackBadge.setGravity(Gravity.CENTER);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(Color.parseColor("#F5C518"));
            badgeBg.setStroke((int) (3f * density), Color.WHITE);
            fallbackBadge.setBackground(badgeBg);
            container.addView(fallbackBadge, logoParams);
        }

        TextView title = new TextView(this);
        title.setText("Capitano Academy");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34f);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        titleParams.bottomMargin = (int) (14 * density);
        container.addView(title, titleParams);

        TextView message = new TextView(this);
        message.setText("تعذر الدخول بسبب مشكلة عدم الاتصال بالإنترنت. راجع الاتصال بالإنترنت وسيتم الدخول تلقائياً.");
        message.setTextColor(Color.parseColor("#E8F5E9"));
        message.setTextSize(16f);
        message.setGravity(Gravity.CENTER);
        message.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        container.addView(message, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        overlay.addView(container, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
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
        if (fileUploadCallback != null) {
            fileUploadCallback.onReceiveValue(null);
            fileUploadCallback = null;
        }
        super.onDestroy();
    }
}
