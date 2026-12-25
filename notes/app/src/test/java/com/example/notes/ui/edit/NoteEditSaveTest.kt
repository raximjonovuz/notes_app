package com.example.notes.ui.edit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.remote.NotesSyncRepository
import com.example.notes.data.repository.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The editor is open while a sync brings another device's version of the same note. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class NoteEditSaveTest {
    private lateinit var db: NoteDatabase
    private lateinit var notes: NoteRepository
    private lateinit var vm: NoteEditViewModel
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun doc(text: String) = serializeBlocksToContent(listOf(ContentBlock.TextBlock(text = text)))
    private suspend fun row() = db.noteDao().getNoteById(1)!!
    private suspend fun until(check: suspend () -> Boolean) = withTimeout(5_000) { while (!check()) delay(20) }

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(db.noteDao(), context)
        db.noteDao().insertNote(NoteEntity(id = 1, title = "t", content = doc("old"), serverId = "s", lastSyncedRevision = 1))
        vm = NoteEditViewModel(notes, NotesSyncRepository(db.noteDao(), context, pushScope = scope), scope, context)
        vm.loadNote(1)
        until { vm.state.value.id == 1L }
        // A sync writes the other device's text into the row.
    }

    private suspend fun pullFromWeb() = db.noteDao().updateNote(row().copy(content = doc("web")))

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `leaving without typing changes nothing`() = runBlocking {
        pullFromWeb()
        vm.saveNow()
        until { vm.saveStatus.value is SaveStatus.Saved }
        assertEquals(doc("web"), row().content)
        assertEquals(1, row().dirtyRevision)
    }

    @Test
    fun `typed text and the other device's text are both kept`() = runBlocking {
        pullFromWeb()
        vm.insertTranscribedText("mine")
        until { row().content.contains("mine") }
        val all = db.noteDao().getAllLiveNotesSync()
        assertEquals(2, all.size)
        assertEquals(doc("web"), all.first { it.id != 1L }.content)

        vm.insertTranscribedText("more")
        until { row().content.contains("more") }
        assertEquals("no further copies", 2, db.noteDao().getAllLiveNotesSync().size)
    }

    @Test
    fun `a star keeps the other device's text without a copy`() = runBlocking {
        pullFromWeb()
        vm.toggleFavorite()
        until { row().isFavorite }
        assertEquals(doc("web"), row().content)
        assertEquals(1, db.noteDao().getAllLiveNotesSync().size)
    }

    @Test
    fun `reminder on a note without text is saved`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val fresh = NoteEditViewModel(notes, NotesSyncRepository(db.noteDao(), context, pushScope = scope), scope, context)
        fresh.loadNote(null)
        fresh.setReminder(context, System.currentTimeMillis() + 3_600_000, "NONE", "SOUND")
        until { fresh.state.value.id > 0 }
        assertTrue(db.noteDao().getNoteById(fresh.state.value.id)!!.reminderAt != null)
    }

    @Test
    fun `typing does not bring back a reminder marked done in the notification`() = runBlocking {
        db.noteDao().updateReminder(1, 5_000L, "NONE", "SOUND")
        vm = NoteEditViewModel(notes, NotesSyncRepository(db.noteDao(), ApplicationProvider.getApplicationContext(), pushScope = scope), scope, ApplicationProvider.getApplicationContext())
        vm.loadNote(1)
        until { vm.state.value.reminderAt == 5_000L }
        db.noteDao().updateReminder(1, null, "NONE", "SOUND")
        vm.onTitleChange("new title")
        until { row().title == "new title" }
        assertEquals(null, row().reminderAt)
    }

    @Test
    fun `a note written in a locked folder is locked from the first save`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        notes.createFolder("Sir")
        notes.setFolderLocked("Sir", true)
        val fresh = NoteEditViewModel(notes, NotesSyncRepository(db.noteDao(), context, pushScope = scope), scope, context)
        fresh.loadNote(null)
        fresh.startFolder = "Sir"
        fresh.onTitleChange("maxfiy")
        until { fresh.state.value.id > 0 }
        val saved = db.noteDao().getNoteById(fresh.state.value.id)!!
        assertEquals("Sir" to true, saved.folder to saved.isLocked)
        // Typing on does not take it out of the folder.
        fresh.onTitleChange("maxfiy 2")
        until { db.noteDao().getNoteById(saved.id)!!.title == "maxfiy 2" }
        assertTrue(db.noteDao().getNoteById(saved.id)!!.isLocked)
        fresh.moveToFolder("")
        until { db.noteDao().getNoteById(saved.id)!!.folder.isEmpty() }
    }
}
