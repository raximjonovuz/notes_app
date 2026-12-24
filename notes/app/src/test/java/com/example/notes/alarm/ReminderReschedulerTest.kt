package com.example.notes.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.NoteDao
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class ReminderReschedulerTest {
    private val hour = 3_600_000L
    private val now = System.currentTimeMillis()
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var dao: NoteDao
    private val zone = TimeZone.getDefault()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        dao = db.noteDao()
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(zone)
        db.close()
    }

    private fun alarms() = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms
    private fun shown() = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).size()
    private suspend fun add(at: Long, repeat: String = "NONE") =
        dao.insertNote(NoteEntity(id = 1, title = "t", serverId = "s", reminderAt = at, reminderRepeat = repeat))

    @Test
    fun `future reminder is set again on start, without duplicates`() = runBlocking {
        add(now + hour)
        ReminderRescheduler.run(context, dao, now)
        ReminderRescheduler.run(context, dao, now)
        assertEquals(listOf(now + hour), alarms().map { it.triggerAtTime })
        assertEquals(0, shown())
    }

    @Test
    fun `reminder missed while the phone was off is shown once`() = runBlocking {
        ReminderRescheduler.run(context, dao, now - 3 * hour) // log starts
        add(now - hour)
        ReminderRescheduler.run(context, dao, now)
        assertEquals(1, shown())
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        ReminderRescheduler.run(context, dao, now)
        assertEquals(0, shown())
    }

    @Test
    fun `old reminders are not reported after the app update`() = runBlocking {
        add(now - 48 * hour)
        ReminderRescheduler.run(context, dao, now)
        assertEquals(0, shown())
    }

    @Test
    fun `daily reminder keeps its local hour in a new time zone`() = runBlocking {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tashkent"))
        add(now + 10 * hour, "DAILY")
        ReminderRescheduler.run(context, dao, now)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul")) // two hours behind
        ReminderRescheduler.run(context, dao, now)
        assertEquals((now + 12 * hour) / 1000, dao.getNoteById(1)!!.reminderAt!! / 1000)
    }

    @Test
    fun `snooze survives a restart`() = runBlocking {
        add(now - 48 * hour)
        ReminderLog.setSnooze(context, 1, now + hour)
        ReminderRescheduler.run(context, dao, now)
        assertEquals(listOf(now + hour), alarms().map { it.triggerAtTime })
    }
}
