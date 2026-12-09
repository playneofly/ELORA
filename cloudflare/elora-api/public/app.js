const $ = (id) => document.getElementById(id);
const loginView = $("login-view");
const panelView = $("panel-view");
const logoutButton = $("logout");

async function api(path, options) {
  const opts = options || {};
  opts.credentials = "same-origin";
  opts.headers = Object.assign({ "content-type": "application/json" }, opts.headers || {});
  const response = await fetch(path, opts);
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || "درخواست انجام نشد.");
  return data;
}
function showLogin() {
  loginView.classList.remove("hidden");
  panelView.classList.add("hidden");
  logoutButton.classList.add("hidden");
}
function showPanel() {
  loginView.classList.add("hidden");
  panelView.classList.remove("hidden");
  logoutButton.classList.remove("hidden");
  refresh();
}
function message(id, text, isError) {
  const node = $(id);
  node.textContent = text || "";
  node.className = isError ? "error" : "notice";
}
function escapeHtml(value) {
  return String(value == null ? "" : value).replace(/[&<>"']/g, (c) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  }[c]));
}
async function refresh() {
  try {
    const results = await Promise.all([api("/api/admin/releases"), api("/api/admin/blocked")]);
    renderReleases(results[0].releases || []);
    renderBlocked(results[1].blockedVersions || []);
  } catch (error) {
    if (error.message.includes("وارد پنل")) showLogin();
    else message("release-message", error.message, true);
  }
}
function renderReleases(items) {
  const root = $("release-list");
  if (!items.length) {
    root.innerHTML = '<div class="empty">هنوز نسخه‌ای منتشر نشده است.</div>';
    return;
  }
  root.innerHTML = items.map((item) =>
    '<div class="item"><div class="item-main"><div class="item-title">ELORA ' + escapeHtml(item.version_name) +
    ' <span class="muted">(' + escapeHtml(item.version_code) + ')</span></div><div class="item-sub">' +
    escapeHtml(item.title) + ' · ' + (item.force_update ? "آپدیت اجباری" : "آپدیت اختیاری") +
    '</div><div class="item-sub">' + escapeHtml(item.download_url) + '</div><div class="item-sub">' +
    (item.is_published ? "نسخه فعال" : "در تاریخچه") + '</div></div><div class="item-actions"><button class="mini" data-edit="' +
    escapeHtml(item.id) + '">ویرایش</button><button class="mini danger-mini" data-delete="' +
    escapeHtml(item.id) + '">حذف</button></div></div>'
  ).join("");
  root.querySelectorAll("[data-edit]").forEach((button) => {
    button.addEventListener("click", () => {
      const item = items.find((entry) => String(entry.id) === button.dataset.edit);
      if (item) openEditRelease(item);
    });
  });
  root.querySelectorAll("[data-delete]").forEach((button) => {
    button.addEventListener("click", async () => {
      const item = items.find((entry) => String(entry.id) === button.dataset.delete);
      if (!item || !confirm("نسخه " + item.version_name + " برای همیشه از تاریخچه حذف شود؟")) return;
      button.disabled = true;
      try {
        const result = await api("/api/admin/releases/" + encodeURIComponent(item.id), { method: "DELETE" });
        message("release-message", result.message || "نسخه حذف شد.");
        await refresh();
      } catch (error) {
        message("release-message", error.message, true);
        button.disabled = false;
      }
    });
  });
}
function openEditRelease(item) {
  $("edit-release-id").value = item.id;
  $("edit-version-name").value = item.version_name || "";
  $("edit-version-code").value = item.version_code || "";
  $("edit-release-title").value = item.title || "";
  $("edit-changelog").value = item.changelog || "";
  $("edit-download-url").value = item.download_url || "";
  $("edit-update-type").value = item.force_update ? "mandatory" : "optional";
  $("edit-release-dialog").showModal();
}
function renderBlocked(items) {
  const root = $("blocked-list");
  if (!items.length) {
    root.innerHTML = '<div class="empty">هیچ نسخه‌ای مسدود نشده است.</div>';
    return;
  }
  root.innerHTML = items.map((item) =>
    '<div class="item"><div class="item-main"><div class="item-title">نسخه ' + escapeHtml(item.version_name) +
    '</div><div class="item-sub">versionCode: ' + escapeHtml(item.version_code) +
    ' · ' + escapeHtml(item.reason || "") + '</div></div><div class="item-actions"><button class="mini" data-unblock="' +
    escapeHtml(item.version_code) + '">رفع مسدودسازی</button></div></div>'
  ).join("");
  root.querySelectorAll("[data-unblock]").forEach((button) => {
    button.addEventListener("click", async () => {
      if (!confirm("مسدودسازی این نسخه برداشته شود؟")) return;
      try {
        await api("/api/admin/blocked/" + encodeURIComponent(button.dataset.unblock), { method: "DELETE" });
        await refresh();
      } catch (error) { message("block-message", error.message, true); }
    });
  });
}
$("login-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  message("login-error", "");
  const button = event.submitter;
  button.disabled = true;
  try {
    await api("/api/admin/login", { method: "POST", body: JSON.stringify({ username: $("username").value.trim(), password: $("password").value }) });
    $("password").value = "";
    showPanel();
  } catch (error) { message("login-error", error.message, true); }
  finally { button.disabled = false; }
});
logoutButton.addEventListener("click", async () => {
  try { await api("/api/admin/logout", { method: "POST", body: "{}" }); } catch (_) {}
  showLogin();
});
$("update-type").addEventListener("change", () => {
  $("update-type-help").textContent = $("update-type").value === "mandatory"
    ? "اجباری: پنجره قابل‌بستن نیست؛ کاربر باید نسخه جدید را نصب کند تا دوباره بتواند از برنامه استفاده کند."
    : "اختیاری: کاربر می‌تواند پنجره را ببندد؛ حباب دانلود کنار نوار پایین نمایش داده می‌شود و استفاده از برنامه ادامه دارد.";
});
$("release-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const button = event.submitter;
  button.disabled = true;
  message("release-message", "");
  const payload = {
    version_name: $("version-name").value.trim(),
    version_code: Number($("version-code").value),
    title: $("release-title").value.trim(),
    changelog: $("changelog").value.trim(),
    download_url: $("download-url").value.trim(),
    force_update: $("update-type").value === "mandatory"
  };
  try {
    const result = await api("/api/admin/releases", { method: "POST", body: JSON.stringify(payload) });
    message("release-message", result.message || "نسخه منتشر شد.");
    $("release-form").reset();
    await refresh();
  } catch (error) { message("release-message", error.message, true); }
  finally { button.disabled = false; }
});
$("cancel-edit").addEventListener("click", () => $("edit-release-dialog").close());
$("edit-release-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const button = event.submitter;
  button.disabled = true;
  const id = $("edit-release-id").value;
  const payload = {
    version_name: $("edit-version-name").value.trim(),
    version_code: Number($("edit-version-code").value),
    title: $("edit-release-title").value.trim(),
    changelog: $("edit-changelog").value.trim(),
    download_url: $("edit-download-url").value.trim(),
    force_update: $("edit-update-type").value === "mandatory"
  };
  try {
    const result = await api("/api/admin/releases/" + encodeURIComponent(id), { method: "PUT", body: JSON.stringify(payload) });
    $("edit-release-dialog").close();
    message("release-message", result.message || "نسخه ویرایش شد.");
    await refresh();
  } catch (error) {
    message("release-message", error.message, true);
  } finally {
    button.disabled = false;
  }
});
$("block-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const button = event.submitter;
  button.disabled = true;
  message("block-message", "");
  const payload = {
    version_name: $("block-name").value.trim(),
    version_code: Number($("block-code").value),
    reason: $("block-reason").value.trim()
  };
  try {
    const result = await api("/api/admin/blocked", { method: "POST", body: JSON.stringify(payload) });
    message("block-message", result.message || "نسخه مسدود شد.");
    $("block-form").reset();
    await refresh();
  } catch (error) { message("block-message", error.message, true); }
  finally { button.disabled = false; }
});
api("/api/admin/me").then(showPanel).catch(showLogin);