package org.telegram.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class EloraAdminCenter {
    private static final String API = "https://elora-api.alirezacxs89.workers.dev";
    private static final String PREFS = "elora_admin_center";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());
    private static Activity activity;
    private static String username;
    private static String token;

    private EloraAdminCenter() {}

    public static boolean isAllowed(String value) {
        if (value == null) return false;
        String normalized = value.replace("@", "").trim().toLowerCase();
        return normalized.equals("alrznsb") || normalized.equals("alrznsb3");
    }

    public static void show(Activity host, String accountUsername) {
        if (host == null || host.isFinishing() || !isAllowed(accountUsername)) return;
        activity = host;
        username = accountUsername.replace("@", "").trim().toLowerCase();
        SharedPreferences prefs = host.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        token = prefs.getString("token_" + username, "");
        if (token.isEmpty()) {
            promptPassword();
        } else {
            request("GET", "/api/admin/me", null, true, result -> showDashboard(), error -> {
                token = "";
                prefs.edit().remove("token_" + username).apply();
                promptPassword();
            });
        }
    }

    private interface Result { void accept(JSONObject value); }
    private interface Failure { void accept(String message); }

    private static void request(String method, String path, JSONObject body, boolean authenticated, Result success, Failure failure) {
        final String sessionToken = token;
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(API + path).openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(12000);
                connection.setUseCaches(false);
                connection.setRequestProperty("Accept", "application/json");
                if (body != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                }
                if (authenticated && sessionToken != null && !sessionToken.isEmpty()) {
                    connection.setRequestProperty("Authorization", "Bearer " + sessionToken);
                }
                if (body != null) {
                    byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
                }
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder text = new StringBuilder();
                if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) text.append(line);
                }
                JSONObject result = text.length() == 0 ? new JSONObject() : new JSONObject(text.toString());
                if (status >= 200 && status < 300) MAIN.post(() -> { if (isAlive()) success.accept(result); });
                else {
                    String message = result.optString("error", "درخواست انجام نشد (HTTP " + status + ")");
                    MAIN.post(() -> { if (isAlive()) failure.accept(message); });
                }
            } catch (Exception error) {
                MAIN.post(() -> { if (isAlive()) failure.accept("ارتباط با سرور برقرار نشد: " + error.getMessage()); });
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private static boolean isAlive() { return activity != null && !activity.isFinishing(); }

    private static JSONObject object(String... pairs) {
        JSONObject value = new JSONObject();
        try { for (int i = 0; i + 1 < pairs.length; i += 2) value.put(pairs[i], pairs[i + 1]); }
        catch (Exception ignored) {}
        return value;
    }

    public static void checkAnnouncement(Activity host) {
        if (host == null || host.isFinishing()) return;
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(API + "/api/announcement").openConnection();
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(6000);
                int status = connection.getResponseCode();
                if (status != 200) return;
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) body.append(line);
                }
                String announcement = new JSONObject(body.toString()).optString("announcement", "").trim();
                if (announcement.isEmpty()) return;
                SharedPreferences prefs = host.getSharedPreferences("elora_announcements", Context.MODE_PRIVATE);
                if (announcement.equals(prefs.getString("last_shown", ""))) return;
                prefs.edit().putString("last_shown", announcement).apply();
                MAIN.post(() -> {
                    if (!host.isFinishing()) new AlertDialog.Builder(host)
                        .setTitle("اطلاعیه ELORA").setMessage(announcement)
                        .setPositiveButton("متوجه شدم", null).show();
                });
            } catch (Exception ignored) {
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private static void promptPassword() {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint("رمز عبور مدیر");
        input.setPadding(36, 24, 36, 24);
        new AlertDialog.Builder(activity)
            .setTitle("ELORA Admin Center")
            .setMessage("ورود مدیر: @" + username)
            .setView(input)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("ورود امن", (dialog, which) -> {
                JSONObject body = new JSONObject();
                try { body.put("username", username); body.put("password", input.getText().toString()); } catch (Exception ignored) {}
                request("POST", "/api/admin/login", body, false, result -> {
                    token = result.optString("token", "");
                    if (token.isEmpty()) { toast("سرور توکن ورود را برنگرداند."); return; }
                    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("token_" + username, token).apply();
                    showDashboard();
                }, EloraAdminCenter::toast);
            }).show();
    }

    private static void showDashboard() {
        if (!isAlive()) return;
        String[] actions = {"انتشار نسخه جدید", "تاریخچه انتشارها", "مسدودسازی نسخه", "رفع مسدودسازی", "اطلاعیه عمومی", "آمار و گزارش", "تنظیمات عمومی", "خروج از پنل"};
        new AlertDialog.Builder(activity)
            .setTitle("ELORA Admin Center")
            .setMessage("مدیر فعال: @" + username + "\nدسترسی سرور تأیید شده است.")
            .setItems(actions, (dialog, which) -> {
                switch (which) {
                    case 0: publishVersion(); break;
                    case 1: showReleaseHistory(); break;
                    case 2: blockVersion(); break;
                    case 3: unblockVersion(); break;
                    case 4: editAnnouncement(); break;
                    case 5: showStats(); break;
                    case 6: editSettings(); break;
                    case 7:
                        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("token_" + username).apply();
                        token = "";
                        toast("از پنل خارج شدی.");
                        break;
                }
            }).setNegativeButton("بستن", null).show();
    }

    private static void prompt(String title, String hint, boolean numeric, java.util.function.Consumer<String> done) {
        EditText input = new EditText(activity);
        input.setSingleLine(false);
        input.setMinLines(1);
        input.setHint(hint);
        input.setPadding(32, 24, 32, 24);
        if (numeric) input.setInputType(InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(activity).setTitle(title).setView(input)
            .setNegativeButton("لغو", (d, w) -> showDashboard())
            .setPositiveButton("ادامه", (d, w) -> done.accept(input.getText().toString().trim())).show();
    }

    private static void publishVersion() {
        final String[] v = new String[5];
        prompt("انتشار نسخه • ۱ از ۵", "شماره نسخه، مثلاً 1.0.1", false, a -> { v[0] = a;
        prompt("انتشار نسخه • ۲ از ۵", "versionCode عددی", true, b -> { v[1] = b;
        prompt("انتشار نسخه • ۳ از ۵", "عنوان آپدیت", false, c -> { v[2] = c;
        prompt("انتشار نسخه • ۴ از ۵", "توضیحات تغییرات", false, d -> { v[3] = d;
        prompt("انتشار نسخه • ۵ از ۵", "لینک مستقیم APK از GitHub Releases", false, e -> { v[4] = e;
            new AlertDialog.Builder(activity).setTitle("نوع آپدیت")
                .setMessage("نوع انتشار را انتخاب کن:\n\nاختیاری: پنجره قابل بستن است؛ با بستن آن، حباب دانلود کنار نوار پایین ظاهر می‌شود.\n\nاجباری: استفاده از برنامه قفل می‌شود و کاربر فقط با نصب نسخه جدید می‌تواند ادامه دهد.")
                .setNegativeButton("اختیاری • حباب‌دار", (x, y) -> sendRelease(v, false))
                .setPositiveButton("اجباری • قفل برنامه", (x, y) -> sendRelease(v, true)).show();
        }); }); }); }); });
    }

    private static void sendRelease(String[] v, boolean force) {
        JSONObject body = new JSONObject();
        try {
            body.put("version_name", v[0]); body.put("version_code", Integer.parseInt(v[1]));
            body.put("title", v[2]); body.put("changelog", v[3]); body.put("download_url", v[4]);
            body.put("force_update", force);
        } catch (Exception e) { toast("اطلاعات نسخه معتبر نیست."); return; }
        request("POST", "/api/admin/releases", body, true, result -> {
            toast(result.optString("message", "نسخه منتشر شد."));
            showDashboard();
        }, EloraAdminCenter::toast);
    }

    private static void showReleaseHistory() {
        request("GET", "/api/admin/releases", null, true, result -> {
            JSONArray items = result.optJSONArray("releases");
            if (items == null || items.length() == 0) {
                new AlertDialog.Builder(activity).setTitle("تاریخچه انتشارها")
                    .setMessage("هنوز نسخه‌ای ثبت نشده است.")
                    .setPositiveButton("بازگشت", (d, w) -> showDashboard()).show();
                return;
            }
            String[] labels = new String[items.length()];
            int[] ids = new int[items.length()];
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                ids[i] = item == null ? 0 : item.optInt("id");
                labels[i] = item == null ? "نسخه نامشخص" :
                    item.optString("version_name") + " • code " + item.optInt("version_code") +
                    (item.optInt("is_published") == 1 ? " • فعال" : " • آرشیو") +
                    (item.optInt("force_update") == 1 ? " • اجباری" : " • اختیاری");
            }
            new AlertDialog.Builder(activity).setTitle("تاریخچه انتشارها")
                .setItems(labels, (d, which) -> releaseActions(items.optJSONObject(which), ids[which]))
                .setNegativeButton("بازگشت", (d, w) -> showDashboard()).show();
        }, EloraAdminCenter::toast);
    }

    private static void releaseActions(JSONObject item, int id) {
        if (item == null || id <= 0) { toast("اطلاعات نسخه معتبر نیست."); return; }
        new AlertDialog.Builder(activity)
            .setTitle(item.optString("version_name"))
            .setMessage("عنوان: " + item.optString("title") + "\nکد نسخه: " + item.optInt("version_code") +
                "\nوضعیت: " + (item.optInt("is_published") == 1 ? "منتشرشده" : "تاریخچه") +
                "\nتاریخ انتشار: " + item.optString("published_at", "—") +
                "\n\nتغییرات:\n" + item.optString("changelog"))
            .setPositiveButton("ویرایش نسخه", (d, w) -> editRelease(item, id))
            .setNeutralButton("حذف نسخه", (d, w) -> new AlertDialog.Builder(activity)
                .setTitle("حذف نسخه")
                .setMessage("این نسخه برای همیشه از تاریخچه انتشار حذف شود؟")
                .setNegativeButton("انصراف", (x, y) -> showReleaseHistory())
                .setPositiveButton("حذف قطعی", (x, y) -> request("DELETE", "/api/admin/releases/" + id, null, true,
                    r -> { toast(r.optString("message", "نسخه حذف شد.")); showReleaseHistory(); }, EloraAdminCenter::toast)).show())
            .setNegativeButton("بازگشت", (d, w) -> showReleaseHistory()).show();
    }

    private static void editRelease(JSONObject item, int id) {
        final String[] v = new String[5];
        v[0] = item.optString("version_name");
        v[1] = String.valueOf(item.optInt("version_code"));
        v[2] = item.optString("title");
        v[3] = item.optString("changelog");
        v[4] = item.optString("download_url");
        prompt("ویرایش • شماره نسخه", "مثلاً 1.0.1", false, a -> { v[0] = a;
        prompt("ویرایش • versionCode", "کد عددی نسخه", true, b -> { v[1] = b;
        prompt("ویرایش • عنوان", "عنوان آپدیت", false, c -> { v[2] = c;
        prompt("ویرایش • توضیحات", "توضیحات تغییرات", false, d -> { v[3] = d;
        prompt("ویرایش • لینک APK", "لینک مستقیم GitHub Releases", false, e -> { v[4] = e;
            new AlertDialog.Builder(activity).setTitle("نوع آپدیت")
                .setMessage("این نسخه اختیاری باشد یا اجباری؟")
                .setNegativeButton("اختیاری", (x, y) -> saveReleaseEdit(id, v, false))
                .setPositiveButton("اجباری", (x, y) -> saveReleaseEdit(id, v, true)).show();
        }); }); }); }); });
    }

    private static void saveReleaseEdit(int id, String[] v, boolean force) {
        JSONObject body = new JSONObject();
        try {
            body.put("version_name", v[0]); body.put("version_code", Integer.parseInt(v[1]));
            body.put("title", v[2]); body.put("changelog", v[3]); body.put("download_url", v[4]);
            body.put("force_update", force);
        } catch (Exception e) { toast("اطلاعات نسخه معتبر نیست."); return; }
        request("PUT", "/api/admin/releases/" + id, body, true,
            result -> { toast(result.optString("message", "نسخه ویرایش شد.")); showReleaseHistory(); },
            EloraAdminCenter::toast);
    }

    private static void blockVersion() {
        final String[] v = new String[2];
        prompt("مسدودسازی • نام نسخه", "مثلاً 1.0.0", false, a -> { v[0] = a;
        prompt("مسدودسازی • versionCode", "کد عددی نسخه", true, b -> { v[1] = b;
        prompt("دلیل مسدودسازی", "پیام نمایش‌داده‌شده به کاربر", false, c -> {
            JSONObject body = new JSONObject();
            try { body.put("version_name", v[0]); body.put("version_code", Integer.parseInt(v[1])); body.put("reason", c); }
            catch (Exception e) { toast("اطلاعات نسخه معتبر نیست."); return; }
            request("POST", "/api/admin/blocked", body, true, result -> { toast(result.optString("message", "نسخه مسدود شد.")); showDashboard(); }, EloraAdminCenter::toast);
        }); }); });
    }

    private static void unblockVersion() {
        request("GET", "/api/admin/blocked", null, true, result -> {
            JSONArray items = result.optJSONArray("blockedVersions");
            if (items == null || items.length() == 0) { toast("نسخه مسدودی وجود ندارد."); showDashboard(); return; }
            String[] labels = new String[items.length()];
            int[] codes = new int[items.length()];
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                codes[i] = item == null ? 0 : item.optInt("version_code");
                labels[i] = item == null ? "نامشخص" : item.optString("version_name") + " • " + codes[i];
            }
            new AlertDialog.Builder(activity).setTitle("انتخاب نسخه برای رفع مسدودی").setItems(labels, (d, which) ->
                request("DELETE", "/api/admin/blocked/" + codes[which], null, true, r -> { toast(r.optString("message", "رفع مسدودی انجام شد.")); showDashboard(); }, EloraAdminCenter::toast)
            ).setNegativeButton("بازگشت", (d, w) -> showDashboard()).show();
        }, EloraAdminCenter::toast);
    }

    private static void editAnnouncement() {
        request("GET", "/api/admin/announcement", null, true, current -> {
            EditText input = new EditText(activity);
            input.setMinLines(3); input.setMaxLines(8); input.setHint("متن اطلاعیه برای کاربران"); input.setText(current.optString("announcement", ""));
            new AlertDialog.Builder(activity).setTitle("اطلاعیه عمومی ELORA").setView(input)
                .setNeutralButton("پاک کردن", (d, w) -> saveAnnouncement(""))
                .setNegativeButton("انصراف", (d, w) -> showDashboard())
                .setPositiveButton("انتشار اطلاعیه", (d, w) -> saveAnnouncement(input.getText().toString().trim())).show();
        }, EloraAdminCenter::toast);
    }

    private static void saveAnnouncement(String text) {
        JSONObject body = new JSONObject(); try { body.put("announcement", text); } catch (Exception ignored) {}
        request("POST", "/api/admin/announcement", body, true, result -> { toast(result.optString("message", "اطلاعیه ذخیره شد.")); showDashboard(); }, EloraAdminCenter::toast);
    }

    private static void showStats() {
        request("GET", "/api/admin/stats", null, true, result -> {
            JSONObject latest = result.optJSONObject("latest");
            String latestText = latest == null ? "هنوز نسخه‌ای منتشر نشده" :
                latest.optString("version_name") + " (code " + latest.optInt("version_code") + ")" +
                (latest.optInt("force_update") == 1 ? " • اجباری" : " • اختیاری");
            String message = "تعداد نسخه‌ها: " + result.optInt("releaseCount") +
                "\nنسخه‌های مسدود: " + result.optInt("blockedCount") +
                "\nآخرین نسخه: " + latestText;
            new AlertDialog.Builder(activity).setTitle("آمار ELORA").setMessage(message)
                .setPositiveButton("بازگشت", (d, w) -> showDashboard()).show();
        }, EloraAdminCenter::toast);
    }

    private static void editSettings() {
        request("GET", "/api/admin/settings", null, true, result -> {
            JSONObject settings = result.optJSONObject("settings");
            String minCode = settings == null ? "0" : settings.optString("min_supported_version_code", "0");
            prompt("حداقل نسخه پشتیبانی‌شده", "کد فعلی: " + minCode + " • صفر یعنی غیرفعال", true, code -> {
                JSONObject body = new JSONObject();
                try { body.put("min_supported_version_code", Integer.parseInt(code.isEmpty() ? minCode : code)); }
                catch (Exception e) { toast("کد نسخه معتبر نیست."); return; }
                request("POST", "/api/admin/settings", body, true, saved -> {
                    toast(saved.optString("message", "تنظیمات ذخیره شد."));
                    showDashboard();
                }, EloraAdminCenter::toast);
            });
        }, EloraAdminCenter::toast);
    }

    private static void toast(String message) {
        if (isAlive()) Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }
}
