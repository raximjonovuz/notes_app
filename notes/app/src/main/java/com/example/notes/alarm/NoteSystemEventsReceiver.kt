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
        CoroutineScope(Dispatchers.IO + com.example.notes.util.BackgroundErrors).launch {
            try {
                // Also reschedule the daily 20:00 Asia/Tashkent reminder
                com.example.notes.work.DailyReminderWorker.schedule(context)

                ReminderRescheduler.run(context, NoteDatabase.getDatabase(context).noteDao())
            } finally {
                pendingResult.finish()
            }
        }
    }
}
