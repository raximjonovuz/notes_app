package com.example.notes.data.repository

import android.content.Context
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDao
import com.example.notes.data.local.NotePin
import com.example.notes.data.local.SyncStore
import com.example.notes.alarm.ReminderRescheduler
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.replaceMediaUris
import com.example.notes.util.Logger
import com.example.notes.util.NoteLock
import com.example.notes.util.NoteSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * V5.3 — single source of truth for note persistence.
 *
 * 1. Every read is scoped to the currently-active user id.
 * 2. Every mutation bumps `dirtyRevision` so the push side can drain
 *    "needs sync" rows independently of `serverId`.
 * 3. Deletes are now soft-deletes (`deletedAt = now`) until the server
 *    acknowledges them via a subsequent pull that includes the
 *    tombstone; then the row is purged.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteRepository(
    private val noteDao: NoteDao,
    private val context: Context
) {

    private val _userIdFlow = MutableStateFlow(
        AuthStore.getActive(context)?.userId ?: 0
    )
    val userIdFlow = _userIdFlow.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + com.example.notes.util.BackgroundErrors)

    fun refreshActiveUser() {
        val newId = AuthStore.getActive(context)?.userId ?: 0
        val wasId = _userIdFlow.value
        Logger.d("NoteRepo", "refreshActiveUser: was=$wasId now=$newId")
        if (wasId != newId) {
            _userIdFlow.value = newId
            NoteLock.close()
        }
        ioScope.launch {
            // Runs on every start while signed in, not only at the moment of
            // sign-in: if the app was closed right then, the guest's notes
            // would stay hidden for good.
            if (newId != 0) {
                try {
                    val migrated = noteDao.migrateAnonymousNotesToUser(newId)
                    if (migrated > 0) {
                        Logger.d("NoteRepo", "migrated $migrated anonymous note(s) to userId=$newId")
                    }
                } catch (t: Throwable) {
                    Logger.w("NoteRepo", "anonymous-note migration failed", t)
                }
            }
            if (wasId != newId) {
                // Silence the previous account's reminders, set this one's.
                runCatching { ReminderRescheduler.run(context, noteDao) }
                    .onFailure { Logger.w("NoteRepo", "reminder reschedule failed", it) }
            }
        }
    }

    fun activeUserId(): Int = _userIdFlow.value

    private val searchIndex = NoteSearch.Index()

    private fun Flow<List<NoteEntity>>.matching(query: String): Flow<List<NoteEntity>> =
        map { searchIndex.filter(it, query) }.flowOn(Dispatchers.Default)

    /** For lists: a locked note shows its title and nothing of what is in it. */
    private fun Flow<List<NoteEntity>>.hidingLocked(): Flow<List<NoteEntity>> = map { all ->
        all.map { if (it.isLocked) it.copy(content = "", imageUris = "") else it }
    }

    val allNotes: Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getAllNotes(it) }.hidingLocked()
    val noteCount: Flow<Int> =
        userIdFlow.flatMapLatest { noteDao.getNoteCount(it) }

    fun searchNotes(query: String): Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getAllNotes(it) }.hidingLocked().matching(query)

    val favoriteNotes: Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getFavoriteNotes(it) }.hidingLocked()
    val favoriteCount: Flow<Int> =
        userIdFlow.flatMapLatest { noteDao.getFavoriteCount(it) }

    fun searchFavoriteNotes(query: String): Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getFavoriteNotes(it) }.hidingLocked().matching(query)

    val trashedNotes: Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getTrashedNotes(it) }.hidingLocked()

    val trashedCount: Flow<Int> =
        userIdFlow.flatMapLatest { noteDao.getTrashedCount(it) }

    fun searchTrashedNotes(query: String): Flow<List<NoteEntity>> =
        trashedNotes.matching(query)

    fun observeLocked(noteId: Long): Flow<Boolean> = noteDao.observeLocked(noteId)

    suspend fun isNoteLocked(noteId: Long): Boolean = noteDao.isNoteLocked(noteId)

    val lockedCount: Flow<Int> = userIdFlow.flatMapLatest { noteDao.countLocked(it) }

    suspend fun setLocked(noteIds: Collection<Long>, locked: Boolean) {
        noteDao.setLocked(noteIds, locked)
        // A reminder shown before the note was locked has its text.
        if (locked) noteIds.forEach {
            com.example.notes.notification.NoteNotificationHelper.cancelNotification(context, it)
        }
    }

    /**
     * Whether a first PIN may be made on this phone only by the owner of the
     * account: there are locked notes, or there may be, because the notes of
     * the account have not arrived yet.
     */
    suspend fun pinNeedsOwner(userId: Int): Boolean =
        noteDao.countLocked(userId).first() > 0 || (userId != 0 && SyncStore.getLastCursor(context, userId) == null)

    /** Notes the guest locked, waiting for their PIN to go into the account. 0 while nobody is signed in. */
    val lockedGuestNotes: Flow<Int> =
        userIdFlow.flatMapLatest { if (it == 0) flowOf(0) else noteDao.countLocked(0) }

    /** Call only after the guest's PIN: the account may be somebody else's. */
    suspend fun moveLockedGuestNotes() {
        val userId = activeUserId()
        if (userId == 0) return
        val takesPin = !NotePin.isSet(context, userId) && !pinNeedsOwner(userId)
        noteDao.migrateLockedGuestNotes(userId)
        if (takesPin) NotePin.moveGuestTo(context, userId) else NotePin.clear(context, 0)
        runCatching { ReminderRescheduler.run(context, noteDao) }
            .onFailure { Logger.w("NoteRepo", "reminder reschedule failed", it) }
    }

    val reminderNotes: Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getReminderNotes(it) }.hidingLocked()
    val reminderCount: Flow<Int> =
        userIdFlow.flatMapLatest { noteDao.getReminderCount(it) }

    fun searchReminderNotes(query: String): Flow<List<NoteEntity>> =
        userIdFlow.flatMapLatest { noteDao.getReminderNotes(it) }.hidingLocked().matching(query)

    suspend fun countAccountNotes(): Int = noteDao.countAccountNotes()

    suspend fun getNoteById(id: Long): NoteEntity? =
        noteDao.getNoteById(id)

    /**
     * V5.3.4 / B3 — first-insert. `serverId` is now stamped with a
     * locally-generated UUID at insert time, not at push time. The
     * server's UPSERT (B3) accepts our UUID and echoes it back
     * unchanged, so the local row's `serverId` and primary key never
     * need to change after the first push — and the UNIQUE index on
     * `serverId` is now safe.
     *
     * dirtyRevision=1 means "needs push at first chance".
     */
    suspend fun insertNote(note: NoteEntity, userId: Int = activeUserId()): Long {
        val stamped = note.copy(
            userId = userId,
            serverId = note.serverId ?: java.util.UUID.randomUUID().toString(),
            dirtyRevision = 1,
            lastSyncedRevision = 0
        ).withUnsentPinAndReminder()
        return noteDao.insertNote(stamped)
    }

    /**
     * V5.3 — every mutation calls this so the push side sees the row.
     * dirtyRevision is bumped over lastSyncedRevision by exactly 1 (or
     * more if the caller needs a stronger signal — caller just bumps
     * again before [noteDao.markSynced] is called from the sync repo).
     *
     * B12 — this variant updates `updatedAt`, so the note jumps to the
     * top of any "ORDER BY updatedAt DESC" list. Reserved for content
     * edits (the editor's [com.example.notes.ui.edit.NoteEditViewModel]
     * and the save path). For non-content flips — favourite, pin,
     * background colour, move-to-trash — call [bumpDirtyMeta] instead
     * so the list ordering stays stable while the user is reorganising.
     */
    private suspend fun bumpDirty(note: NoteEntity, now: Long = System.currentTimeMillis()): NoteEntity {
        val edited = note.copy(updatedAt = now)
        return noteDao.saveUserEdit(edited) ?: reinsert(edited)
    }

    /**
     * The row disappeared while the user was still editing it (deleted on
     * another device). Keep the text as a new note instead of losing it.
     */
    private suspend fun reinsert(note: NoteEntity): NoteEntity {
        val fresh = note.copy(
            serverId = null,
            serverChangeId = 0,
            serverUpdatedAt = 0,
            baseTitle = null,
            baseContent = null,
            deletedAt = null
        )
        insertNote(fresh)
        return noteDao.getNoteById(note.id) ?: fresh
    }

    /**
     * B12 — same dirty-bump semantics as [bumpDirty] but does NOT
     * touch `updatedAt`. The note still syncs on the next push
     * (dirtyRevision > lastSyncedRevision) but its list position is
     * unchanged, so toggling the star on five notes in a row doesn't
     * shuffle them.
     */
    private suspend fun bumpDirtyMeta(note: NoteEntity): NoteEntity {
        return noteDao.saveUserEdit(note) ?: note
    }

    suspend fun updateNote(note: NoteEntity) = bumpDirty(note)

    /**
     * Editor save. Returns null, writing nothing, when the stored text is no
     * longer [expectedContent]; the caller re-reads the row and decides.
     */
    suspend fun updateNoteIfContent(note: NoteEntity, expectedContent: String): NoteEntity? {
        if (noteDao.getNoteById(note.id) == null) return reinsert(note)
        return noteDao.saveUserEdit(note.copy(updatedAt = System.currentTimeMillis()), expectedContent)
    }

    /**
     * An upload finished: swap the local file address for the server one in
     * the note as it is stored now, leaving everything else alone.
     */
    suspend fun replaceMediaUri(noteId: Long, localUri: String, remoteUrl: String): Boolean =
        noteDao.replaceMediaUris(noteId, mapOf(localUri to remoteUrl)) != null

    suspend fun deleteNote(note: NoteEntity) {
        // V5.3 — soft-delete (BUG 2 fix). The row stays around until
        // the server has acknowledged the tombstone (serverChangeId > 0).
        noteDao.softDeleteNote(note.id, System.currentTimeMillis())
    }

    /**
     * V5.3 — purge once the server has confirmed the soft-delete
     * (called after a successful sync round-trip).
     */
    suspend fun purgeHardDelete(id: Long) = noteDao.purgeNoteById(id)

    suspend fun toggleFavorite(note: NoteEntity) = bumpDirtyMeta(
        (noteDao.getNoteById(note.id) ?: note).copy(isFavorite = !note.isFavorite)
    )

    suspend fun togglePin(note: NoteEntity) = bumpDirtyMeta(
        (noteDao.getNoteById(note.id) ?: note).copy(isPinned = !note.isPinned)
    )

    /**
     * V5.3 — moving to trash still flips the user-facing flag, but the
     * actual delete-from-server happens via a dedicated
     * `syncRepository.deleteOnServer` call from the list VM.
     *
     * B12 — uses [bumpDirtyMeta] so the trashed note keeps its
     * position in the "All Notes" view (which is already filtered by
     * `isTrashed = 0`); the next push will tell the server the row is
     * trashed so other devices' trash views pick it up.
     */
    suspend fun moveToTrash(note: NoteEntity) = bumpDirtyMeta(
        (noteDao.getNoteById(note.id) ?: note).copy(isTrashed = true, deletedAt = null)
    )

    suspend fun restoreFromTrash(note: NoteEntity) = bumpDirtyMeta(
        // Read again: the list has a locked note without its text.
        (noteDao.getNoteById(note.id) ?: note).copy(isTrashed = false, deletedAt = null)
    )
}
