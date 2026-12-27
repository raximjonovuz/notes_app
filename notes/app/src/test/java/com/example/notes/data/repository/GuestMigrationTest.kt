package com.example.notes.data.repository

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import kotlinx.coroutines.flow.first
import com.example.notes.data.local.SyncStore
import com.example.notes.data.local.NotePin
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class GuestMigrationTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        AuthStore.clearAll(context)
        NotePin.clear(context, 0)
        NotePin.clear(context, 7)
        context.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db.close()
    }

    @Test
    fun `guest notes left behind by a closed app are claimed on the next start`() = runBlocking {
        // The session was saved, then the app died before the notes were moved.
        AuthStore.saveOrUpdate(context, AuthStore.Session("a@example.com", 7, "token"))
        db.noteDao().insertNote(NoteEntity(id = 1, title = "guest", serverId = "g", userId = 0))
        db.noteDao().insertNote(NoteEntity(id = 2, title = "other", serverId = "o", userId = 9))

        NoteRepository(db.noteDao(), context).refreshActiveUser()

        withTimeout(5_000) { while (db.noteDao().getNoteById(1)!!.userId != 7) delay(20) }
        assertEquals(9, db.noteDao().getNoteById(2)!!.userId)
    }

    @Test
    fun `the guest's locked notes and PIN go along only after the PIN`() = runBlocking {
        NotePin.key = { null }
        NotePin.set(context, 0, "123456")
        AuthStore.saveOrUpdate(context, AuthStore.Session("a@example.com", 7, "token"))
        SyncStore.setLastCursor(context, 7, 0L)
        db.noteDao().insertNote(NoteEntity(id = 1, title = "open", serverId = "g", userId = 0))
        db.noteDao().insertNote(NoteEntity(id = 2, title = "locked", serverId = "l", userId = 0, folder = "locked", isLocked = true))
        val notes = NoteRepository(db.noteDao(), context)
        notes.refreshActiveUser()
        withTimeout(5_000) { while (db.noteDao().getNoteById(1)!!.userId != 7) delay(20) }
        assertEquals(0, db.noteDao().getNoteById(2)!!.userId)
        assertEquals(1, notes.lockedGuestNotes.first())

        notes.moveLockedGuestNotes()
        assertEquals(7, db.noteDao().getNoteById(2)!!.userId)
        assertEquals(NotePin.Check.OK, NotePin.check(context, 7, "123456"))
        assertFalse(NotePin.isSet(context, 0))
    }

    @Test
    fun `a guest's PIN does not open what the account had locked elsewhere`() = runBlocking {
        NotePin.key = { null }
        NotePin.set(context, 0, "123456")
        AuthStore.saveOrUpdate(context, AuthStore.Session("a@example.com", 7, "token"))
        db.noteDao().insertNote(NoteEntity(id = 2, serverId = "l", userId = 0, folder = "locked", isLocked = true))
        val notes = NoteRepository(db.noteDao(), context)
        assertTrue("its notes have not arrived yet", notes.pinNeedsOwner(7))
        SyncStore.setLastCursor(context, 7, 0L)
        assertFalse(notes.pinNeedsOwner(7))
        db.noteDao().insertNote(NoteEntity(id = 3, serverId = "x", userId = 7, folder = "locked", isLocked = true))
        assertTrue(notes.pinNeedsOwner(7))
        notes.moveLockedGuestNotes()
        assertEquals(7, db.noteDao().getNoteById(2)!!.userId)
        assertFalse(NotePin.isSet(context, 7))
    }

    @Test
    fun `a guest's notes stay with the guest`() = runBlocking {
        db.noteDao().insertNote(NoteEntity(id = 1, title = "guest", serverId = "g", userId = 0))
        NoteRepository(db.noteDao(), context).refreshActiveUser()
        delay(200)
        assertEquals(0, db.noteDao().getNoteById(1)!!.userId)
    }
}
