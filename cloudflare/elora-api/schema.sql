CREATE TABLE IF NOT EXISTS releases (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  version_name TEXT NOT NULL,
  version_code INTEGER NOT NULL UNIQUE,
  title TEXT NOT NULL,
  changelog TEXT NOT NULL,
  download_url TEXT NOT NULL,
  sha256 TEXT,
  file_size INTEGER,
  is_published INTEGER NOT NULL DEFAULT 0,
  force_update INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
  published_at TEXT
);

CREATE TABLE IF NOT EXISTS blocked_versions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  version_code INTEGER NOT NULL UNIQUE,
  version_name TEXT NOT NULL,
  reason TEXT,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key TEXT PRIMARY KEY,
  setting_value TEXT NOT NULL,
  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS admin_logs (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  action TEXT NOT NULL,
  details TEXT,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_releases_published ON releases(is_published, version_code);
CREATE INDEX IF NOT EXISTS idx_blocked_version ON blocked_versions(version_code);

INSERT OR IGNORE INTO app_settings (setting_key, setting_value) VALUES ('maintenance_mode', 'false');
INSERT OR IGNORE INTO app_settings (setting_key, setting_value) VALUES ('latest_version_code', '0');
INSERT OR IGNORE INTO app_settings (setting_key, setting_value) VALUES ('latest_version_name', '0.0.0');