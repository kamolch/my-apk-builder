package com.appsstudio.bazar;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.text.TextUtils;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQ_PERMISSIONS = 1001;
    private static final int REQ_FILE_CHOOSER = 1002;
    private static final long MIN_SPLASH_DURATION_MS = 2200L;

    private WebView webView;
    private FrameLayout splashOverlay;
    private ValueCallback<Uri[]> filePathCallback;
    private boolean splashDismissed = false;
    private boolean minSplashElapsed = false;
    private boolean pageLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestSelectedPermissions();

        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        String ua0 = s.getUserAgentString();
        if (ua0 != null) s.setUserAgentString(ua0.replace("; wv", "").replace(" Version/4.0", ""));
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("file:") || u.startsWith("about:") || u.startsWith("data:") || u.startsWith("blob:")) return false;
                try {
                    if (u.startsWith("intent:")) startActivity(Intent.parseUri(u, Intent.URI_INTENT_SCHEME));
                    else startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
                } catch (Exception e) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                String failed = request.getUrl().toString();
                if (!failed.startsWith("http")) return;
                String page = "<html><head><meta name=viewport content=width=device-width,initial-scale=1></head>"
                        + "<body style=font-family:sans-serif;text-align:center;padding:48px_24px;color:#333>"
                        + "<h2>Cannot load this page</h2><p>Check your internet connection and try again.</p>"
                        + "<p><a href=" + TextUtils.htmlEncode(failed) + " style=display:inline-block;padding:12px_28px;border-radius:12px;background:#1E3A8A;color:#fff;text-decoration:none>Try again</a></p>"
                        + "</body></html>";
                view.loadDataWithBaseURL(null, page.replace("_", " "), "text/html", "UTF-8", null);
                pageLoaded = true;
                tryDismissSplash();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageLoaded = true;
                tryDismissSplash();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    List<String> granted = new ArrayList<>();
                    for (String res : request.getResources()) {
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res) && true) granted.add(res);
                        else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res) && false) granted.add(res);
                    }
                    if (!granted.isEmpty()) request.grant(granted.toArray(new String[0]));
                    else request.deny();
                });
            }
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (!true) return false;
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = cb;
                Intent i = params.createIntent();
                try { startActivityForResult(i, REQ_FILE_CHOOSER); return true; }
                catch (Exception e) { filePathCallback = null; return false; }
            }
        });

        root.addView(webView, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        splashOverlay = new FrameLayout(this);
        splashOverlay.setBackgroundColor(Color.parseColor("#1E3A8A"));
        ImageView splashImg = new ImageView(this);
        int splashResId = getResources().getIdentifier("splash_screen", "drawable", getPackageName());
        if (splashResId == 0) splashResId = getResources().getIdentifier("splash_image", "drawable", getPackageName());
        if (splashResId != 0) {
            splashImg.setImageResource(splashResId);
            splashImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            splashOverlay.addView(splashImg, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        ProgressBar spinner = new ProgressBar(this);
        FrameLayout.LayoutParams spBar = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        spBar.bottomMargin = 96;
        splashOverlay.addView(spinner, spBar);

        root.addView(splashOverlay, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        try { NotifyService.schedule(this); new Thread(() -> NotifyService.fetchAndNotify(getApplicationContext())).start(); } catch (Exception e) { }

        webView.loadUrl("file:///android_asset/www/index.html");

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            minSplashElapsed = true;
            tryDismissSplash();
        }, MIN_SPLASH_DURATION_MS);
    }

    private void tryDismissSplash() {
        if (splashDismissed || !minSplashElapsed || !pageLoaded || splashOverlay == null) return;
        splashDismissed = true;
        splashOverlay.animate().alpha(0f).setDuration(350L).withEndAction(() -> splashOverlay.setVisibility(View.GONE)).start();
    }

    private void requestSelectedPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        List<String> candidates = new ArrayList<>();
        candidates.add(Manifest.permission.CAMERA);
        candidates.add(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE);
        candidates.add(Manifest.permission.ACCESS_FINE_LOCATION);
        List<String> missing = new ArrayList<>();
        for (String perm : candidates) {
            if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) missing.add(perm);
        }
        if (!missing.isEmpty()) requestPermissions(missing.toArray(new String[0]), REQ_PERMISSIONS);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}