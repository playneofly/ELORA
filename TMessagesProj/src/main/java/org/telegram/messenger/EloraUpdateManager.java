package org.telegram.messenger;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageInstaller;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class EloraUpdateManager {
    private static final String API = "https://elora-api.alirezacxs89.workers.dev/api/update?versionCode=";
    private static final String PREFS = "elora_update_state";
    private static final String PENDING_URL = "pending_install_url";
    private static volatile long dismissedThisSessionCode = -1;
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    private EloraUpdateManager() {}

    public static void check(Activity activity) {
        if (activity == null || activity.isFinishing() || BuildConfig.DEBUG_VERSION) return;
        AlertDialog checking = new AlertDialog.Builder(activity)
                .setTitle("ELORA")
                .setMessage("در حال بررسی نسخه برنامه…")
                .setCancelable(false)
                .create();
        checking.show();
        checking.setCanceledOnTouchOutside(false);
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                long installedCode;
                if (Build.VERSION.SDK_INT >= 28) {
                    installedCode = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).getLongVersionCode();
                } else {
                    installedCode = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionCode;
                }
                connection = (HttpURLConnection) new URL(API + installedCode).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(6000);
                connection.setUseCaches(false);
                int status = connection.getResponseCode();
                if (status != HttpURLConnection.HTTP_OK) throw new IllegalStateException("Update API HTTP " + status);
                StringBuilder body = new StringBuilder();
                try (InputStream input = connection.getInputStream()) {
                    byte[] buffer = new byte[4096];
                    int count;
                    while ((count = input.read(buffer)) != -1) body.append(new String(buffer, 0, count, java.nio.charset.StandardCharsets.UTF_8));
                }
                JSONObject result = new JSONObject(body.toString());
                boolean blocked = result.optBoolean("blocked", false);
                JSONObject latest = result.optJSONObject("latest");
                main.post(() -> {
                    if (checking.isShowing()) checking.dismiss();
                    if (activity.isFinishing() || (Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) return;
                    if (blocked) {
                        // A blocked or mandatory-update version must remain locked until the update is installed.
                        org.telegram.ui.MainTabsActivity.hideEloraUpdateBubble();
                        String reason = result.optString("reason", "ورژن فعلی برنامه منسوخ شده است لطفا برنامه رو آپدیت کنید.");
                        showBlocked(activity, reason, latest);
                        return;
                    }
                    if (!result.optBoolean("updateAvailable", false) || latest == null) {
                        org.telegram.ui.MainTabsActivity.hideEloraUpdateBubble();
                        return;
                    }
                    try { latest.put("force_update", result.optBoolean("forceUpdate", false)); } catch (Exception ignored) {}
                    long nextCode = latest.optLong("version_code", 0);
                    if (nextCode <= 0 || dismissedThisSessionCode == nextCode) return;
                    showUpdate(activity, latest);
                });
            } catch (Exception error) {
                android.util.Log.w("ELORA-UPDATE", "Update check failed", error);
                main.post(() -> { if (checking.isShowing()) checking.dismiss(); });
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static void showBlocked(Activity activity, String reason, JSONObject latest) {
        if (activity.isFinishing()) return;
        final String downloadUrl = latest == null ? "" : latest.optString("download_url", "");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("نسخه منسوخ شده")
                .setMessage("ورژن فعلی برنامه منسوخ شده است لطفا برنامه رو آپدیت کنید.\\n\\n" + reason)
                .setPositiveButton("دانلود آپدیت", null)
                .setCancelable(false)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnKeyListener((d, keyCode, event) -> keyCode == android.view.KeyEvent.KEYCODE_BACK);
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (downloadUrl.startsWith("https://")) {
                downloadAndInstall(activity, downloadUrl);
            } else {
                Toast.makeText(activity, "نسخه جدید هنوز در پنل منتشر نشده است.", Toast.LENGTH_LONG).show();
            }
        }));
        dialog.show();
    }

    private static void showUpdate(Activity activity, JSONObject latest) {
        if (activity.isFinishing()) return;
        final long nextCode = latest.optLong("version_code", 0);
        final String downloadUrl = latest.optString("download_url", "");
        // Mandatory releases are returned by the API as blocked; this dialog is optional-only.
        String title = latest.optString("title", "نسخه جدید ELORA آماده است");
        String version = latest.optString("version_name", "");
        String changelog = latest.optString("changelog", "");
        String message = (version.isEmpty() ? "" : "نسخه " + version + "\n\n") + changelog;
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("آپدیت", (d, which) -> {
                    if (downloadUrl.startsWith("https://")) startUpdate(activity, downloadUrl);
                    else Toast.makeText(activity, "لینک دانلود نسخه معتبر نیست.", Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("بعداً یادآوری کن", (d, which) -> {
                    dismissedThisSessionCode = nextCode;
                    if (downloadUrl.startsWith("https://")) org.telegram.ui.MainTabsActivity.showEloraUpdateBubble(downloadUrl);
                })
                .setCancelable(true)
                .create();
        dialog.setOnCancelListener(d -> {
            dismissedThisSessionCode = nextCode;
            if (downloadUrl.startsWith("https://")) org.telegram.ui.MainTabsActivity.showEloraUpdateBubble(downloadUrl);
        });
        dialog.show();
    }

    public static void startUpdate(Activity activity, String downloadUrl) {
        if (activity == null || activity.isFinishing() || downloadUrl == null || !downloadUrl.startsWith("https://")) return;
        org.telegram.ui.MainTabsActivity.hideEloraUpdateBubble();
        downloadAndInstall(activity, downloadUrl);
    }

    public static void onActivityResumed(Activity activity) {
        if (activity == null || activity.isFinishing() || Build.VERSION.SDK_INT < 26 || !activity.getPackageManager().canRequestPackageInstalls()) return;
        android.content.SharedPreferences preferences = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String pendingUrl = preferences.getString(PENDING_URL, null);
        if (pendingUrl != null && pendingUrl.startsWith("https://")) {
            preferences.edit().remove(PENDING_URL).apply();
            downloadAndInstall(activity, pendingUrl);
        }
    }

    private static void downloadAndInstall(Activity activity, String downloadUrl) {
        if (activity.isFinishing()) return;
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PENDING_URL, downloadUrl).apply();
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(settings);
            Toast.makeText(activity, "اجازه نصب برنامه را فعال کنید و دوباره روی آپدیت بزنید.", Toast.LENGTH_LONG).show();
            return;
        }

        AlertDialog progress = new AlertDialog.Builder(activity)
                .setTitle("به‌روزرسانی ELORA")
                .setMessage("در حال دانلود نسخه جدید…")
                .setCancelable(false)
                .create();
        progress.show();

        executor.execute(() -> {
            File apk = new File(activity.getCacheDir(), "elora-update.apk");
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(downloadUrl).openConnection();
                connection.setInstanceFollowRedirects(true);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setRequestProperty("User-Agent", "ELORA-Android-Updater");
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) throw new IllegalStateException("Download HTTP " + status);
                long expected = connection.getContentLength();
                if (expected > 300L * 1024L * 1024L) throw new IllegalStateException("APK is too large");
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(apk)) {
                    byte[] buffer = new byte[64 * 1024];
                    int count;
                    long total = 0;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > 300L * 1024L * 1024L) throw new IllegalStateException("APK is too large");
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                }
                installWithPackageInstaller(activity, apk);
                main.post(() -> Toast.makeText(activity, "دانلود کامل شد؛ تأیید نصب را در پنجره اندروید انجام دهید.", Toast.LENGTH_LONG).show());
            } catch (Exception error) {
                android.util.Log.e("ELORA-UPDATE", "Download/install failed", error);
                main.post(() -> {
                    if (!activity.isFinishing()) Toast.makeText(activity, "دانلود یا آماده‌سازی نصب ناموفق بود. دوباره تلاش کنید.", Toast.LENGTH_LONG).show();
                });
            } finally {
                if (connection != null) connection.disconnect();
                main.post(() -> { if (progress.isShowing()) progress.dismiss(); });
            }
        });
    }

    private static void installWithPackageInstaller(Activity activity, File apk) throws Exception {
        PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(activity.getPackageName());
        params.setSize(apk.length());
        int sessionId = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(sessionId);
             FileInputStream input = new FileInputStream(apk);
             java.io.OutputStream output = session.openWrite("elora-update", 0, apk.length())) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            session.fsync(output);
            Intent callback = new Intent(activity, EloraInstallReceiver.class);
            callback.setAction("org.telegram.messenger.ELORA_INSTALL_STATUS");
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(activity, sessionId, callback, flags);
            session.commit(pending.getIntentSender());
        } catch (Exception error) {
            installer.abandonSession(sessionId);
            throw error;
        }
    }
}
