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
import com.example.notes.data.local.FolderStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.NoteFolder
import com.example.notes.notification.NoteNotificationHelper
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.FolderLock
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class LockedFolderTest {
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
        FolderStore.clear(context, 0)
        FolderStore.clear(context, 5)
        FolderLock.lock()
        db.close()
    }

    private suspend fun add(title: String, change: NoteEntity.() -> NoteEntity = { this }) =
        notes.insertNote(NoteEntity(title = title, content = "sir").change())

    private suspend fun note(id: Long) = db.noteDao().getNoteById(id)!!

    private suspend fun lockedFolder(vararg ids: Long) {
        notes.createFolder("Shaxsiy")
        notes.setFolderLocked("Shaxsiy", true)
        notes.moveToFolder(ids.toList(), "Shaxsiy")
    }

    @Test
    fun `a locked note is only in its folder`() = runBlocking {
        add("ochiq")
        val id = add("maxfiy") { copy(isFavorite = true, reminderAt = 9_999_999_999_999) }
        lockedFolder(id)
        assertEquals(listOf("ochiq"), notes.allNotes.first().map { it.title })
        assertEquals(listOf("ochiq"), notes.searchNotes("sir").first().map { it.title })
        assertEquals(1, notes.noteCount.first())
        assertEquals(0, notes.favoriteNotes.first().size + notes.favoriteCount.first())
        assertEquals(0, notes.reminderNotes.first().size + notes.reminderCount.first())
        assertEquals(listOf("maxfiy"), notes.folderNotes("Shaxsiy").first().map { it.title })
        assertEquals(1, notes.folderNotes("Shaxsiy", "maxf").first().size)
        assertTrue(notes.isNoteLocked(id) && notes.observeLocked(id).first() && notes.folderLocked("Shaxsiy").first())
    }

    @Test
    fun `a note that another phone put there without the lock is hidden too`() = runBlocking {
        lockedFolder(add("maxfiy"))
        val open = add("yangi") { copy(folder = "Shaxsiy") }
        assertEquals(emptyList<NoteEntity>(), notes.allNotes.first())
        assertTrue(notes.isNoteLocked(open))
        // Another account's folder with the same name has nothing to do with it.
        val other = db.noteDao().insertNote(NoteEntity(serverId = "x", userId = 7, folder = "Shaxsiy"))
        assertFalse(notes.isNoteLocked(other))
    }

    @Test
    fun `the trash does not show the text, and restoring does not lose it`() = runBlocking {
        val id = add("maxfiy")
        lockedFolder(id)
        notes.moveToTrash(note(id))
        val shown = notes.trashedNotes.first().single()
        assertEquals("Qulflangan qayd" to "", shown.title to shown.content)
        assertEquals(0, notes.searchTrashedNotes("maxfiy").first().size)
        notes.restoreFromTrash(shown)
        assertEquals("maxfiy" to "sir", note(id).title to note(id).content)
        assertTrue(note(id).isLocked && !note(id).isTrashed)
    }

    @Test
    fun `widget and reminder do not show the text`() = runBlocking {
        val id = add("maxfiy")
        WidgetNoteStore.set(context, 1, id)
        NoteNotificationHelper.showNoteReminder(context, note(id), locked = false)
        val shade = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(1, shade.activeNotifications.size)
        lockedFolder(id)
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
    fun `folders are made, renamed, unlocked and deleted without losing notes`() = runBlocking {
        assertNull(notes.createFolder("  "))
        assertEquals("Ish", notes.createFolder(" Ish "))
        assertEquals("the same folder", "Ish", notes.createFolder("ish"))
        assertEquals(listOf(NoteFolder("Ish", 0, false)), notes.folders.first())

        val id = add("a")
        lockedFolder(id)
        assertFalse("taken", notes.renameFolder("Shaxsiy", "ISH"))
        assertTrue(notes.renameFolder("Shaxsiy", "Sir"))
        assertEquals(listOf(NoteFolder("Ish", 0, false), NoteFolder("Sir", 1, true)), notes.folders.first())

        // The lock stays when the folder is empty for a while.
        notes.moveToFolder(listOf(id), "")
        assertFalse(note(id).isLocked)
        assertEquals(NoteFolder("Sir", 0, true), notes.folders.first().last())
        notes.moveToFolder(listOf(id), "Sir")
        assertTrue(note(id).isLocked)

        notes.setFolderLocked("Sir", false)
        assertEquals(1, notes.allNotes.first().size)
        notes.deleteFolder("Sir")
        assertEquals("" to "a", note(id).folder to note(id).title)
        assertEquals(listOf("Ish"), notes.folders.first().map { it.name })
    }

    @Test
    fun `a guest's folders go along to the account`() {
        FolderStore.put(context, 0, "Sir", true)
        FolderStore.moveGuestTo(context, 5)
        assertEquals(mapOf("Sir" to true), FolderStore.all(context, 5))
        assertEquals(emptyMap<String, Boolean>(), FolderStore.all(context, 0))
    }

    @Test
    fun `the lock closes after the app was away for a while`() {
        FolderLock.unlock()
        FolderLock.onAppHidden(1_000)
        FolderLock.onAppShown(1_000 + FolderLock.STAYS_OPEN_MS - 1)
        assertTrue(FolderLock.unlocked.value)
        FolderLock.onAppHidden(500_000)
        FolderLock.onAppShown(500_000 + FolderLock.STAYS_OPEN_MS)
        assertFalse(FolderLock.unlocked.value)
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
