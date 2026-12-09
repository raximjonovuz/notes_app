-- 0007_telemetry_and_admin.sql
-- Google Play Data Safety & GDPR compliant telemetry schema.
-- Tracks anonymous and authenticated app installs using a random app-scoped
-- UUID (install_id) and records foreground session durations without storing
-- any hardware identifiers (no IMEI, MAC, Serial) or private note contents.

CREATE TABLE IF NOT EXISTS device_installs (
    install_id TEXT PRIMARY KEY,
    user_id INTEGER,
    platform TEXT NOT NULL DEFAULT 'unknown',
    device_model TEXT NOT NULL DEFAULT 'Unknown',
    os_version TEXT NOT NULL DEFAULT '',
    app_version TEXT NOT NULL DEFAULT '',
    locale TEXT NOT NULL DEFAULT '',
    first_seen_at INTEGER NOT NULL,
    last_seen_at INTEGER NOT NULL,
    total_sessions INTEGER NOT NULL DEFAULT 0,
    total_duration_sec INTEGER NOT NULL DEFAULT 0,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_device_installs_user ON device_installs(user_id);
CREATE INDEX IF NOT EXISTS idx_device_installs_last_seen ON device_installs(last_seen_at DESC);
CREATE INDEX IF NOT EXISTS idx_device_installs_platform ON device_installs(platform);

CREATE TABLE IF NOT EXISTS usage_sessions (
    session_id TEXT PRIMARY KEY,
    install_id TEXT NOT NULL,
    user_id INTEGER,
    platform TEXT NOT NULL DEFAULT 'unknown',
    device_model TEXT NOT NULL DEFAULT 'Unknown',
    os_version TEXT NOT NULL DEFAULT '',
    app_version TEXT NOT NULL DEFAULT '',
    started_at INTEGER NOT NULL,
    ended_at INTEGER NOT NULL,
    duration_sec INTEGER NOT NULL DEFAULT 0,
    day_bucket TEXT NOT NULL,
    FOREIGN KEY (install_id) REFERENCES device_installs(install_id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_usage_sessions_day ON usage_sessions(day_bucket);
CREATE INDEX IF NOT EXISTS idx_usage_sessions_install ON usage_sessions(install_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_usage_sessions_user ON usage_sessions(user_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_usage_sessions_ended ON usage_sessions(ended_at DESC);
