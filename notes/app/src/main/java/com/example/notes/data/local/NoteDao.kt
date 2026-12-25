package com.example.notes.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * V5.3 — every read query now filters `deletedAt IS NULL` (soft-delete),
 * and the push-side query is keyed on `dirtyRevision > lastSyncedRevision`
 * instead of `serverId IS NULL` (BUG 1 fix). The pull cursor moved to
 * `serverChangeId` (BUG 4 fix).
 */
@Dao
interface NoteDao {

    companion object {
        /**
         * True for a note in a locked folder. One locked note locks the folder:
         * a phone that did not know of the lock may have added an open one.
         */
        const val LOCKED = "(folder != '' AND folder IN (SELECT l.folder FROM notes l " +
            "WHERE l.isLocked = 1 AND l.deletedAt IS NULL AND l.userId = :userId))"

        const val NOTE_LOCKED = "SELECT EXISTS(SELECT 1 FROM notes n JOIN notes l ON l.folder = n.folder AND l.userId = n.userId " +
            "WHERE n.id = :id AND n.folder != '' AND l.isLocked = 1 AND l.deletedAt IS NULL)"
    }

    /** Folders that have notes, also only trashed ones. */
    @Query(
        "SELECT folder AS name, SUM(isTrashed = 0) AS count, MAX(isLocked) AS locked FROM notes " +
        "WHERE folder != '' AND deletedAt IS NULL AND userId = :userId GROUP BY folder"
    )
    fun getFolders(userId: Int): Flow<List<NoteFolder>>

    @Query(
        "SELECT * FROM notes WHERE folder = :folder AND isTrashed = 0 AND deletedAt IS NULL AND userId = :userId " +
        "ORDER BY isPinned DESC, updatedAt DESC"
    )
    fun getFolderNotes(userId: Int, folder: String): Flow<List<NoteEntity>>

    @Query("SELECT id FROM notes WHERE folder = :folder AND deletedAt IS NULL AND userId = :userId")
    suspend fun getFolderNoteIds(userId: Int, folder: String): List<Long>

    @Query(NOTE_LOCKED)
    fun observeLocked(id: Long): Flow<Boolean>

    @Query(NOTE_LOCKED)
    suspend fun isNoteLocked(id: Long): Boolean

    /** Active (not trashed, not soft-deleted) notes — pinned first. */
    @Query(
        "SELECT * FROM notes " +
        "WHERE isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED " +
        "ORDER BY isPinned DESC, updatedAt DESC"
    )
    fun getAllNotes(userId: Int): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Query(
        "SELECT * FROM notes WHERE isFavorite = 1 AND isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED " +
        "ORDER BY isPinned DESC, updatedAt DESC"
    )
    fun getFavoriteNotes(userId: Int): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE isTrashed = 1 AND deletedAt IS NULL AND userId = :userId " +
        "ORDER BY isPinned DESC, updatedAt DESC"
    )
    fun getTrashedNotes(userId: Int): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes WHERE isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED")
    fun getNoteCount(userId: Int): Flow<Int>

    /** Notes that belong to an account and so are not shown to a guest. */
    @Query("SELECT COUNT(*) FROM notes WHERE isTrashed = 0 AND deletedAt IS NULL AND userId != 0")
    suspend fun countAccountNotes(): Int

    @Query("SELECT COUNT(*) FROM notes WHERE isFavorite = 1 AND isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED")
    fun getFavoriteCount(userId: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE isTrashed = 1 AND deletedAt IS NULL AND userId = :userId")
    fun getTrashedCount(userId: Int): Flow<Int>

    @Query(
        "SELECT * FROM notes WHERE reminderAt IS NOT NULL AND isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED " +
        "ORDER BY reminderAt ASC"
    )
    fun getReminderNotes(userId: Int): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes WHERE reminderAt IS NOT NULL AND isTrashed = 0 AND deletedAt IS NULL AND userId = :userId AND NOT $LOCKED")
    fun getReminderCount(userId: Int): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    /**
     * Writes a user edit and marks the row dirty in one transaction. The
     * sync columns always come from the row as it is now, so a push or pull
     * that finished after the caller read the note is not undone.
     *
     * When [expectedContent] is given and the stored text is different
     * (another device's edit was pulled meanwhile), nothing is written and
     * null is returned. Null is also returned when the row is gone.
     */
    @Transaction
    suspend fun saveUserEdit(note: NoteEntity, expectedContent: String? = null): NoteEntity? {
        val current = getNoteById(note.id) ?: return null
        if (expectedContent != null && current.content != expectedContent) return null
        val row = note.copy(
            serverId = current.serverId,
            userId = current.userId,
            dirtyRevision = current.dirtyRevision + 1,
            lastSyncedRevision = current.lastSyncedRevision,
            serverChangeId = current.serverChangeId,
            serverUpdatedAt = current.serverUpdatedAt,
            baseTitle = current.baseTitle,
            baseContent = current.baseContent,
            isConflict = current.isConflict,
            conflictOriginalId = current.conflictOriginalId,
            pinTouched = current.pinTouched || note.isPinned != current.isPinned,
            reminderTouched = current.reminderTouched || !note.hasSameReminder(current),
            serverReminder = current.serverReminder,
            folderTouched = current.folderTouched ||
                note.folder != current.folder || note.isLocked != current.isLocked
        )
        updateNote(row)
        return row
    }

    /** The user marked a one-time reminder as done. */
    @Transaction
    suspend fun finishReminder(id: Long): NoteEntity? {
        val current = getNoteById(id) ?: return null
        return saveUserEdit(current.copy(reminderAt = null, reminderRepeat = "NONE"))
    }

    /** Puts a note in a folder, or in none when [folder] is empty. */
    @Transaction
    suspend fun setFolder(id: Long, folder: String, locked: Boolean) {
        val current = getNoteById(id) ?: return
        val moved = current.copy(folder = folder, isLocked = locked && folder.isNotEmpty())
        if (moved != current) saveUserEdit(moved)
    }

    @Transaction
    suspend fun setFolder(ids: Collection<Long>, folder: String, locked: Boolean) =
        ids.forEach { setFolder(it, folder, locked) }

    /** The server stored the folder of [sent]. */
    @Transaction
    suspend fun markFolderSent(sent: NoteEntity) {
        val current = getNoteById(sent.id) ?: return
        if (current.folder == sent.folder && current.isLocked == sent.isLocked) {
            updateNote(current.copy(folderTouched = false))
        }
    }

    /**
     * The server stored the pin and reminder of [sent]. A field the user has
     * changed again meanwhile stays marked for the next upload.
     */
    @Transaction
    suspend fun markPinAndReminderSent(sent: NoteEntity, serverReminder: String) {
        val current = getNoteById(sent.id) ?: return
        updateNote(
            current.copy(
                pinTouched = current.pinTouched && !(sent.pinTouched && current.isPinned == sent.isPinned),
                reminderTouched = current.reminderTouched &&
                    !(sent.reminderTouched && current.hasSameReminder(sent)),
                serverReminder = if (sent.reminderTouched) serverReminder else current.serverReminder
            )
        )
    }

    /** Writes a merge result only if the user has not edited the row since it was read. */
    @Transaction
    suspend fun updateIfUnedited(note: NoteEntity, expectedDirtyRevision: Int): Boolean {
        val current = getNoteById(note.id) ?: return false
        if (current.dirtyRevision != expectedDirtyRevision) return false
        updateNote(note)
        return true
    }

    /**
     * V5.3 — hard-local delete is no longer used for the "delete" button.
     * It now sets a tombstone via [softDeleteNote] which keeps the row
     * around until the next push confirms the server.
     */
    @Query("UPDATE notes SET deletedAt = :now, dirtyRevision = dirtyRevision + 1, updatedAt = :now " +
           "WHERE id = :id")
    suspend fun softDeleteNote(id: Long, now: Long)

    /** V5.3 — used by the "burn after server confirms" cleanup. */
    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)

    @Query("SELECT * FROM notes WHERE serverId = :serverId LIMIT 1")
    suspend fun getNoteByServerId(serverId: String): NoteEntity?

    /**
     * B1 — push drain. Returns every row that has local changes the
     * server hasn't acknowledged yet, regardless of whether it was ever
     * synced. BUG 1 fix: previously this was `serverId IS NULL` which
     * silently skipped trash/pin/color flips on already-synced notes.
     *
     * - dirtyRevision > 0 means "the local state has diverged from
     *   lastSyncedRevision". Every mutation in NoteRepository bumps it.
     * - B1: tombstones (`deletedAt != null`) are now INCLUDED here so
     *   the push pass can issue the server-side DELETE. The previous
     *   `(deletedAt IS NULL OR serverChangeId = 0)` filter
     *   accidentally hid synced tombstones from the push queue, so
     *   deletes never reached the server and the local row lived
     *   forever.
     */
    @Query(
        "SELECT * FROM notes WHERE userId = :userId " +
        "AND dirtyRevision > lastSyncedRevision " +
        "ORDER BY updatedAt DESC"
    )
    suspend fun getDirtyNotes(userId: Int): List<NoteEntity>

    /**
     * B1 — separate query for the "tombstone already acknowledged by
     * the server" cleanup. A row is in this set when it is locally
     * soft-deleted (`deletedAt != null`) AND the server has issued a
     * `change_log` entry for it (`serverChangeId > 0`) AND nothing is
     * waiting to be pushed. `serverChangeId` alone is not enough: any
     * earlier push sets it, so a delete made offline would be dropped
     * here before the server ever heard about it.
     *
     * Replaces the old `purgeAcknowledgedDeletes` path that piggy-backed
     * on `getDirtyNotes` and (because of the B1 bug) returned zero rows
     * for already-synced tombstones.
     */
    @Query(
        "SELECT * FROM notes WHERE userId = :userId " +
        "AND deletedAt IS NOT NULL AND serverChangeId > 0 " +
        "AND dirtyRevision <= lastSyncedRevision"
    )
    suspend fun getTombstonesAcknowledged(userId: Int): List<NoteEntity>

    /**
     * V5.3 — rows whose soft-delete has been confirmed by the server
     * (serverChangeId > 0 means we already saw the tombstone in a
     * pull). Once the server has acknowledged a delete, the local row
     * can be dropped permanently without risk of ghost-note resurrection.
     */
    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun purgeNoteById(id: Long)

    /** Account deleted: nothing of it stays on the phone. */
    @Query("DELETE FROM notes WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: Int)

    @Query("UPDATE notes SET userId = :userId WHERE userId = 0")
    suspend fun migrateAnonymousNotesToUser(userId: Int): Int

    /**
     * V5.3 — record that a successful push happened. After this returns,
     * the WHERE dirtyRevision > lastSyncedRevision filter will not pick
     * the row up again until the user mutates it (which bumps
     * dirtyRevision back above lastSyncedRevision).
     *
     * `dirtyRevision` itself is never written here: an edit saved while
     * the push was in flight has already raised it, and lowering it would
     * mark that edit as synced and let the next pull roll it back.
     *
     * `syncedRev` must be the dirtyRevision value that was on the row
     * when the push started — captured by the caller.
     *
     * B4 — `baseTitle` and `baseContent` are taken from the parameters
     * (the snapshot we just sent to the server), NOT from the current
     * row's `title`/`content`. If the user typed a new character while
     * the push was in flight, the current row's content has already
     * moved on; using the current values here would corrupt the 3-way
     * merge baseline and the next pull would see a "phantom" local
     * edit that never actually reached the server.
     */
    @Query(
        "UPDATE notes SET lastSyncedRevision = :syncedRev, " +
        "serverChangeId = :serverChangeId, serverUpdatedAt = :serverUpdatedAt, " +
        "baseTitle = :baseTitle, baseContent = :baseContent WHERE id = :localId"
    )
    suspend fun markSynced(
        localId: Long,
        syncedRev: Int,
        serverChangeId: Long,
        serverUpdatedAt: Long,
        baseTitle: String,
        baseContent: String
    )

    /**
     * F-28 migration helper — write a new [content] value for a note
     * **without** touching `dirtyRevision`, `lastSyncedRevision`,
     * `baseTitle` / `baseContent`, or any sync-state column. The editor
     * doesn't go through this — only the one-time local-image path
     * migration does, so the change can't accidentally clear a pending
     * push queue and look like data loss.
     */
    @Query("UPDATE notes SET content = :newContent WHERE id = :localId")
    suspend fun updateContentOnly(localId: Long, newContent: String)

    /** V5.3 — used by BackgroundSyncWorker once a day to push pending deltas. */
    @Query("SELECT COUNT(*) FROM notes WHERE userId = :userId AND dirtyRevision > lastSyncedRevision")
    suspend fun countDirtyNotes(userId: Int): Int

    /**
     * V5.3 — backup export snapshot. Returns a one-shot [List] (not a
     * Flow) of every live note for the user, ordered as the list screen
     * shows it. Tombstoned rows are excluded.
     */
    @Query(
        "SELECT * FROM notes WHERE userId = :userId AND deletedAt IS NULL " +
        "ORDER BY isPinned DESC, updatedAt DESC"
    )
    suspend fun getAllNotesSnapshot(userId: Int): List<NoteEntity>

    /**
     * D3 — every live note across all users. Used by the
     * [com.example.notes.util.LocalImageCleanup] pass to figure out
     * which `img_*` files in `filesDir` are still pinned by some
     * note's `content` and which are orphans that can be deleted.
     *
     * Cross-user because orphan cleanup is a device-level concern:
     * even if a user signs out, their local `file://` images remain
     * in `filesDir` and need to be reclaimable.
     */
    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL"
    )
    suspend fun getAllLiveNotesSync(): List<NoteEntity>

    /** V6.0 — all live, non-trashed notes with a scheduled reminder. */
    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND isTrashed = 0 AND reminderAt IS NOT NULL"
    )
    suspend fun getNotesWithActiveReminders(): List<NoteEntity>

    /**
     * V6.0 — update reminder fields without disturbing note text/sync conflict state.
     * Only for the phone moving a reminder by itself; it is not uploaded.
     */
    @Query(
        "UPDATE notes SET reminderAt = :reminderAt, reminderRepeat = :reminderRepeat, " +
        "reminderAlertMode = :reminderAlertMode WHERE id = :id"
    )
    suspend fun updateReminder(
        id: Long,
        reminderAt: Long?,
        reminderRepeat: String,
        reminderAlertMode: String
    )
}
