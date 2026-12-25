package com.example.notes.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.notes.NotesApplication
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.data.local.NoteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NoteNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO + com.example.notes.util.BackgroundErrors).launch {
            try {
                val dao = NoteDatabase.getDatabase(context).noteDao()
                val note = dao.getNoteById(noteId)
                val scheduler = NoteAlarmScheduler(context)

                when (intent.action) {
                    ACTION_SNOOZE -> {
                        NoteNotificationHelper.cancelNotification(context, noteId)
                        if (note != null && note.isLive && !note.isTrashed) {
                            scheduler.scheduleSnooze(note.id, note.reminderAlertMode, delayMinutes = 10)
                        }
                    }
                    ACTION_DONE -> {
                        NoteNotificationHelper.cancelNotification(context, noteId)
                        if (note != null && note.reminderRepeat == NoteAlarmScheduler.REPEAT_NONE) {
                            scheduler.cancelReminder(noteId)
                            dao.finishReminder(noteId)
                            // So the other phone stops reminding too.
                            (context.applicationContext as? NotesApplication)
                                ?.syncRepository?.pushLocalChangesDebounced()
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.notes.ACTION_REMINDER_SNOOZE"
        const val ACTION_DONE = "com.example.notes.ACTION_REMINDER_DONE"
    }
}
