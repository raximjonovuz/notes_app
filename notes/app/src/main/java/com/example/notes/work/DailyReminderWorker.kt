package com.example.notes.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.notes.MainActivity
import com.example.notes.R
import com.example.notes.util.Logger
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** The daily 20:00 notification. Off until the user turns it on in Settings. */
object ReminderConfig {
    private const val PREFS = "daily_reminder_prefs"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled).apply()
        // Sets the next alarm, or cancels the one that is waiting.
        DailyReminderWorker.schedule(context)
    }
}

/**
 * Worker that sends a daily reminder notification at 20:00 (8:00 PM)
 * to remind testers/users to open the app, test features, and record thoughts.
 */
class DailyReminderWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!ReminderConfig.isEnabled(appContext)) {
            Logger.d(TAG, "Daily reminder is disabled via ReminderConfig.")
            return Result.success()
        }

        try {
            sendNotificationNow(appContext)
            Logger.d(TAG, "Daily reminder notification sent successfully.")
        } catch (e: Exception) {
            Logger.e(TAG, "Failed to send daily reminder notification: ${e.message}")
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "DailyReminderWorker"
        const val WORK_NAME = "daily_tester_reminder_work"
        const val CHANNEL_ID = "notes_daily_reminder_channel"
        const val NOTIFICATION_ID = 2001
        private const val ALARM_REQUEST_CODE = 20010
        private const val TASHKENT_TZ_ID = "Asia/Tashkent"

        fun sendNotificationNow(context: Context) {
            createNotificationChannel(context)

            val s = com.example.notes.ui.i18n.LanguageManager.currentStrings(context)
            val dayIndex = (System.currentTimeMillis() / (1000 * 60 * 60 * 24)).toInt()
            val messages = s.reminderMessages
            val selected = messages[Math.abs(dayIndex) % messages.size]

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = com.example.notes.notification.NotificationIcons
                .apply(context, NotificationCompat.Builder(context, CHANNEL_ID))
                .setContentTitle(selected.first)
                .setContentText(selected.second)
                .setStyle(NotificationCompat.BigTextStyle().bigText(selected.second))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            val notificationManager = NotificationManagerCompat.from(context)
            if (notificationManager.areNotificationsEnabled()) {
                try {
                    notificationManager.notify(NOTIFICATION_ID, notification)
                } catch (e: SecurityException) {
                    Logger.w(TAG, "Missing notification permission: ${e.message}")
                }
            }
        }

        private fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val s = com.example.notes.ui.i18n.LanguageManager.currentStrings(context)
                val name = s.reminderChannelName
                val descriptionText = s.reminderChannelDescription
                val importance = NotificationManager.IMPORTANCE_DEFAULT
                val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                }
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.createNotificationChannel(channel)
            }
        }

        /**
         * Schedules the daily reminder at exact 20:00 Asia/Tashkent time using AlarmManager
         * (cancelling the old inexact WorkManager periodic job that drifted under Doze).
         */
        fun schedule(context: Context) {
            // Cancel legacy WorkManager periodic job so it never fires at random times.
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)

            val tashkentTz = java.util.TimeZone.getTimeZone(TASHKENT_TZ_ID)
            val now = Calendar.getInstance(tashkentTz)
            val target = Calendar.getInstance(tashkentTz).apply {
                set(Calendar.HOUR_OF_DAY, 20)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val intent = Intent(context, com.example.notes.alarm.DailyReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (!ReminderConfig.isEnabled(context)) {
                alarmManager.cancel(pendingIntent)
                return
            }

            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    target.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    target.timeInMillis,
                    pendingIntent
                )
            }
            Logger.d(TAG, "Scheduled exact daily reminder for 20:00 Asia/Tashkent (triggerAt=${target.timeInMillis})")
        }
    }
}
