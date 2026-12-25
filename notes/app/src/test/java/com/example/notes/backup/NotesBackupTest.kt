package com.example.notes.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.alarm.ReminderLog
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NoteDatabase
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.mediaUri
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.serializeBlocksToContent
import com.example.notes.util.ImageRetryStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class NotesBackupTest {
    private lateinit var context: Context
    private lateinit var db: NoteDatabase
    private lateinit var repository: NoteRepository
    private val dao get() = db.noteDao()

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(100) { it.toByte() }
    private val voice = ByteArray(300) { (it * 7).toByte() }
    private val now = System.currentTimeMillis()
    private val hour = 3_600_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        openPhone()
    }

    @After
    fun tearDown() {
        AuthStore.clearAll(context)
        db.close()
        wipeFiles()
    }

    private fun openPhone() {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).allowMainThreadQueries().build()
        repository = NoteRepository(dao, context)
    }

    private fun wipeFiles() = listOf("images", "audios").forEach { File(context.filesDir, it).deleteRecursively() }

    private fun newPhone() {
        db.close()
        wipeFiles()
        openPhone()
    }

    private fun mediaFile(dir: String, name: String, bytes: ByteArray): String {
        val file = File(File(context.filesDir, dir).apply { mkdirs() }, name)
        file.writeBytes(bytes)
        return Uri.fromFile(file).toString()
    }

    private fun insert(note: NoteEntity, userId: Int = 0) = runBlocking {
        dao.getNoteById(repository.insertNote(note, userId))!!
    }

    private fun save(userId: Int = 0): ByteArray = saveWithResult(userId).first

    private fun saveWithResult(userId: Int = 0): Pair<ByteArray, NotesBackup.Written> = runBlocking {
        val out = ByteArrayOutputStream()
        val result = NotesBackup.write(context, dao.getAllNotesSnapshot(userId), userId, out)
        out.toByteArray() to result
    }

    private fun restore(file: ByteArray, userId: Int = 0) = runBlocking {
        NotesBackup.restore(context, dao, repository, userId, file.inputStream(), now)
    }

    private fun all(userId: Int = 0) = runBlocking { dao.getAllNotesSnapshot(userId) }

    private fun uris(note: NoteEntity) = parseBlocksFromContent(note.content).mapNotNull { it.mediaUri() }
    private fun fileOf(uri: String) = File(Uri.decode(uri.removePrefix("file://")))
    private fun leftFiles() = listOf("images", "audios").sumOf { File(context.filesDir, it).list()?.size ?: 0 }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun json(notes: String, version: Int = 1, account: Int = 0) =
        """{"format":"smartnotes-backup","version":$version,"account":$account,"notes":[$notes]}""".toByteArray()

    @Test
    fun `everything about a note comes back on a new phone`() {
        val note = insert(
            NoteEntity(
                title = "Ro'yxat 😀", content = "Привет \"qo'shtirnoq\"\nikkinchi qator",
                createdAt = now - 9 * hour, updatedAt = now - 5 * hour,
                isFavorite = true, isPinned = true, backgroundColor = 3, backgroundColorKey = "mint",
                fontWeight = 1, textSize = 2,
                reminderAt = now + 5 * hour, reminderRepeat = "WEEKLY", reminderAlertMode = "ALARM"
            )
        )
        val trashed = insert(NoteEntity(title = "savatda", isTrashed = true))
        val file = save()
        newPhone()

        assertEquals(NotesBackup.Restored(2, 0, 0), restore(file))
        val back = all().single { it.title == note.title }
        fun plain(n: NoteEntity) = n.copy(id = 0, serverId = null)
        assertEquals(plain(note), plain(back))
        assertTrue(all().single { it.title == trashed.title }.isTrashed)
    }

    @Test
    fun `pictures and recordings are inside the file`() {
        val picture = mediaFile("images", "img_a.jpg", jpeg)
        val sound = mediaFile("audios", "voice_a.m4a", voice)
        val content = serializeBlocksToContent(
            listOf(
                ContentBlock.ImageBlock(uri = picture), ContentBlock.TextBlock(text = "orada"),
                ContentBlock.AudioBlock(uri = sound, durationMs = 4200)
            )
        )
        insert(NoteEntity(title = "a", content = content))
        insert(NoteEntity(title = "b", content = serializeBlocksToContent(listOf(ContentBlock.ImageBlock(uri = picture)))))
        val (file, written) = saveWithResult()
        assertEquals(NotesBackup.Written(2, 0), written)
        newPhone()

        assertEquals(NotesBackup.Restored(2, 0, 0), restore(file))
        val a = all().single { it.title == "a" }
        val (img, snd) = uris(a)
        assertArrayEquals(jpeg, fileOf(img).readBytes())
        assertArrayEquals(voice, fileOf(snd).readBytes())
        assertTrue(img.startsWith("file://") && snd.startsWith("file://"))
        // Through File: on Windows the separators in the address are encoded.
        assertTrue(fileOf(img).let { it.parentFile!!.name == "images" && it.name.startsWith("img_") && it.extension == "jpg" })
        assertTrue(fileOf(snd).let { it.parentFile!!.name == "audios" && it.name.startsWith("voice_") })
        val blocks = parseBlocksFromContent(a.content)
        assertEquals(4200L, blocks.filterIsInstance<ContentBlock.AudioBlock>().single().durationMs)
        assertTrue(blocks.filterIsInstance<ContentBlock.TextBlock>().any { it.text == "orada" })
        // One picture used in two notes is one file.
        assertEquals(2, leftFiles())
        // Nothing but the sync will upload it.
        assertTrue(ImageRetryStore.noteGaveUpImage(context, a.id))
    }

    @Test
    fun `restoring again adds nothing and keeps newer text`() {
        val note = insert(NoteEntity(title = "bir", content = "eski"))
        insert(NoteEntity(title = "rasm", content = serializeBlocksToContent(
            listOf(ContentBlock.ImageBlock(uri = mediaFile("images", "img_a.jpg", jpeg))))))
        val file = save()
        runBlocking { repository.updateNote(note.copy(content = "yangi")) }
        assertEquals(NotesBackup.Restored(0, 2, 0), restore(file))
        assertEquals("yangi", all().single { it.title == "bir" }.content)
        assertEquals(1, leftFiles())

        newPhone()
        assertEquals(2, restore(file).added)
        assertEquals(NotesBackup.Restored(0, 2, 0), restore(file))
        assertEquals(2, all().size)
        assertEquals(1, leftFiles())
    }

    @Test
    fun `deleted and trashed notes come back`() {
        val deleted = insert(NoteEntity(title = "o'chirilgan"))
        val trashed = insert(NoteEntity(title = "savat"))
        val file = save()
        runBlocking {
            repository.deleteNote(deleted)
            repository.moveToTrash(trashed)
        }
        assertEquals(NotesBackup.Restored(2, 0, 0), restore(file))
        assertEquals(setOf("o'chirilgan", "savat"), all().filter { !it.isTrashed }.map { it.title }.toSet())
        // The server still has to hear about the deletion.
        assertTrue(runBlocking { dao.getNoteById(deleted.id) }!!.deletedAt != null)
        // Deleted a second time, restored a second time.
        runBlocking { repository.deleteNote(all().single { it.title == "o'chirilgan" }) }
        assertEquals(1, restore(file).added)
    }

    @Test
    fun `the id is kept only for the same account`() {
        val note = insert(NoteEntity(title = "a"), userId = 7)
        val file = save(7)
        newPhone()
        restore(file, 7)
        assertEquals(note.serverId, all(7).single().serverId)

        newPhone()
        restore(file, 8)
        assertNotEquals(note.serverId, all(8).single().serverId)
        assertEquals(0, all(8).single().lastSyncedRevision)

        newPhone()
        restore(file, 0)
        assertNotEquals(note.serverId, all(0).single().serverId)
    }

    @Test
    fun `notes of another account on the phone are not touched`() {
        val other = insert(NoteEntity(title = "a"), userId = 7)
        val file = save(7)
        assertEquals(1, restore(file, 0).added)
        assertEquals(other, all(7).single())
        assertEquals("a", all(0).single().title)
    }

    @Test
    fun `a passed reminder does not ring, a repeating one moves on`() {
        insert(NoteEntity(title = "o'tgan", reminderAt = now - hour))
        insert(NoteEntity(title = "har kuni", reminderAt = now - hour, reminderRepeat = "DAILY"))
        val file = save()
        newPhone()
        restore(file)
        val passed = all().single { it.title == "o'tgan" }
        assertEquals(now - hour, passed.reminderAt)
        assertTrue(ReminderLog.wasShown(context, passed.id, now - hour))
        val daily = all().single { it.title == "har kuni" }
        assertTrue(daily.reminderAt!! > now && daily.reminderAt!! <= now + 25 * hour)
        assertTrue(daily.reminderTouched)
    }

    @Test
    fun `a missing picture is reported and does not stop the backup`() {
        val gone = Uri.fromFile(File(File(context.filesDir, "images"), "img_gone.jpg")).toString()
        insert(NoteEntity(title = "a", content = serializeBlocksToContent(
            listOf(ContentBlock.ImageBlock(uri = gone), ContentBlock.TextBlock(text = "matn")))))
        val (file, written) = saveWithResult()
        assertEquals(NotesBackup.Written(1, 1), written)
        newPhone()
        assertEquals(NotesBackup.Restored(1, 0, 1), restore(file))
        assertTrue(uris(all().single()).single().startsWith("pending-image:"))
        assertTrue("matn" in all().single().content)
    }

    @Test
    fun `a forged file cannot reach the private files of the app`() {
        val secret = File(context.filesDir, "secret.txt").apply { writeText("token") }
        val content = serializeBlocksToContent(
            listOf(
                ContentBlock.ImageBlock(uri = Uri.fromFile(secret).toString()),
                ContentBlock.AudioBlock(uri = "content://com.raximjonov.smartnotes/x"),
                ContentBlock.ImageBlock(uri = "media/../../evil.jpg")
            )
        )
        val quoted = kotlinx.serialization.json.JsonPrimitive(content).toString()
        val file = zip(
            "notes.json" to json("""{"id":"x","content":$quoted,"createdAt":-5,"reminderAt":-9999999999999999,"reminderRepeat":"DAILY"}"""),
            "media/../../evil.jpg" to jpeg
        )
        restore(file)
        val note = all().single()
        val (a, b, c) = uris(note)
        assertTrue(a.startsWith("pending-image:"))
        assertTrue(b.startsWith("pending-audio:"))
        assertEquals(File(context.filesDir, "images").canonicalFile, fileOf(c).canonicalFile.parentFile)
        assertFalse(File(context.filesDir.parentFile, "evil.jpg").exists())
        assertNull(note.reminderAt)
        assertEquals(now, note.createdAt)
        assertEquals("token", secret.readText())
        secret.delete()
    }

    @Test
    fun `other files are refused`() {
        for (bytes in listOf(
            ByteArray(0), jpeg, "salom".toByteArray(),
            zip("word/document.xml" to jpeg), zip("notes.json" to jpeg),
            zip("notes.json" to "{}".toByteArray())
        )) {
            assertThrows(NotesBackup.NotABackupException::class.java) { restore(bytes) }
        }
        assertThrows(NotesBackup.NewerBackupException::class.java) { restore(zip("notes.json" to json("", version = 2))) }
        assertEquals(0, all().size)
    }

    @Test
    fun `a file cut short leaves no half-restored notes or stray files`() {
        insert(NoteEntity(title = "a", content = serializeBlocksToContent(
            listOf(ContentBlock.ImageBlock(uri = mediaFile("images", "img_a.jpg", ByteArray(50_000) { (it * it).toByte() }))))))
        val file = save()
        newPhone()
        assertThrows(IOException::class.java) { restore(file.copyOf(file.size / 2)) }
        assertEquals(0, all().size)
        assertEquals(0, leftFiles())
        // The same good file still works afterwards.
        assertEquals(1, restore(file).added)
    }

    @Test
    fun `the file holds no sync data`() {
        insert(NoteEntity(title = "a"), userId = 7)
        ZipInputStream(save(7).inputStream()).use {
            it.nextEntry
            val text = it.readBytes().decodeToString()
            assertFalse("serverChangeId" in text || "baseContent" in text)
        }
    }
}
