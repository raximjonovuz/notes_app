package com.example.notes.data.repository

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.widget.FrameLayout
import android.widget.TextView
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.R
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.notification.NoteNotificationHelper
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.NoteLock
import com.example.notes.widget.NotesWidgetFactory
import com.example.notes.widget.WidgetNoteStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class LockedNoteTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var notes: NoteRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LanguageManager.setLanguage(context, AppLanguage.UZ)
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(db.noteDao(), context)
    }

    @After
    fun tearDown() {
        NoteLock.close()
        db.close()
    }

    private suspend fun add(title: String, change: NoteEntity.() -> NoteEntity = { this }) =
        notes.insertNote(NoteEntity(title = title, content = "sir").change())

    private suspend fun note(id: Long) = db.noteDao().getNoteById(id)!!

    @Test
    fun `a locked note is in the lists with its title and without its text`() = runBlocking {
        add("ochiq")
        val id = add("maxfiy") { copy(imageUris = "https://x/files/a.jpg", isFavorite = true, reminderAt = 9_999_999_999_999) }
        notes.setLocked(listOf(id), true)
        for (list in listOf(notes.allNotes, notes.favoriteNotes, notes.reminderNotes, notes.searchNotes("maxf"))) {
            val shown = list.first().single { it.id == id }
            assertEquals(listOf("maxfiy", "", ""), listOf(shown.title, shown.content, shown.imageUris))
        }
        assertEquals("not found by its text", listOf("ochiq"), notes.searchNotes("sir").first().map { it.title })
        assertEquals(2, notes.noteCount.first())
        assertEquals(1, notes.lockedCount.first())
        assertTrue(notes.isNoteLocked(id) && notes.observeLocked(id).first())
        assertEquals("sir", note(id).content)

        notes.setLocked(listOf(id), false)
        assertEquals("sir", notes.allNotes.first().single { it.id == id }.content)
        assertEquals("" to false, note(id).folder to note(id).isLocked)
    }

    @Test
    fun `changing a locked note from the list does not lose its text`() = runBlocking {
        val id = add("maxfiy")
        notes.setLocked(listOf(id), true)
        notes.toggleFavorite(notes.allNotes.first().single())
        notes.togglePin(notes.allNotes.first().single())
        notes.moveToTrash(notes.allNotes.first().single())
        assertEquals("", notes.trashedNotes.first().single().content)
        assertEquals(0, notes.searchTrashedNotes("sir").first().size)
        notes.restoreFromTrash(notes.trashedNotes.first().single())
        val row = note(id)
        assertEquals("maxfiy" to "sir", row.title to row.content)
        assertTrue(row.isLocked && row.isFavorite && row.isPinned && !row.isTrashed)
    }

    @Test
    fun `widget and reminder do not show the text`() = runBlocking {
        val id = add("maxfiy")
        WidgetNoteStore.set(context, 1, id)
        NoteNotificationHelper.showNoteReminder(context, note(id), locked = false)
        val shade = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(1, shade.activeNotifications.size)
        notes.setLocked(listOf(id), true)
        assertEquals("the one shown before the lock goes away", 0, shade.activeNotifications.size)

        NoteNotificationHelper.showNoteReminder(context, note(id), locked = true)
        val extras = shade.activeNotifications.single().notification.extras
        assertEquals("Qulflangan qayd", extras.getString(Notification.EXTRA_TITLE))
        assertFalse(extras.keySet().any { "$it ${extras.get(it)}".contains("sir") })

        val widget = NotesWidgetFactory(context, notes, 1).apply { onDataSetChanged() }
        val text = (0 until widget.count).joinToString {
            val row = widget.getViewAt(it).apply(context, FrameLayout(context))
            "${row.findViewById<TextView>(R.id.row_title).text}${row.findViewById<TextView>(R.id.row_text).text}"
        }
        assertTrue(text, text.contains("Qulflangan qayd") && !text.contains("sir") && !text.contains("maxfiy"))
    }

    @Test
    fun `an open note closes when it or the app is left`() {
        NoteLock.open(5)
        NoteLock.close(4)
        assertEquals("another note's screen went away", 5L, NoteLock.openNote.value)
        NoteLock.close(5)
        assertEquals(0L, NoteLock.openNote.value)

        NoteLock.open(5)
        NoteLock.onAppHidden(1_000)
        assertEquals("at once", 0L, NoteLock.openNote.value)
    }

    @Test
    fun `choosing a picture leaves the note open for a minute`() {
        NoteLock.open(5)
        NoteLock.pickerOpened()
        NoteLock.onAppHidden(1_000)
        NoteLock.onAppShown(1_000 + NoteLock.PICKER_MS - 1)
        assertEquals(5L, NoteLock.openNote.value)
        NoteLock.onAppHidden(100_000)
        assertEquals("only for the picker", 0L, NoteLock.openNote.value)

        NoteLock.open(5)
        NoteLock.pickerOpened()
        NoteLock.onAppHidden(200_000)
        NoteLock.onAppShown(200_000 + NoteLock.PICKER_MS)
        assertEquals(0L, NoteLock.openNote.value)
    }

    @Test
    fun `notes of the previous version survive the update`() {
        val file = context.getDatabasePath("old.db").apply { parentFile!!.mkdirs(); delete() }
        val schema = Json.parseToJsonElement(File("schemas/com.example.notes.data.local.NoteDatabase/14.json").readText())
            .jsonObject.getValue("database").jsonObject
        val table = schema.getValue("entities").jsonArray.single().jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            fun run(sql: String) = old.execSQL(sql.replace("\${TABLE_NAME}", "notes"))
            run(table.getValue("createSql").jsonPrimitive.content)
            table.getValue("indices").jsonArray.forEach { run(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
            val columns = table.getValue("fields").jsonArray.map { it.jsonObject }
                .filter { it["notNull"]?.jsonPrimitive?.content == "true" }
            val names = columns.map { it.getValue("columnName").jsonPrimitive.content }
            val values = names.map { if (it == "id") "4" else if (it == "title") "'eski'" else "'0'" }
            run("INSERT INTO notes (${names.joinToString()}) VALUES (${values.joinToString()})")
            old.version = 14
        }
        val updated = Room.databaseBuilder(context, NoteDatabase::class.java, "old.db")
            .addMigrations(NoteDatabase.MIGRATION_14_15).allowMainThreadQueries().build()
        val note = runBlocking { updated.noteDao().getNoteById(4)!! }
        updated.close()
        assertEquals(listOf("eski", "", false, false), listOf(note.title, note.folder, note.isLocked, note.folderTouched))
    }
}
