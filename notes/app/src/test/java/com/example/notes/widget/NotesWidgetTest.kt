package com.example.notes.widget

import android.content.Context
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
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
import com.example.notes.ui.edit.StyleRange
import com.example.notes.ui.edit.serializeBlocksToContent
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.NotePreview
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun insert(note: NoteEntity): Long = runBlocking { db.noteDao().insertNote(note) }

    private fun factory(widgetId: Int) =
        NotesWidgetFactory(context, NoteRepository(db.noteDao(), context), widgetId).apply { onDataSetChanged() }

    private fun NotesWidgetFactory.shown(): List<String> = (0 until count).map { position ->
        val row = getViewAt(position).apply(context, FrameLayout(context))
        listOf(R.id.row_title, R.id.row_text).map { row.findViewById<TextView>(it) }
            .single { it.visibility == View.VISIBLE }.text.toString()
    }

    @Test
    fun `each widget shows only its own note, whole`() {
        val lines = (1..40).map { "qator $it" }.toTypedArray()
        val first = insert(NoteEntity(serverId = "a", title = "Birinchi", content = text(*lines)))
        val second = insert(NoteEntity(serverId = "b", title = "Ikkinchi", content = text("- [ ] non", "- [x] sut")))
        WidgetNoteStore.set(context, 1, first)
        WidgetNoteStore.set(context, 2, second)
        assertEquals(listOf("Birinchi", lines.joinToString("\n")), factory(1).shown())
        assertEquals(listOf("Ikkinchi", "☐ non\n☑ sut"), factory(2).shown())
        assertEquals(0, factory(3).count)
        // The list may ask for a row that is gone.
        factory(1).getViewAt(9).apply(context, FrameLayout(context))
    }

    @Test
    fun `a deleted note or one of another account is not shown`() {
        WidgetNoteStore.set(context, 1, insert(NoteEntity(serverId = "a", title = "Savatda", isTrashed = true)))
        WidgetNoteStore.set(context, 2, insert(NoteEntity(serverId = "b", title = "Birovniki", userId = 7)))
        WidgetNoteStore.set(context, 3, insert(NoteEntity(serverId = "c", title = "O'chgan", deletedAt = 5)))
        assertEquals(listOf(0, 0, 0), listOf(1, 2, 3).map { factory(it).count })
    }

    @Test
    fun `notes without text are still named`() {
        val picture = serializeBlocksToContent(listOf(ContentBlock.ImageBlock(uri = "https://x/y.jpg")))
        WidgetNoteStore.set(context, 1, insert(NoteEntity(serverId = "a", content = picture)))
        WidgetNoteStore.set(context, 2, insert(NoteEntity(serverId = "b")))
        assertEquals(listOf("🖼 Rasm"), factory(1).shown())
        assertEquals(listOf("Sarlavhasiz"), factory(2).shown())
    }

    @Test
    fun `bold stays on its word after the checklist mark is replaced`() {
        val source = "bir\n- [ ] ikki uch"
        val from = source.indexOf("uch")
        val block = ContentBlock.TextBlock(text = source, styleRanges = listOf(StyleRange(from, from + 3, bold = true)))
        val row = WidgetNoteContent.rows(serializeBlocksToContent(listOf(block))).single() as WidgetRow.Text
        assertEquals("bir\n☐ ikki uch", row.text.toString())
        val spanned = row.text as Spanned
        val bold = spanned.getSpans(0, spanned.length, StyleSpan::class.java).single { it.style == Typeface.BOLD }
        assertEquals("uch", spanned.substring(spanned.getSpanStart(bold), spanned.getSpanEnd(bold)))
    }

    @Test
    fun `a very long note is cut before it is too big for the home screen`() {
        val rows = WidgetNoteContent.rows(text(*Array(5_000) { "uzun qator $it" }))
        val length = rows.sumOf { (it as WidgetRow.Text).text.length }
        assertTrue("$length", length in 15_000..WidgetNoteContent.MAX_CHARS)
        val oneLine = WidgetNoteContent.rows(text("a".repeat(100_000))).single() as WidgetRow.Text
        assertEquals(WidgetNoteContent.MAX_CHARS, oneLine.text.length)
    }

    @Test
    fun `a new phone keeps the choice under the new number`() {
        WidgetNoteStore.set(context, 1, 10)
        WidgetNoteStore.set(context, 2, 20)
        WidgetNoteStore.renumber(context, intArrayOf(1, 2), intArrayOf(2, 3))
        assertEquals(listOf(null, 10L, 20L), listOf(1, 2, 3).map { WidgetNoteStore.noteId(context, it) })
        WidgetNoteStore.remove(context, intArrayOf(2))
        assertNull(WidgetNoteStore.noteId(context, 2))
    }

    @Test
    fun `preview has no checklist marks and no empty lines`() {
        assertEquals("Bozor\n☐ non\n☑ sut", NotePreview.text(text("Bozor", "", "- [ ] non", "- [x] sut", "- [ ] ")))
        assertEquals("", NotePreview.text(""))
    }
}
