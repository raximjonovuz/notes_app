package com.example.notes.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.R
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.serializeBlocksToContent
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.NotePreview
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class NotesWidgetTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private val hour = 3_600_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LanguageManager.setLanguage(context, AppLanguage.UZ)
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        AuthStore.clearAll(context)
        db.close()
    }

    private fun text(vararg lines: String) =
        serializeBlocksToContent(listOf(ContentBlock.TextBlock(text = lines.joinToString("\n"))))

    @Test
    fun `near reminders come first, then pinned, then the latest`() {
        val now = 1_000 * hour
        val notes = listOf(
            NoteEntity(id = 1, updatedAt = 50),
            NoteEntity(id = 2, updatedAt = 10, isPinned = true),
            NoteEntity(id = 3, updatedAt = 1, reminderAt = now + 5 * hour),
            NoteEntity(id = 4, updatedAt = 1, reminderAt = now - 2 * hour),
            NoteEntity(id = 5, updatedAt = 60, reminderAt = now + 100 * hour)
        )
        assertEquals(listOf(4L, 3L, 2L, 5L, 1L), WidgetNotes.pick(notes, now).map { it.id })
        assertEquals(WidgetNotes.LIMIT, WidgetNotes.pick(List(100) { NoteEntity(id = it.toLong()) }, now).size)
    }

    @Test
    fun `preview has no checklist marks and no empty lines`() {
        assertEquals("Bozor\n☐ non\n☑ sut", NotePreview.text(text("Bozor", "", "- [ ] non", "- [x] sut", "- [ ] ")))
        assertEquals("", NotePreview.text(""))
    }

    @Test
    fun `rows show only the active account's live notes`() {
        runBlocking {
            val dao = db.noteDao()
            dao.insertNote(NoteEntity(serverId = "a", title = "Meniki", content = text("- [ ] non"), isPinned = true))
            dao.insertNote(NoteEntity(serverId = "b", title = "Birovniki", userId = 7))
            dao.insertNote(NoteEntity(serverId = "c", title = "Savatda", isTrashed = true))
        }
        val factory = NotesWidgetFactory(context, NoteRepository(db.noteDao(), context))
        factory.onDataSetChanged()
        assertEquals(1, factory.count)
        val row = factory.getViewAt(0).apply(context, FrameLayout(context))
        fun shown(id: Int) = row.findViewById<TextView>(id).takeIf { it.visibility == View.VISIBLE }?.text?.toString()
        assertEquals("Meniki", shown(R.id.row_title))
        assertEquals("☐ non", shown(R.id.row_text))
        assertEquals(null, shown(R.id.row_reminder))
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.row_pin).visibility)
        // The list may ask for a row that has just been deleted.
        factory.getViewAt(5).apply(context, FrameLayout(context))
    }

    @Test
    fun `a note with only a picture is still named`() {
        runBlocking {
            db.noteDao().insertNote(
                NoteEntity(serverId = "a", content = serializeBlocksToContent(listOf(ContentBlock.ImageBlock(uri = "https://x/y.jpg"))))
            )
        }
        val factory = NotesWidgetFactory(context, NoteRepository(db.noteDao(), context)).apply { onDataSetChanged() }
        val row = factory.getViewAt(0).apply(context, FrameLayout(context))
        assertEquals("Rasm", row.findViewById<TextView>(R.id.row_text).text.toString())
        assertTrue(row.findViewById<View>(R.id.row_title).visibility == View.GONE)
    }
}
