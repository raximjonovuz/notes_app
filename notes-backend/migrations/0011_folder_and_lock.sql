-- Folder of a note and whether that folder is locked, so both survive a change
-- of phone. The two are always sent together. NULL means no app has ever sent
-- them; folder = '' means the note is in no folder.
ALTER TABLE notes ADD COLUMN folder TEXT;
ALTER TABLE notes ADD COLUMN is_locked INTEGER;
