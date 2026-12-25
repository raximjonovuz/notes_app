package com.example.notes.backup

import android.net.Uri
import android.provider.DocumentsContract
import com.example.notes.NotesApplication
import com.example.notes.alarm.ReminderRescheduler
import com.example.notes.data.local.AuthStore
import com.example.notes.util.Logger
import com.example.notes.util.SyncTrigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves and restores the backup file. Goes on when the user leaves the settings. */
object BackupManager {

    sealed interface State {
        data object Idle : State
        data object Working : State
        data class Saved(val result: NotesBackup.Written) : State
        data class Restored(val result: NotesBackup.Restored) : State
        data object NothingToSave : State
        data object SaveFailed : State
        data object RestoreFailed : State
        data object NotABackup : State
        data object NewerBackup : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state = _state.asStateFlow()

    fun suggestFileName(now: Long = System.currentTimeMillis()): String =
        "SmartNotes-${SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date(now))}.zip"

    /** The user has read the result. */
    fun dismiss() = _state.value.let { if (it != State.Working) _state.compareAndSet(it, State.Idle) }

    fun save(app: NotesApplication, target: Uri) = start(app, State.SaveFailed) {
        var complete = false
        try {
            val userId = activeUser(app)
            val notes = app.database.noteDao().getAllNotesSnapshot(userId)
            if (notes.isEmpty()) return@start State.NothingToSave
            val result = open(app, target).use { NotesBackup.write(app, notes, userId, it) }
            complete = true
            State.Saved(result)
        } finally {
            // Half a backup looks like a good one until the day it is needed.
            if (!complete) {
                runCatching { DocumentsContract.deleteDocument(app.contentResolver, target) }
            }
        }
    }

    fun restore(app: NotesApplication, source: Uri) = start(app, State.RestoreFailed) {
        val input = app.contentResolver.openInputStream(source) ?: throw IOException("no stream for the backup")
        try {
            val dao = app.database.noteDao()
            State.Restored(input.use { NotesBackup.restore(app, dao, app.repository, activeUser(app), it) })
        } finally {
            // Also after an error: the notes added before it are real ones.
            runCatching { ReminderRescheduler.run(app, app.database.noteDao()) }
                .onFailure { Logger.w("BackupManager", "reminders were not set", it) }
            app.syncTrigger.requestSync(SyncTrigger.TriggerReason.Restore)
        }
    }

    private fun activeUser(app: NotesApplication) = AuthStore.getActive(app)?.userId ?: 0

    private fun open(app: NotesApplication, target: Uri) =
        // "wt" empties an existing file first; not every storage app knows it.
        (runCatching { app.contentResolver.openOutputStream(target, "wt") }.getOrNull()
            ?: app.contentResolver.openOutputStream(target, "w"))
            ?: throw IOException("no stream for the backup")

    private fun start(app: NotesApplication, failed: State, block: suspend () -> State) {
        val before = _state.value
        if (before == State.Working || !_state.compareAndSet(before, State.Working)) return
        app.applicationScope.launch(Dispatchers.IO) {
            _state.value = try {
                block()
            } catch (_: NotesBackup.NotABackupException) {
                State.NotABackup
            } catch (_: NotesBackup.NewerBackupException) {
                State.NewerBackup
            } catch (t: Throwable) {
                // Throwable: a huge file can also end in OutOfMemoryError.
                Logger.w("BackupManager", "backup failed", t)
                failed
            }
        }
    }
}
