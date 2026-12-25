package com.example.notes.alarm

import android.content.Context
import androidx.core.content.edit
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDao
import com.example.notes.data.local.NoteEntity
import com.example.notes.notification.NoteNotificationHelper
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the phone has to be told about reminders that Android itself forgets. */
object ReminderLog {
    private const val PREFS = "note_reminder_log"
    private const val KEY_SINCE = "tracking_since"
    private const val KEY_ZONE = "time_zone"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun markShown(context: Context, noteId: Long, triggerAt: Long) =
        prefs(context).edit { putLong("shown_$noteId", triggerAt) }

    fun wasShown(context: Context, noteId: Long, triggerAt: Long): Boolean =
        prefs(context).getLong("shown_$noteId", 0L) == triggerAt

    fun setSnooze(context: Context, noteId: Long, at: Long) = prefs(context).edit { putLong("snooze_$noteId", at) }

    fun clearSnooze(context: Context, noteId: Long) = prefs(context).edit { remove("snooze_$noteId") }

    fun snoozes(context: Context): Map<Long, Long> = prefs(context).all.mapNotNull { (key, value) ->
        val id = key.removePrefix("snooze_").takeIf { it != key }?.toLongOrNull() ?: return@mapNotNull null
        (value as? Long)?.let { id to it }
    }.toMap()

    /**
     * When this log began. Reminders older than that may have been shown by a
     * previous app version, so they are never reported as missed.
     */
    fun trackingSince(context: Context, now: Long): Long {
        val p = prefs(context)
        if (!p.contains(KEY_SINCE)) p.edit { putLong(KEY_SINCE, now) }
        return p.getLong(KEY_SINCE, now)
    }

    /** Returns the zone reminders were last scheduled in, and stores [current]. */
    fun swapZone(context: Context, current: String): String {
        val p = prefs(context)
        val old = p.getString(KEY_ZONE, null) ?: current
        if (old != current || !p.contains(KEY_ZONE)) p.edit { putString(KEY_ZONE, current) }
        return old
    }
}

/**
 * Puts every reminder back into AlarmManager. Alarms are lost on reboot and
 * when the app is force-stopped (some phones do that on their own), so this
 * runs on every app start as well as on system events and when the account
 * changes. Scheduling the same reminder twice replaces the first one.
 *
 * Only the signed-in account's reminders ring. Another account's notes stay in
 * the database after sign-out, but must not appear in notifications.
 */
object ReminderRescheduler {

    private val mutex = Mutex()

    suspend fun run(context: Context, dao: NoteDao, now: Long = System.currentTimeMillis()) = mutex.withLock {
        val scheduler = NoteAlarmScheduler(context)
        val since = ReminderLog.trackingSince(context, now)
        val zone = TimeZone.getDefault()
        val oldZone = TimeZone.getTimeZone(ReminderLog.swapZone(context, zone.id))
        val snoozes = ReminderLog.snoozes(context)

        val activeUser = AuthStore.getActive(context)?.userId ?: 0

        val notes = dao.getNotesWithActiveReminders()
        for (note in notes) {
            if (!note.belongsTo(activeUser)) {
                silence(context, scheduler, note.id)
                continue
            }
            val stored = note.reminderAt ?: continue
            val repeats = note.reminderRepeat != NoteAlarmScheduler.REPEAT_NONE
            // "Every day at 08:00" means 08:00 where the user is now.
            val trigger = if (repeats && stored > now) sameWallClock(stored, oldZone, zone) else stored

            if (trigger > now) {
                if (trigger != stored) saveTrigger(dao, note, trigger)
                scheduler.scheduleReminder(note.id, trigger, note.reminderAlertMode)
                continue
            }
            if (trigger >= since && !ReminderLog.wasShown(context, note.id, trigger)) {
                // The phone was off or the app was stopped at that time.
                if (NoteNotificationHelper.showNoteReminder(context, note, dao.isNoteLocked(note.id))) {
                    ReminderLog.markShown(context, note.id, trigger)
                }
            }
            val next = NoteAlarmScheduler.computeNextTrigger(trigger, note.reminderRepeat, now)
            if (next != null) {
                saveTrigger(dao, note, next)
                scheduler.scheduleReminder(note.id, next, note.reminderAlertMode)
            }
        }

        for ((noteId, at) in snoozes) {
            val note = dao.getNoteById(noteId)
            if (note == null || !note.isLive || note.isTrashed) {
                ReminderLog.clearSnooze(context, noteId)
            } else if (!note.belongsTo(activeUser)) {
                silence(context, scheduler, noteId)
            } else {
                // A snooze that passed while the phone was off fires right away.
                scheduler.scheduleSnoozeAt(noteId, maxOf(at, now + 1_000L), note.reminderAlertMode)
            }
        }
    }

    /** User 0 is a guest; right after sign-in those notes are about to move to the account. */
    private fun NoteEntity.belongsTo(activeUser: Int) = userId == activeUser || userId == 0

    private fun silence(context: Context, scheduler: NoteAlarmScheduler, noteId: Long) {
        scheduler.cancelReminder(noteId)
        NoteNotificationHelper.cancelNotification(context, noteId)
    }

    private suspend fun saveTrigger(dao: NoteDao, note: NoteEntity, trigger: Long) =
        dao.updateReminder(note.id, trigger, note.reminderRepeat, note.reminderAlertMode)

    internal fun sameWallClock(at: Long, from: TimeZone, to: TimeZone): Long {
        if (from.id == to.id) return at
        val old = Calendar.getInstance(from).apply { timeInMillis = at }
        return Calendar.getInstance(to).apply {
            clear()
            set(
                old.get(Calendar.YEAR), old.get(Calendar.MONTH), old.get(Calendar.DAY_OF_MONTH),
                old.get(Calendar.HOUR_OF_DAY), old.get(Calendar.MINUTE), old.get(Calendar.SECOND)
            )
        }.timeInMillis
    }
}
