package io.github.erickfaria.qsobook;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.util.Collections;

public final class MainActivity extends Activity {
    private static final int IMPORT = 1;
    private static final int EXPORT = 2;

    private FrameLayout root;
    private WebView web;
    private LocalNotebook notebook;
    private NotebookDownloads downloads;
    private ValueCallback<Uri[]> upload;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            int lightNavigation = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController controls = getWindow().getInsetsController();
            if (controls != null) {
                controls.setSystemBarsAppearance(night == Configuration.UI_MODE_NIGHT_YES ? 0 : lightNavigation,
                        lightNavigation);
            }
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets padding = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(padding.left, padding.top, padding.right, padding.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::navigateBack);
        }

        downloads = new NotebookDownloads(this, EXPORT, state);
        showMessage(R.string.opening);
        LocalNotebook.open(this).whenComplete((opened, error) -> runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            if (error != null) {
                showMessage(R.string.open_failed);
                return;
            }
            notebook = opened;
            openWebView(state);
        }));
    }

    // The notebook scripts run in a WebView that permits only the local app origin
    // and the opted-in map tiles. External pages open in the system browser.
    @SuppressLint("SetJavaScriptEnabled")
    private void openWebView(Bundle state) {
        WebView view = new WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.setWebViewClient(new NotebookNavigation());
        view.setWebChromeClient(new NotebookChrome());

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptThirdPartyCookies(view, false);
        // The non-secret marker enables the mobile file picker and lets the
        // theme preference survive a new loopback port after process restart.
        cookies.setCookie(notebook.origin, "qsobook-android=1; Path=/; SameSite=Strict");
        cookies.setCookie(notebook.origin, notebook.sessionCookie + "; Path=/; HttpOnly; SameSite=Strict", accepted -> {
            if (isDestroyed() || isFinishing()) {
                view.destroy();
                return;
            }
            if (!accepted) {
                view.destroy();
                showMessage(R.string.open_failed);
                return;
            }
            web = view;
            root.removeAllViews();
            root.addView(web, new FrameLayout.LayoutParams(-1, -1));
            Bundle browserState = state == null ? null : state.getBundle("web");
            if (browserState == null || !notebook.origin.equals(state.getString("origin"))
                    || web.restoreState(browserState) == null) {
                web.loadUrl(notebook.origin + "/");
            }
        });
    }

    private void showMessage(int message) {
        TextView label = new TextView(this);
        label.setText(message);
        label.setGravity(Gravity.CENTER);
        label.setPadding(32, 32, 32, 32);
        root.removeAllViews();
        root.addView(label, new FrameLayout.LayoutParams(-1, -1));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        downloads.saveState(state);
        if (web != null) {
            Bundle browserState = new Bundle();
            web.saveState(browserState);
            state.putBundle("web", browserState);
            state.putString("origin", notebook.origin);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    @SuppressLint("GestureBackNavigation") // API 33+ uses OnBackInvokedDispatcher above.
    public void onBackPressed() {
        navigateBack();
    }

    private void navigateBack() {
        if (web != null && web.canGoBack()) web.goBack();
        else finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri document = result == RESULT_OK && data != null ? data.getData() : null;
        if (document != null && !"content".equals(document.getScheme())) document = null;
        if (request == IMPORT && upload != null) {
            upload.onReceiveValue(document == null ? null : new Uri[]{document});
            upload = null;
        } else if (request == EXPORT) {
            downloads.finish(document);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (web != null) LocalNotebook.IO.execute(() -> CookieManager.getInstance().flush());
    }

    @Override
    protected void onDestroy() {
        if (upload != null) upload.onReceiveValue(null);
        if (web != null) {
            root.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }

    private final class NotebookNavigation extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (notebook.owns(url)) return false;
            if (request.isForMainFrame() && request.hasGesture() && "https".equals(url.getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (ActivityNotFoundException ignored) {
                    // A browser is optional on Android.
                }
            }
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (notebook.owns(url)) return null;
            // The shared app's CSP only permits these tiles after explicit opt-in.
            if (!request.isForMainFrame() && "https".equals(url.getScheme())
                    && "tile.openstreetmap.org".equals(url.getEncodedAuthority())) return null;
            return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
                    Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }
    }

    private final class NotebookChrome extends WebChromeClient {
        @Override
        public boolean onJsPrompt(WebView view, String url, String message, String value, JsPromptResult result) {
            if (!"qsobook:download".equals(message)) return false;
            Uri page = Uri.parse(url);
            if (notebook.owns(page) && "/data".equals(page.getPath())) {
                downloads.prepare(notebook, value);
                result.confirm("");
            } else {
                result.cancel();
            }
            return true;
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (upload != null) upload.onReceiveValue(null);
            upload = callback;
            Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*");
            try {
                startActivityForResult(picker, IMPORT);
            } catch (ActivityNotFoundException error) {
                upload.onReceiveValue(null);
                upload = null;
            }
            return true;
        }
    }
}
