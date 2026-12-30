package com.example.notes.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.notes.MainActivity
import com.example.notes.data.local.NoteEntity
import java.util.Calendar

/**
 * Schedules and cancels exact per-note reminders using [AlarmManager].
 * Adapted from Eslat-app's AlarmScheduler:
 * - ALARM mode uses [AlarmManager.setAlarmClock] when exact alarms are allowed.
 * - SOUND mode uses [AlarmManager.setExactAndAllowWhileIdle] (with graceful fallback).
 */
class NoteAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleReminder(note: NoteEntity) {
        val triggerAt = note.reminderAt ?: return
        if (triggerAt <= System.currentTimeMillis()) return
        scheduleReminder(
            noteId = note.id,
            triggerAtMillis = triggerAt,
            alertMode = note.reminderAlertMode
        )
    }

    fun scheduleReminder(
        noteId: Long,
        triggerAtMillis: Long,
        alertMode: String = ALERT_SOUND
    ) {
        if (noteId <= 0L) return
        val pendingIntent = buildReminderPendingIntent(noteId, isSnooze = false)
        scheduleInternal(
            triggerAtMillis = triggerAtMillis,
            pendingIntent = pendingIntent,
            useAlarmClock = alertMode == ALERT_ALARM,
            noteId = noteId
        )
    }

    fun scheduleSnooze(noteId: Long, alertMode: String = ALERT_SOUND, delayMinutes: Int = 10) {
        scheduleSnoozeAt(noteId, System.currentTimeMillis() + delayMinutes * 60_000L, alertMode)
    }

    fun scheduleSnoozeAt(noteId: Long, triggerAt: Long, alertMode: String) {
        if (noteId <= 0L) return
        ReminderLog.setSnooze(context, noteId, triggerAt)
        val pendingIntent = buildReminderPendingIntent(noteId, isSnooze = true)
        scheduleInternal(
            triggerAtMillis = triggerAt,
            pendingIntent = pendingIntent,
            useAlarmClock = alertMode == ALERT_ALARM,
            noteId = noteId
        )
    }

    fun cancelReminder(noteId: Long) {
        if (noteId <= 0L) return
        ReminderLog.clearSnooze(context, noteId)
        alarmManager.cancel(buildReminderPendingIntent(noteId, isSnooze = false))
        alarmManager.cancel(buildReminderPendingIntent(noteId, isSnooze = true))
    }

    private fun scheduleInternal(
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        useAlarmClock: Boolean,
        noteId: Long
    ) {
        if (useAlarmClock && canScheduleExactAlarms()) {
            val showIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_NOTE_ID, noteId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showPending = PendingIntent.getActivity(
                context,
                (noteId.toInt() and 0x7FFF) + SHOW_INTENT_OFFSET,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPending)
            alarmManager.setAlarmClock(info, pendingIntent)
            return
        }

        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildReminderPendingIntent(noteId: Long, isSnooze: Boolean): PendingIntent {
        val intent = Intent(context, NoteReminderReceiver::class.java).apply {
            action = ACTION_NOTE_REMINDER
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val reqCode = (noteId.toInt() and 0x7FFF) + if (isSnooze) SNOOZE_OFFSET else REMINDER_OFFSET
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_NOTE_REMINDER = "com.example.notes.ACTION_NOTE_REMINDER"
        const val EXTRA_NOTE_ID = "extra_note_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"

        const val REPEAT_NONE = "NONE"
        const val REPEAT_DAILY = "DAILY"
        const val REPEAT_WEEKLY = "WEEKLY"
        const val REPEAT_MONTHLY = "MONTHLY"

        /**
         * The monthly rule for a day of the month. Days that some months lack
         * are kept in the rule, so that the 31st does not drift to the 28th.
         */
        fun monthly(day: Int): String = if (day > 28) "$REPEAT_MONTHLY:$day" else REPEAT_MONTHLY

        fun isMonthly(repeat: String): Boolean = repeat.matches(Regex("MONTHLY(:(29|30|31))?"))

        const val ALERT_SOUND = "SOUND"
        const val ALERT_ALARM = "ALARM"

        private const val REMINDER_OFFSET = 10_000
        private const val SNOOZE_OFFSET = 40_000
        private const val SHOW_INTENT_OFFSET = 70_000

        /** Computes the next trigger timestamp for repeating reminders. */
        fun computeNextTrigger(currentTriggerMillis: Long, repeat: String, nowMillis: Long = System.currentTimeMillis()): Long? {
            if (repeat == REPEAT_NONE) return null
            val cal = Calendar.getInstance().apply { timeInMillis = currentTriggerMillis }
            if (isMonthly(repeat)) {
                val day = repeat.substringAfter(':', "").toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                var months = 0
                var next = cal
                while (next.timeInMillis <= nowMillis) {
                    months++
                    next = (cal.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, months)
                        set(Calendar.DAY_OF_MONTH, minOf(day, getActualMaximum(Calendar.DAY_OF_MONTH)))
                    }
                }
                return next.timeInMillis
            }
            val stepDays = when (repeat) {
                REPEAT_DAILY -> 1
                REPEAT_WEEKLY -> 7
                else -> return null
            }
            while (cal.timeInMillis <= nowMillis) {
                cal.add(Calendar.DAY_OF_YEAR, stepDays)
            }
            return cal.timeInMillis
        }
    }
}
