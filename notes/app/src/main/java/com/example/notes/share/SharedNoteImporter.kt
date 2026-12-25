package com.example.notes.share

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.serializeBlocksToContent
import com.example.notes.util.ImageSniffer
import com.example.notes.util.Logger
import java.io.File
import java.io.InputStream
import java.util.UUID

/** Turns what another app shared (text, link, pictures) into a saved note. */
object SharedNoteImporter {

    /** Keeps the note under the server's 1 MB limit even when every letter takes 3 bytes. */
    const val MAX_TEXT_LENGTH = 300_000
    const val MAX_IMAGES = 10
    private const val MAX_IMAGE_BYTES = 30L * 1024 * 1024
    private const val MAX_TITLE_LENGTH = 200

    data class Shared(
        val subject: String = "",
        val text: String = "",
        val images: List<Uri> = emptyList(),
        val textFile: Uri? = null
    )

    data class Result(
        /** Null when there was nothing that could be saved. */
        val noteId: Long?,
        /** Part of the text or some of the pictures did not fit or could not be read. */
        val incomplete: Boolean
    )

    fun read(intent: Intent): Shared? {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return null
        val streams = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        }
        val isImage = intent.type?.startsWith("image/") == true
        return Shared(
            subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString().orEmpty().trim(),
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty().trim(),
            images = if (isImage) streams else emptyList(),
            textFile = if (isImage) null else streams.firstOrNull()
        )
    }

    suspend fun save(context: Context, repository: NoteRepository, shared: Shared): Result {
        var text = shared.text
        var incomplete = false
        if (text.isEmpty() && shared.textFile != null) {
            val fromFile = readText(context, shared.textFile)
            if (fromFile == null) incomplete = true else text = fromFile.trim()
        }
        if (text.length > MAX_TEXT_LENGTH) {
            text = cut(text, MAX_TEXT_LENGTH)
            incomplete = true
        }

        val images = shared.images.take(MAX_IMAGES).mapNotNull { copyImage(context, it) }
        if (images.size < shared.images.size) incomplete = true

        // Browsers send the page name as the subject and the address as the text.
        val title = cut(shared.subject.replace('\n', ' '), MAX_TITLE_LENGTH)
            .takeUnless { text.startsWith(it) }.orEmpty()
        if (text.isEmpty() && title.isEmpty() && images.isEmpty()) return Result(null, incomplete)

        val blocks = images.map { ContentBlock.ImageBlock(uri = Uri.fromFile(it).toString()) } +
            ContentBlock.TextBlock(text = text)
        val id = repository.insertNote(NoteEntity(title = title, content = serializeBlocksToContent(blocks)))
        return Result(id, incomplete)
    }

    /** Never splits an emoji in half. */
    private fun cut(text: String, max: Int): String = when {
        text.length <= max -> text
        text[max - 1].isHighSurrogate() -> text.take(max - 1)
        else -> text.take(max)
    }

    /**
     * Only other apps' content is read: with a file:// address, or one of our
     * own, another app could make us open this app's private files.
     */
    private fun open(context: Context, uri: Uri): InputStream? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        if (uri.authority.orEmpty().substringAfterLast('@').startsWith(context.packageName)) return null
        return context.contentResolver.openInputStream(uri)
    }

    private fun readText(context: Context, uri: Uri): String? = try {
        open(context, uri)?.use { input ->
            val reader = input.bufferedReader()
            val buffer = CharArray(8192)
            val out = StringBuilder()
            // One letter more than fits, so that the caller sees it was cut.
            while (out.length <= MAX_TEXT_LENGTH) {
                val n = reader.read(buffer)
                if (n < 0) break
                out.append(buffer, 0, n)
            }
            out.toString()
        }
    } catch (e: Exception) {
        Logger.w("SharedNoteImporter", "shared text file could not be read", e)
        null
    }

    private fun copyImage(context: Context, uri: Uri): File? {
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val temp = File(dir, "img_${UUID.randomUUID()}.img")
        try {
            val copied = open(context, uri)?.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMAGE_BYTES) return@use false
                        output.write(buffer, 0, n)
                    }
                    total > 0
                }
            } ?: false
            if (copied) {
                val head = temp.inputStream().use { input ->
                    ByteArray(16).let { it.copyOf(input.read(it).coerceAtLeast(0)) }
                }
                val ext = ImageSniffer.detect(head)?.ext ?: return temp
                val named = File(dir, "${temp.nameWithoutExtension}.$ext")
                return if (temp.renameTo(named)) named else temp
            }
        } catch (e: Exception) {
            Logger.w("SharedNoteImporter", "shared image could not be copied", e)
        }
        temp.delete()
        return null
    }
}
