const COOKIE_NAME = "elora_admin";
const SESSION_SECONDS = 12 * 60 * 60;
const encoder = new TextEncoder();

function json(data, status) {
  return new Response(JSON.stringify(data), {
    status: status || 200,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
  });
}
function base64url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function fromBase64url(value) {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(normalized + "=".repeat((4 - normalized.length % 4) % 4));
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}
async function sign(payload, secret) {
  const key = await crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return new Uint8Array(await crypto.subtle.sign("HMAC", key, encoder.encode(payload)));
}
async function makeSession(secret) {
  const payload = JSON.stringify({ exp: Math.floor(Date.now() / 1000) + SESSION_SECONDS });
  return base64url(encoder.encode(payload)) + "." + base64url(await sign(payload, secret));
}
async function validSession(request, secret) {
  if (!secret) return false;
  const cookieHeader = request.headers.get("Cookie") || "";
  const match = cookieHeader.split(";").map(v => v.trim()).find(v => v.startsWith(COOKIE_NAME + "="));
  if (!match) return false;
  const parts = match.slice(COOKIE_NAME.length + 1).split(".");
  if (parts.length !== 2) return false;
  try {
    const payload = new TextDecoder().decode(fromBase64url(parts[0]));
    const expected = await sign(payload, secret);
    const actual = fromBase64url(parts[1]);
    if (expected.length !== actual.length) return false;
    let diff = 0;
    for (let i = 0; i < expected.length; i++) diff |= expected[i] ^ actual[i];
    return diff === 0 && JSON.parse(payload).exp > Math.floor(Date.now() / 1000);
  } catch (_) { return false; }
}
function sessionCookie(value, maxAge) {
  return COOKIE_NAME + "=" + value + "; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age=" + maxAge;
}
function sameOrigin(request) {
  const origin = request.headers.get("Origin");
  if (!origin) return true;
  try { return new URL(origin).host === new URL(request.url).host; } catch (_) { return false; }
}
async function readJson(request) {
  try { return await request.json(); } catch (_) { return null; }
}
async function handleApi(request, env) {
  const url = new URL(request.url);
  const path = url.pathname;
  const method = request.method;

  if (path === "/api/health" && method === "GET") return json({ ok: true, service: "ELORA Update API" });

  if (path === "/api/update" && method === "GET") {
    const rawCode = url.searchParams.get("versionCode");
    const installedCode = Number(rawCode);
    if (!rawCode || !Number.isSafeInteger(installedCode) || installedCode < 0) {
      return json({ error: "versionCode must be a non-negative integer" }, 400);
    }
    const blocked = await env.DB.prepare(
      "SELECT version_code, version_name, reason FROM blocked_versions WHERE version_code = ?"
    ).bind(installedCode).first();
    const latest = await env.DB.prepare(
      "SELECT id, version_name, version_code, title, changelog, download_url, sha256, file_size, force_update, published_at FROM releases WHERE is_published = 1 ORDER BY version_code DESC LIMIT 1"
    ).first();
    if (blocked) {
      return json({ blocked: true, reason: blocked.reason || "این نسخه دیگر پشتیبانی نمی‌شود.", installedVersionCode: installedCode, latest: latest || null });
    }
    if (!latest) return json({ blocked: false, updateAvailable: false, latest: null });
    const updateAvailable = latest.version_code > installedCode;
    return json({ blocked: false, updateAvailable, forceUpdate: updateAvailable && latest.force_update === 1, latest });
  }

  if (path === "/api/admin/login" && method === "POST") {
    if (!sameOrigin(request)) return json({ error: "Invalid origin" }, 403);
    if (!env.ADMIN_PASSWORD || !env.SESSION_SECRET) return json({ error: "Admin secrets are not configured in Cloudflare Worker." }, 503);
    const body = await readJson(request);
    if (!body || typeof body.password !== "string" || body.password.length > 512) return json({ error: "رمز عبور معتبر نیست." }, 400);
    if (body.password !== env.ADMIN_PASSWORD) return json({ error: "رمز عبور اشتباه است." }, 401);
    const token = await makeSession(env.SESSION_SECRET);
    return new Response(JSON.stringify({ ok: true }), {
      headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", "set-cookie": sessionCookie(token, SESSION_SECONDS) }
    });
  }

  if (path === "/api/admin/logout" && method === "POST") {
    return new Response(JSON.stringify({ ok: true }), {
      headers: { "content-type": "application/json; charset=utf-8", "set-cookie": sessionCookie("", 0), "cache-control": "no-store" }
    });
  }

  if (path.startsWith("/api/admin/")) {
    if (!sameOrigin(request)) return json({ error: "Invalid origin" }, 403);
    if (!(await validSession(request, env.SESSION_SECRET))) return json({ error: "برای ادامه وارد پنل شوید." }, 401);
    if (path === "/api/admin/me" && method === "GET") return json({ ok: true });

    if (path === "/api/admin/releases" && method === "GET") {
      const result = await env.DB.prepare(
        "SELECT id, version_name, version_code, title, changelog, download_url, force_update, is_published, created_at, published_at FROM releases ORDER BY version_code DESC LIMIT 100"
      ).all();
      return json({ releases: result.results || [] });
    }

    if (path === "/api/admin/releases" && method === "POST") {
      const body = await readJson(request);
      if (!body) return json({ error: "اطلاعات ارسالی معتبر نیست." }, 400);
      const versionName = String(body.version_name || "").trim();
      const versionCode = Number(body.version_code);
      const title = String(body.title || "").trim();
      const changelog = String(body.changelog || "").trim();
      const downloadUrl = String(body.download_url || "").trim();
      const forceUpdate = body.force_update === true ? 1 : 0;
      if (!versionName || versionName.length > 40) return json({ error: "شماره نسخه نمایشی را بررسی کنید." }, 400);
      if (!Number.isSafeInteger(versionCode) || versionCode <= 0) return json({ error: "versionCode باید عدد صحیح مثبت باشد." }, 400);
      if (!title || title.length > 120) return json({ error: "عنوان آپدیت الزامی است و حداکثر ۱۲۰ نویسه دارد." }, 400);
      if (!changelog || changelog.length > 8000) return json({ error: "توضیحات آپدیت الزامی است و حداکثر ۸۰۰۰ نویسه دارد." }, 400);
      try {
        const parsed = new URL(downloadUrl);
        if (parsed.protocol !== "https:" || parsed.hostname !== "github.com" || !parsed.pathname.includes("/releases/download/")) {
          return json({ error: "لینک باید لینک مستقیم فایل در GitHub Releases باشد." }, 400);
        }
      } catch (_) { return json({ error: "لینک دانلود معتبر نیست." }, 400); }
      const duplicate = await env.DB.prepare("SELECT id FROM releases WHERE version_code = ?").bind(versionCode).first();
      if (duplicate) return json({ error: "این versionCode قبلاً ثبت شده است." }, 409);
      const current = await env.DB.prepare("SELECT MAX(version_code) AS code FROM releases WHERE is_published = 1").first();
      if (current && current.code !== null && versionCode <= current.code) {
        return json({ error: "کد نسخه جدید باید از آخرین نسخه منتشرشده بزرگ‌تر باشد." }, 400);
      }
      const now = new Date().toISOString();
      await env.DB.batch([
        env.DB.prepare("UPDATE releases SET is_published = 0 WHERE is_published = 1"),
        env.DB.prepare("INSERT INTO releases (version_name, version_code, title, changelog, download_url, is_published, force_update, published_at) VALUES (?, ?, ?, ?, ?, 1, ?, ?)")
          .bind(versionName, versionCode, title, changelog, downloadUrl, forceUpdate, now),
        env.DB.prepare("INSERT OR REPLACE INTO app_settings (setting_key, setting_value, updated_at) VALUES ('latest_version_code', ?, ?)")
          .bind(String(versionCode), now),
        env.DB.prepare("INSERT OR REPLACE INTO app_settings (setting_key, setting_value, updated_at) VALUES ('latest_version_name', ?, ?)")
          .bind(versionName, now),
        env.DB.prepare("INSERT INTO admin_logs (action, details) VALUES ('publish_release', ?)")
          .bind("Published " + versionName + " (" + versionCode + ")")
      ]);
      return json({ ok: true, message: "نسخه با موفقیت منتشر شد." }, 201);
    }

    if (path === "/api/admin/blocked" && method === "GET") {
      const result = await env.DB.prepare(
        "SELECT version_code, version_name, reason, created_at FROM blocked_versions ORDER BY version_code DESC"
      ).all();
      return json({ blockedVersions: result.results || [] });
    }

    if (path === "/api/admin/blocked" && method === "POST") {
      const body = await readJson(request);
      if (!body) return json({ error: "اطلاعات ارسالی معتبر نیست." }, 400);
      const versionCode = Number(body.version_code);
      const versionName = String(body.version_name || "").trim();
      const reason = String(body.reason || "این نسخه منسوخ شده است. لطفاً برنامه را به‌روزرسانی کنید.").trim();
      if (!Number.isSafeInteger(versionCode) || versionCode <= 0 || !versionName) return json({ error: "شماره نسخه و versionCode معتبر وارد کنید." }, 400);
      await env.DB.prepare(
        "INSERT OR REPLACE INTO blocked_versions (version_code, version_name, reason) VALUES (?, ?, ?)"
      ).bind(versionCode, versionName, reason.slice(0, 500)).run();
      await env.DB.prepare("INSERT INTO admin_logs (action, details) VALUES ('block_version', ?)")
        .bind("Blocked " + versionName + " (" + versionCode + ")").run();
      return json({ ok: true, message: "نسخه مسدود شد." }, 201);
    }

    const unblockMatch = path.match(/^\/api\/admin\/blocked\/([0-9]+)$/);
    if (unblockMatch && method === "DELETE") {
      const versionCode = Number(unblockMatch[1]);
      await env.DB.prepare("DELETE FROM blocked_versions WHERE version_code = ?").bind(versionCode).run();
      await env.DB.prepare("INSERT INTO admin_logs (action, details) VALUES ('unblock_version', ?)")
        .bind("Unblocked versionCode " + versionCode).run();
      return json({ ok: true, message: "مسدودسازی نسخه برداشته شد." });
    }
    return json({ error: "مسیر مدیریتی پیدا نشد." }, 404);
  }
  return null;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname.startsWith("/api/")) {
      try {
        const response = await handleApi(request, env);
        return response || json({ error: "Not found" }, 404);
      } catch (_) {
        return json({ error: "خطای داخلی سرویس. تنظیمات دیتابیس و جدول‌ها را بررسی کنید." }, 500);
      }
    }
    return env.ASSETS.fetch(request);
  }
};