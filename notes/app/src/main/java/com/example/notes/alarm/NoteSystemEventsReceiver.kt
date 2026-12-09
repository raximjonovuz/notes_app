package com.example.notes.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.notes.data.local.NoteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reschedules all active note reminders after device reboot, app update,
 * time/timezone change, or exact-alarm permission grant.
 */
class NoteSystemEventsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Also reschedule the daily 20:00 Asia/Tashkent reminder
                com.example.notes.work.DailyReminderWorker.schedule(context)

                val dao = NoteDatabase.getDatabase(context).noteDao()
                val scheduler = NoteAlarmScheduler(context)
                val now = System.currentTimeMillis()

                for (note in dao.getNotesWithActiveReminders()) {
                    val trigger = note.reminderAt ?: continue
                    if (trigger > now) {
                        scheduler.scheduleReminder(note.id, trigger, note.reminderAlertMode)
                    } else {
                        val next = NoteAlarmScheduler.computeNextTrigger(trigger, note.reminderRepeat, now)
                        if (next != null) {
                            dao.updateReminder(note.id, next, note.reminderRepeat, note.reminderAlertMode)
                            scheduler.scheduleReminder(note.id, next, note.reminderAlertMode)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
