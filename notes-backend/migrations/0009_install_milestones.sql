-- When an install wrote its first note. Only installs whose app reports it have a row.
CREATE TABLE IF NOT EXISTS install_milestones (
    install_id TEXT PRIMARY KEY,
    first_note_at INTEGER
);
