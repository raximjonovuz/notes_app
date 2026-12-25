-- Pin and reminder of a note, so they survive a change of phone.
-- NULL means no app has ever sent them (older apps and the website do not know
-- these fields); a phone then keeps what it has. reminder_at = 0: no reminder.
ALTER TABLE notes ADD COLUMN is_pinned INTEGER;
ALTER TABLE notes ADD COLUMN reminder_at INTEGER;
ALTER TABLE notes ADD COLUMN reminder_repeat TEXT;
ALTER TABLE notes ADD COLUMN reminder_alert_mode TEXT;
