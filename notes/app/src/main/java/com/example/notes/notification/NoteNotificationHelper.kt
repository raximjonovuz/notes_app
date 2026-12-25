package com.example.notes.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.notes.MainActivity
import com.example.notes.R
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.util.Logger

object NoteNotificationHelper {

    private const val TAG = "NoteNotificationHelper"
    const val CHANNEL_REMINDER_SOUND = "smartnotes_note_reminder_sound"
    const val CHANNEL_REMINDER_ALARM = "smartnotes_note_reminder_alarm"

    private const val ACTION_SNOOZE_OFFSET = 30_000
    private const val ACTION_DONE_OFFSET = 60_000

    fun notificationIdFor(noteId: Long): Int = 3000 + (noteId.toInt() and 0x7FFF)

    fun ensureChannelsCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Calling this again for an existing channel only updates its name and
        // description, which is how they follow the app language.
        val s = LanguageManager.currentStrings(context).reminders
        run {
            val soundChannel = NotificationChannel(
                CHANNEL_REMINDER_SOUND,
                s.channelNotification,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = s.channelNotificationDescription
                enableVibration(true)
            }
            manager.createNotificationChannel(soundChannel)
        }

        run {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val alarmChannel = NotificationChannel(
                CHANNEL_REMINDER_ALARM,
                s.channelAlarm,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = s.channelAlarmDescription
                setSound(alarmUri, audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 500)
            }
            manager.createNotificationChannel(alarmChannel)
        }
    }

    /** Returns false when the system does not let the app show notifications. */
    fun showNoteReminder(context: Context, note: NoteEntity): Boolean {
        ensureChannelsCreated(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        val notifId = notificationIdFor(note.id)
        val isAlarm = note.reminderAlertMode == NoteAlarmScheduler.ALERT_ALARM
        val channelId = if (isAlarm) CHANNEL_REMINDER_ALARM else CHANNEL_REMINDER_SOUND

        val s = LanguageManager.currentStrings(context).reminders
        val titleText = note.title.trim().ifBlank { s.untitledNote }
        val plainPreview = extractPlainPreview(note.content).ifBlank { titleText }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, note.id)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NoteNotificationActionReceiver::class.java).apply {
            action = NoteNotificationActionReceiver.ACTION_SNOOZE
            putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, note.id)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (note.id.toInt() and 0x7FFF) + ACTION_SNOOZE_OFFSET,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, NoteNotificationActionReceiver::class.java).apply {
            action = NoteNotificationActionReceiver.ACTION_DONE
            putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, note.id)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            (note.id.toInt() and 0x7FFF) + ACTION_DONE_OFFSET,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationIcons.apply(context, NotificationCompat.Builder(context, channelId))
            .setContentTitle(titleText)
            .setContentText(plainPreview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(plainPreview))
            .setPriority(if (isAlarm) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .addAction(0, s.snooze, snoozePendingIntent)
            .addAction(0, s.done, donePendingIntent)

        return try {
            manager.notify(notifId, builder.build())
            true
        } catch (e: SecurityException) {
            Logger.w(TAG, "Missing notification permission: ${e.message}")
            false
        }
    }

    fun cancelNotification(context: Context, noteId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(noteId))
    }

    private fun extractPlainPreview(rawContent: String): String {
        return runCatching {
            parseBlocksFromContent(rawContent)
                .filterIsInstance<com.example.notes.ui.edit.ContentBlock.TextBlock>()
                .joinToString("\n") { it.text.trim() }
                .trim()
                .take(240)
        }.getOrDefault(rawContent.take(240))
    }
}
