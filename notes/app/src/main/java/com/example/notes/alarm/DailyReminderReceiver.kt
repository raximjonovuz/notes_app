package com.example.notes.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.notes.work.DailyReminderWorker
import com.example.notes.work.ReminderConfig

/**
 * Fires at exact 20:00 Asia/Tashkent time via AlarmManager, posts the daily
 * reminder notification, and schedules the next day's 20:00 alarm.
 */
class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ReminderConfig.isEnabled(context)) return
        DailyReminderWorker.sendNotificationNow(context)
        DailyReminderWorker.schedule(context)
    }
}
