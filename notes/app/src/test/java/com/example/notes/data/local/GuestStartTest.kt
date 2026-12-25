package com.example.notes.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.GuestStart.EntryNotice.HIDDEN_NOTES
import com.example.notes.data.local.GuestStart.EntryNotice.NOT_SIGNED_IN
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class GuestStartTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    @After
    fun forgetAnswer() {
        GuestStart.askedThisStart = false
    }

    @Test
    fun `offered after the first note, again at the fifth, then never`() {
        assertFalse(GuestStart.shouldOfferSignIn(context, 0))
        assertTrue(GuestStart.shouldOfferSignIn(context, 1))
        GuestStart.dismissSignInOffer(context, 1)
        assertFalse(GuestStart.shouldOfferSignIn(context, 4))
        assertTrue(GuestStart.shouldOfferSignIn(context, 5))
        GuestStart.dismissSignInOffer(context, 5)
        assertFalse(GuestStart.shouldOfferSignIn(context, 100))
    }

    @Test
    fun `guest who already has many notes is not asked twice in a row`() {
        assertTrue(GuestStart.shouldOfferSignIn(context, 30))
        GuestStart.dismissSignInOffer(context, 30)
        assertFalse(GuestStart.shouldOfferSignIn(context, 31))
        assertTrue(GuestStart.shouldOfferSignIn(context, 34))
    }

    @Test
    fun `a guest is told once per version that nobody is signed in`() {
        assertEquals(NOT_SIGNED_IN, GuestStart.entryNotice(context, 0, version = 18))
        // Not answered (app closed): said again.
        assertEquals(NOT_SIGNED_IN, GuestStart.entryNotice(context, 0, version = 18))
        GuestStart.answerEntryNotice(context, version = 18)
        assertNull(GuestStart.entryNotice(context, 0, version = 18))
        GuestStart.askedThisStart = false
        assertNull(GuestStart.entryNotice(context, 0, version = 18))
        assertEquals(NOT_SIGNED_IN, GuestStart.entryNotice(context, 0, version = 19))
    }

    @Test
    fun `hidden account notes are announced at every start`() {
        GuestStart.answerEntryNotice(context, version = 18)
        assertNull(GuestStart.entryNotice(context, 3, version = 18))
        GuestStart.askedThisStart = false
        assertEquals(HIDDEN_NOTES, GuestStart.entryNotice(context, 3, version = 18))
    }

    @Test
    fun `only live notes of an account count as hidden`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.noteDao()
        dao.insertNote(NoteEntity(serverId = "guest", userId = 0))
        dao.insertNote(NoteEntity(serverId = "live", userId = 7))
        dao.insertNote(NoteEntity(serverId = "trash", userId = 7, isTrashed = true))
        dao.insertNote(NoteEntity(serverId = "gone", userId = 7, deletedAt = 1L))
        assertEquals(1, dao.countAccountNotes())
        db.close()
    }
}
