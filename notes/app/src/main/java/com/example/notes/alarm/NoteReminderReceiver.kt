package com.example.notes.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.notes.data.local.NoteDatabase
import com.example.notes.notification.NoteNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NoteReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return
        val isSnooze = intent.getBooleanExtra(NoteAlarmScheduler.EXTRA_IS_SNOOZE, false)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO + com.example.notes.util.BackgroundErrors).launch {
            try {
                if (isSnooze) ReminderLog.clearSnooze(context, noteId)
                val dao = NoteDatabase.getDatabase(context).noteDao()
                val note = dao.getNoteById(noteId) ?: return@launch
                if (!note.isLive || note.isTrashed) return@launch

                val shown = NoteNotificationHelper.showNoteReminder(context, note, dao.isNoteLocked(note.id))

                if (!isSnooze) {
                    if (shown) note.reminderAt?.let { ReminderLog.markShown(context, noteId, it) }
                    val currentTrigger = note.reminderAt ?: System.currentTimeMillis()
                    val nextTrigger = NoteAlarmScheduler.computeNextTrigger(
                        currentTriggerMillis = currentTrigger,
                        repeat = note.reminderRepeat
                    )
                    if (nextTrigger != null) {
                        dao.updateReminder(
                            id = note.id,
                            reminderAt = nextTrigger,
                            reminderRepeat = note.reminderRepeat,
                            reminderAlertMode = note.reminderAlertMode
                        )
                        NoteAlarmScheduler(context).scheduleReminder(
                            noteId = note.id,
                            triggerAtMillis = nextTrigger,
                            alertMode = note.reminderAlertMode
                        )
                    }
                    // For one-time reminders, keep reminderAt in DB so the note stays visible
                    // with a red overdue indicator until the user taps "Bajarildi" or updates/removes it.
                }
                com.example.notes.widget.NotesWidget.refresh(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
