package com.example.notes.data.repository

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
    fun `a guest's notes stay with the guest`() = runBlocking {
        db.noteDao().insertNote(NoteEntity(id = 1, title = "guest", serverId = "g", userId = 0))
        NoteRepository(db.noteDao(), context).refreshActiveUser()
        delay(200)
        assertEquals(0, db.noteDao().getNoteById(1)!!.userId)
    }
}
