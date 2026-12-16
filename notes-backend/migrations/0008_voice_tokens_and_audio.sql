-- 0008_voice_tokens_and_audio.sql
-- Ovozli AI yozish (VoiceLab STT + fallback) token limitlari va R2 audio yozuvlar jadvali.

-- The voice_* columns on users are added by ensureVoiceTables() at run time
-- (SQLite has no ADD COLUMN IF NOT EXISTS, and production already has them).

CREATE TABLE IF NOT EXISTS app_settings (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

INSERT OR IGNORE INTO app_settings (key, value) VALUES
    ('default_google_voice_tokens', '6000'),
    ('default_voice_reset_period', 'monthly'),
    ('stt_provider', 'voicelab_with_fallback');

CREATE TABLE IF NOT EXISTS voice_usage_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    duration_sec INTEGER NOT NULL,
    tokens_charged INTEGER NOT NULL,
    provider TEXT NOT NULL,
    lang TEXT NOT NULL,
    created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_voice_usage_user_created ON voice_usage_logs(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS audios (
    id TEXT PRIMARY KEY,
    user_id INTEGER NOT NULL,
    note_id TEXT,
    r2_key TEXT NOT NULL UNIQUE,
    content_type TEXT NOT NULL,
    duration_ms INTEGER NOT NULL DEFAULT 0,
    size_bytes INTEGER NOT NULL,
    created_at INTEGER NOT NULL DEFAULT (strftime('%s', 'now') * 1000),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_audios_user ON audios(user_id);
