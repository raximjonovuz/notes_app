package com.example.notes.backup

import android.content.Context
import android.net.Uri
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.alarm.ReminderLog
import com.example.notes.data.local.NoteDao
import com.example.notes.util.NoteLock
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.local.mediaUri
import com.example.notes.data.local.withMediaUris
import com.example.notes.data.remote.ApiClient
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.serializeBlocksToContent
import com.example.notes.ui.util.ImageDiskCache
import com.example.notes.util.ImageRetryStore
import com.example.notes.util.ImageSniffer
import com.example.notes.util.LocalAudioUri
import com.example.notes.util.LocalImageUri
import com.example.notes.util.Logger
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * All notes of one user in a single zip: `notes.json` first, then the pictures
 * and recordings under `media/`. The server gives media only to its owner, so
 * the file holds the media itself and not links to it.
 */
@OptIn(ExperimentalSerializationApi::class)
object NotesBackup {

    const val VERSION = 1
    private const val FORMAT = "smartnotes-backup"
    private const val NOTES_ENTRY = "notes.json"
    private const val MEDIA_DIR = "media/"

    // The file may come from anyone, so nothing in it may fill the memory or the disk.
    private const val MAX_NOTES_BYTES = 64L * 1024 * 1024
    private const val MAX_MEDIA_BYTES = 100L * 1024 * 1024
    private const val MAX_FAILED_DOWNLOADS = 3

    @Serializable
    internal data class Document(
        val format: String = "",
        val version: Int = 0,
        val exportedAt: Long = 0,
        /** Whose notes these are, 0 for a guest. */
        val account: Int = 0,
        val notes: List<Note> = emptyList()
    )

    @Serializable
    internal data class Note(
        val id: String? = null,
        val title: String = "",
        val content: String = "",
        val createdAt: Long = 0,
        val updatedAt: Long = 0,
        val isFavorite: Boolean = false,
        val isPinned: Boolean = false,
        val isTrashed: Boolean = false,
        val backgroundColor: Int = 0,
        val backgroundColorKey: String = "default",
        val fontWeight: Int = 0,
        val textSize: Int = 0,
        val reminderAt: Long? = null,
        val reminderRepeat: String = NoteAlarmScheduler.REPEAT_NONE,
        val reminderAlertMode: String = NoteAlarmScheduler.ALERT_SOUND,
        val folder: String = "",
        val isLocked: Boolean = false
    )

    data class Written(val notes: Int, val missingMedia: Int)
    data class Restored(val added: Int, val alreadyHere: Int, val missingMedia: Int)

    class NotABackupException : IOException("not a Smart Notes backup")
    class NewerBackupException : IOException("backup made by a newer version of the app")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /* ---------------------------- Saving ---------------------------- */

    suspend fun write(context: Context, notes: List<NoteEntity>, account: Int, out: OutputStream): Written {
        // Address in the note -> name in the zip. A picture used twice is stored once.
        val entries = LinkedHashMap<String, String>()
        val exported = notes.map { note ->
            val blocks = parseBlocksFromContent(note.content)
            val uris = blocks.mapNotNull { it.mediaUri() }.filter(::isReadable)
            for (uri in uris) {
                entries.getOrPut(uri) { "$MEDIA_DIR${entries.size + 1}.${extensionOf(uri)}" }
            }
            Note(
                id = note.serverId,
                title = note.title,
                content = if (uris.isEmpty()) note.content else serializeBlocksToContent(blocks.withMediaUris(entries)),
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
                isFavorite = note.isFavorite,
                isPinned = note.isPinned,
                isTrashed = note.isTrashed,
                backgroundColor = note.backgroundColor,
                backgroundColorKey = note.backgroundColorKey,
                fontWeight = note.fontWeight,
                textSize = note.textSize,
                reminderAt = note.reminderAt,
                reminderRepeat = note.reminderRepeat,
                reminderAlertMode = note.reminderAlertMode,
                folder = note.folder,
                isLocked = note.isLocked
            )
        }

        var missing = 0
        val zip = ZipOutputStream(out.buffered())
        zip.putNextEntry(ZipEntry(NOTES_ENTRY))
        val document = Document(FORMAT, VERSION, System.currentTimeMillis(), account, exported)
        json.encodeToStream(document, KeepOpen(zip))
        zip.closeEntry()

        val source = MediaSource(context)
        for ((uri, name) in entries) {
            val input = source.open(uri)
            if (input == null) {
                missing++
                continue
            }
            input.use {
                zip.putNextEntry(ZipEntry(name))
                it.copyTo(zip)
                zip.closeEntry()
            }
        }
        zip.finish()
        zip.flush()
        return Written(exported.size, missing)
    }

    private fun isReadable(uri: String) =
        uri.startsWith("file://") || uri.startsWith("https://") || uri.startsWith("content://")

    private fun extensionOf(uri: String): String =
        uri.substringAfterLast('/').substringAfterLast('.', "")
            .takeIf { ext -> ext.length in 1..4 && ext.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' } }
            ?: "bin"

    private class MediaSource(private val context: Context) {
        private var failedDownloads = 0

        /** Opens before anything is written, so a missing file leaves no empty entry. */
        suspend fun open(uri: String): InputStream? = try {
            when {
                uri.startsWith("file://") -> {
                    // Not Uri.path: a path without a third slash would lose its first part.
                    val file = File(Uri.decode(uri.removePrefix("file://"))).canonicalFile
                    val own = file.path.startsWith(context.filesDir.canonicalPath + File.separator)
                    if (own && file.length() > 0) file.inputStream() else null
                }
                uri.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(uri))
                ImageDiskCache.isCached(context, uri) -> ImageDiskCache.getCacheFile(context, uri).inputStream()
                // Without a connection every download would wait for its own timeout.
                failedDownloads >= MAX_FAILED_DOWNLOADS -> null
                else -> {
                    val bytes = ApiClient.downloadProtectedMedia(uri).getOrNull()?.takeIf { it.isNotEmpty() }
                    if (bytes == null) failedDownloads++ else failedDownloads = 0
                    bytes?.let(::ByteArrayInputStream)
                }
            }
        } catch (e: Exception) {
            Logger.w("NotesBackup", "media could not be read", e)
            null
        }
    }

    /* --------------------------- Restoring --------------------------- */

    private class Planned(val note: Note, val serverId: String, val blocks: List<ContentBlock>)

    /** Adds the notes that are not on the phone. Never changes or removes a note that is. */
    suspend fun restore(
        context: Context,
        dao: NoteDao,
        repository: NoteRepository,
        userId: Int,
        input: InputStream,
        now: Long = System.currentTimeMillis()
    ): Restored {
        val zip = ZipInputStream(input.buffered())
        val document = readDocument(zip)

        val planned = ArrayList<Planned>()
        val takenFromTrash = ArrayList<NoteEntity>()
        val seen = HashSet<String>()
        var alreadyHere = 0
        for (note in document.notes) {
            val original = note.id?.takeIf { it.isNotBlank() }
            if (original != null && !seen.add(original)) continue
            // The same file restored twice gives the same id, so nothing doubles.
            val derived = original?.let { UUID.nameUUIDFromBytes("$userId:$it".toByteArray()).toString() }
            val existing = listOfNotNull(original, derived).firstNotNullOfOrNull { id ->
                dao.getNoteByServerId(id)?.takeIf { it.isLive && (it.userId == userId || it.userId == 0) }
            }
            if (existing != null) {
                if (existing.isTrashed && !note.isTrashed) takenFromTrash += existing else alreadyHere++
                continue
            }
            // On the server an id belongs to one account for good; under
            // another account that id would never be accepted.
            val sameAccount = userId != 0 && document.account == userId
            val serverId = listOfNotNull(original.takeIf { sameAccount }, derived)
                .firstOrNull { dao.getNoteByServerId(it) == null }
                ?: UUID.randomUUID().toString()
            planned += Planned(note, serverId, parseBlocksFromContent(note.content))
        }

        val images = HashSet<String>()
        val wanted = HashSet<String>()
        for (block in planned.flatMap { it.blocks }) {
            val uri = block.mediaUri()?.takeIf { it.startsWith(MEDIA_DIR) } ?: continue
            wanted += uri
            if (block is ContentBlock.ImageBlock) images += uri
        }

        val files = HashMap<String, File>()
        val unused = HashSet<File>()
        var added = 0
        var missing = 0
        try {
            while (files.size < wanted.size) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (name !in wanted || name in files) continue
                val file = newFile(context, isImage = name in images)
                unused += file
                copyLimited(zip, file)
                val named = if (name in images) withImageExtension(file) else file
                unused -= file
                unused += named
                files[name] = named
            }

            for (plan in planned) {
                val uris = HashMap<String, String>()
                for (block in plan.blocks) {
                    val uri = block.mediaUri() ?: continue
                    uris[uri] = safeAddress(block, uri, files) { missing++ }
                }
                val content =
                    if (uris.isEmpty()) plan.note.content else serializeBlocksToContent(plan.blocks.withMediaUris(uris))
                val entity = plan.note.toEntity(plan.serverId, content, now)
                val id = repository.insertNote(entity, userId)
                // It must not ring now for a time long gone.
                entity.reminderAt?.takeIf { it <= now }?.let { ReminderLog.markShown(context, id, it) }
                plan.blocks.forEach { block -> files[block.mediaUri()]?.let { unused -= it } }
                // No editor is open to upload the pictures; this makes the sync do it.
                if (plan.blocks.any { it is ContentBlock.ImageBlock && it.uri in files }) {
                    repeat(ImageRetryStore.MAX_RETRIES) { ImageRetryStore.incrementAndCheck(context, id) }
                }
                added++
            }
            for (note in takenFromTrash) {
                repository.restoreFromTrash(note)
                added++
            }
        } finally {
            unused.forEach { it.delete() }
        }
        return Restored(added, alreadyHere, missing)
    }

    private fun readDocument(zip: ZipInputStream): Document {
        val entry = zip.nextEntry
        if (entry == null || entry.name != NOTES_ENTRY) throw NotABackupException()
        val document = try {
            json.decodeFromStream<Document>(Limited(zip, MAX_NOTES_BYTES))
        } catch (e: SerializationException) {
            Logger.w("NotesBackup", "notes.json could not be parsed", e)
            throw NotABackupException()
        }
        if (document.format != FORMAT) throw NotABackupException()
        if (document.version > VERSION) throw NewerBackupException()
        return document
    }

    /**
     * An address of a file on this phone is never taken from the backup: a
     * forged one could make the app upload its own private files.
     */
    private fun safeAddress(
        block: ContentBlock,
        uri: String,
        files: Map<String, File>,
        onMissing: () -> Unit
    ): String {
        files[uri]?.let { return Uri.fromFile(it).toString() }
        if (uri.startsWith("https://") || LocalImageUri.isMarker(uri) || LocalAudioUri.isMarker(uri)) return uri
        onMissing()
        return if (block is ContentBlock.AudioBlock) LocalAudioUri.toMarker(uri) else LocalImageUri.toMarker(uri)
    }

    private fun Note.toEntity(serverId: String, content: String, now: Long): NoteEntity {
        val repeat = reminderRepeat.takeIf {
            it == NoteAlarmScheduler.REPEAT_DAILY || it == NoteAlarmScheduler.REPEAT_WEEKLY ||
                NoteAlarmScheduler.isMonthly(it)
        } ?: NoteAlarmScheduler.REPEAT_NONE
        // A passed one-time reminder stays, shown as overdue like before.
        val reminder = reminderAt?.takeIf { it > 0 }?.let {
            if (it > now) it else NoteAlarmScheduler.computeNextTrigger(it, repeat, now) ?: it
        }
        val created = createdAt.takeIf { it in 1..now } ?: now
        return NoteEntity(
            title = title,
            content = content,
            createdAt = created,
            updatedAt = updatedAt.takeIf { it in created..now } ?: created,
            isFavorite = isFavorite,
            isPinned = isPinned,
            isTrashed = isTrashed,
            backgroundColor = backgroundColor,
            backgroundColorKey = backgroundColorKey,
            fontWeight = fontWeight,
            textSize = textSize,
            serverId = serverId,
            reminderAt = reminder,
            reminderRepeat = if (reminder == null) NoteAlarmScheduler.REPEAT_NONE else repeat,
            reminderAlertMode = if (reminderAlertMode == NoteAlarmScheduler.ALERT_ALARM) {
                NoteAlarmScheduler.ALERT_ALARM
            } else {
                NoteAlarmScheduler.ALERT_SOUND
            },
            folder = if (isLocked) NoteLock.FOLDER else "",
            isLocked = isLocked
        )
    }

    /** Our own name: one from the file could point outside the folder. */
    private fun newFile(context: Context, isImage: Boolean): File {
        val dir = File(context.filesDir, if (isImage) "images" else "audios").apply { mkdirs() }
        return File(dir, if (isImage) "img_${UUID.randomUUID()}.img" else "voice_${UUID.randomUUID()}.m4a")
    }

    private fun copyLimited(input: InputStream, file: File) {
        file.outputStream().use { Limited(input, MAX_MEDIA_BYTES).copyTo(it) }
    }

    private fun withImageExtension(file: File): File {
        val head = file.inputStream().use { input ->
            ByteArray(16).let { it.copyOf(input.read(it).coerceAtLeast(0)) }
        }
        val ext = ImageSniffer.detect(head)?.ext ?: return file
        val named = File(file.parentFile, "${file.nameWithoutExtension}.$ext")
        return if (file.renameTo(named)) named else file
    }

    private class KeepOpen(out: OutputStream) : FilterOutputStream(out) {
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun close() = flush()
    }

    private class Limited(input: InputStream, private var left: Long) : FilterInputStream(input) {
        override fun read(): Int = super.read().also { if (it >= 0) count(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) count(it) }

        private fun count(n: Int) {
            left -= n
            if (left < 0) throw IOException("the backup holds a file that is too big")
        }

        override fun close() = Unit
    }
}
