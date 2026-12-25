package com.example.notes.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.util.LocalImageCleanup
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class SharedNoteImporterTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var repository: NoteRepository

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(100)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        repository = NoteRepository(db.noteDao(), context)
    }

    @After
    fun tearDown() {
        AuthStore.clearAll(context)
        File(context.filesDir, "images").deleteRecursively()
        db.close()
    }

    private fun provide(name: String, bytes: ByteArray): Uri = Uri.parse("content://other.app/$name").also {
        shadowOf(context.contentResolver).registerInputStream(it, ByteArrayInputStream(bytes))
    }

    private fun share(type: String, text: String? = null, subject: String? = null, vararg streams: Uri) =
        if (streams.size > 1) {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(streams.toList()))
        } else {
            Intent(Intent.ACTION_SEND).apply { streams.firstOrNull()?.let { putExtra(Intent.EXTRA_STREAM, it) } }
        }.apply {
            this.type = type
            text?.let { putExtra(Intent.EXTRA_TEXT, it) }
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }

    private fun import(intent: Intent) = runBlocking {
        SharedNoteImporter.save(context, repository, SharedNoteImporter.read(intent)!!)
    }

    private fun note(result: SharedNoteImporter.Result): NoteEntity =
        runBlocking { db.noteDao().getNoteById(result.noteId!!)!! }

    private fun textOf(note: NoteEntity) =
        parseBlocksFromContent(note.content).filterIsInstance<ContentBlock.TextBlock>().single().text

    private fun imagesOf(note: NoteEntity) =
        parseBlocksFromContent(note.content).filterIsInstance<ContentBlock.ImageBlock>()
            // Not Uri.path: on Windows the drive letter would be taken for a host.
            .map { File(Uri.decode(it.uri.removePrefix("file://"))) }

    @Test
    fun `text arrives unchanged`() {
        val text = "Salom + 100% \"qo'shtirnoq\"\nПривет 😀 https://t.me/a?b=c&d=%20"
        val result = import(share("text/plain", text))
        assertEquals(text, textOf(note(result)))
        assertEquals("", note(result).title)
        assertFalse(result.incomplete)
    }

    @Test
    fun `page name becomes the title unless the text already starts with it`() {
        assertEquals("Sahifa", note(import(share("text/plain", "https://a.uz", "Sahifa"))).title)
        assertEquals("", note(import(share("text/plain", "Sahifa https://a.uz", "Sahifa"))).title)
    }

    @Test
    fun `nothing useful saves nothing`() {
        assertNull(import(share("text/plain", "  \n")).noteId)
        assertNull(SharedNoteImporter.read(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun `too long text is cut and reported, without half an emoji`() {
        val result = import(share("text/plain", "a".repeat(SharedNoteImporter.MAX_TEXT_LENGTH - 1) + "😀😀"))
        assertTrue(result.incomplete)
        assertEquals("a".repeat(SharedNoteImporter.MAX_TEXT_LENGTH - 1), textOf(note(result)))
    }

    @Test
    fun `text file is read`() {
        val result = import(share("text/plain", null, null, provide("a.txt", "Fayl matni".toByteArray())))
        assertEquals("Fayl matni", textOf(note(result)))
    }

    @Test
    fun `picture is copied with its caption`() {
        val saved = note(import(share("image/*", "Izoh", null, provide("1", jpeg))))
        val file = imagesOf(saved).single()
        assertEquals("jpg", file.extension)
        assertTrue(jpeg.contentEquals(file.readBytes()))
        assertEquals("Izoh", textOf(saved))
    }

    @Test
    fun `several pictures keep their order and a broken one does not stop the rest`() {
        val second = jpeg + 7
        val result = import(share("image/jpeg", null, null, provide("1", jpeg), provide("empty", ByteArray(0)), provide("2", second)))
        assertTrue(result.incomplete)
        assertEquals(listOf(jpeg.size, second.size), imagesOf(note(result)).map { it.length().toInt() })
        assertEquals(2, File(context.filesDir, "images").listFiles()!!.size)
    }

    @Test
    fun `this app's private files cannot be pulled in`() {
        val secret = File(context.filesDir, "secret").apply { writeText("secret") }
        assertNull(import(share("image/*", null, null, Uri.fromFile(secret))).noteId)
        assertNull(import(share("text/plain", null, null, Uri.fromFile(secret))).noteId)
        val own = Uri.parse("content://${context.packageName}.files/x")
        shadowOf(context.contentResolver).registerInputStream(own, ByteArrayInputStream(jpeg))
        assertNull(import(share("image/*", null, null, own)).noteId)
    }

    @Test
    fun `note goes to the signed-in account`() {
        AuthStore.saveOrUpdate(context, AuthStore.Session("a@example.com", 7, "token"))
        repository.refreshActiveUser()
        assertEquals(7, note(import(share("text/plain", "x"))).userId)
    }

    @Test
    fun `daily cleanup leaves a picture whose note is not saved yet`() = runBlocking {
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val fresh = File(dir, "img_fresh.jpg").apply { writeBytes(jpeg) }
        val old = File(dir, "img_old.jpg").apply {
            writeBytes(jpeg)
            setLastModified(System.currentTimeMillis() - 2 * 3_600_000)
        }
        LocalImageCleanup.runNow(context, db.noteDao(), minAgeMs = 3_600_000)
        assertTrue(fresh.exists())
        assertFalse(old.exists())
    }
}
