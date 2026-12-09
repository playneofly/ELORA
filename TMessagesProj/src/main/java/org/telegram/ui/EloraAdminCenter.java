package org.telegram.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class EloraAdminCenter {
    private static final String API = "https://elora-api.alirezacxs89.workers.dev";
    private static final String PANEL_URL = API + "/";
    private static final String PANEL_HOST = "elora-api.alirezacxs89.workers.dev";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    private EloraAdminCenter() {}

    public static boolean isAllowed(String value) {
        if (value == null) return false;
        String normalized = value.replace("@", "").trim().toLowerCase();
        return normalized.equals("alrznsb") || normalized.equals("alrznsb3");
    }

    /**
     * Opens the exact same hosted admin website used in a normal browser.
     * Authentication, session cookies, layout and admin actions are all owned by the web panel.
     */
    public static void show(Activity host, String accountUsername) {
        if (host == null || host.isFinishing() || !isAllowed(accountUsername)) return;
        openWebPanel(host);
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static TextView headerButton(Activity host, String label) {
        TextView button = new TextView(host);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setTextSize(22);
        button.setGravity(Gravity.CENTER);
        button.setMinWidth(dp(host, 48));
        button.setPadding(dp(host, 12), 0, dp(host, 12), 0);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        return button;
    }

    private static void openWebPanel(Activity host) {
        Dialog dialog = new Dialog(host);
        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(7, 19, 15));

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(host, 8), 0, dp(host, 8), 0);
        header.setBackgroundColor(Color.rgb(7, 19, 15));

        TextView close = headerButton(host, "×");
        TextView title = new TextView(host);
        title.setText("ELORA Admin Center");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView refresh = headerButton(host, "↻");

        header.addView(close, new LinearLayout.LayoutParams(dp(host, 48), dp(host, 52)));
        header.addView(title, new LinearLayout.LayoutParams(0, dp(host, 52), 1));
        header.addView(refresh, new LinearLayout.LayoutParams(dp(host, 48), dp(host, 52)));

        WebView webView = new WebView(host);
        webView.setBackgroundColor(Color.rgb(7, 19, 15));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        if (Build.VERSION.SDK_INT >= 21) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }
        if (Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, false);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleNavigation(host, request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(host, Uri.parse(url));
            }
        });

        root.addView(header, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(host, 52)));
        root.addView(webView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dialog.setContentView(root);
        dialog.setCancelable(true);
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                if (webView.canGoBack()) webView.goBack();
                else dialog.dismiss();
                return true;
            }
            return false;
        });
        dialog.setOnDismissListener(d -> {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
        });

        close.setOnClickListener(v -> dialog.dismiss());
        refresh.setOnClickListener(v -> webView.reload());

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.rgb(7, 19, 15)));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        webView.loadUrl(PANEL_URL);
    }

    private static boolean handleNavigation(Activity host, Uri uri) {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return true;
        if (PANEL_HOST.equalsIgnoreCase(uri.getHost())) return false;
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception ignored) {
        }
        return true;
    }

    public static void checkAnnouncement(Activity host) {
        if (host == null || host.isFinishing()) return;
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(API + "/api/announcement").openConnection();
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(6000);
                connection.setUseCaches(false);
                int status = connection.getResponseCode();
                if (status != 200) return;
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
                String announcement = new JSONObject(body.toString()).optString("announcement", "").trim();
                if (announcement.isEmpty()) return;
                android.content.SharedPreferences prefs = host.getSharedPreferences("elora_announcements", Context.MODE_PRIVATE);
                if (announcement.equals(prefs.getString("last_shown", ""))) return;
                prefs.edit().putString("last_shown", announcement).apply();
                MAIN.post(() -> {
                    if (!host.isFinishing()) new AlertDialog.Builder(host)
                        .setTitle("اطلاعیه ELORA")
                        .setMessage(announcement)
                        .setPositiveButton("متوجه شدم", null)
                        .show();
                });
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }
}
