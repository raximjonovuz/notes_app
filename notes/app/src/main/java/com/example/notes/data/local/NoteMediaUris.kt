package com.example.notes.data.local

import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.serializeBlocksToContent

/** Address of an image or audio block, null for text. */
fun ContentBlock.mediaUri(): String? = when (this) {
    is ContentBlock.ImageBlock -> uri
    is ContentBlock.AudioBlock -> uri
    is ContentBlock.TextBlock -> null
}

/** Same blocks with media addresses swapped according to [uris]. */
fun List<ContentBlock>.withMediaUris(uris: Map<String, String>): List<ContentBlock> = map { block ->
    val replacement = block.mediaUri()?.let { uris[it] } ?: return@map block
    when (block) {
        is ContentBlock.ImageBlock -> block.copy(uri = replacement)
        is ContentBlock.AudioBlock -> block.copy(uri = replacement)
        is ContentBlock.TextBlock -> block
    }
}

/**
 * If [old] and [new] differ only in media addresses (an upload finished),
 * returns old address -> new address. Returns null when anything else changed.
 */
fun mediaOnlyChanges(old: String, new: String): Map<String, String>? {
    val oldBlocks = parseBlocksFromContent(old)
    val newBlocks = parseBlocksFromContent(new)
    val oldUris = oldBlocks.mapNotNull { it.mediaUri() }
    val newUris = newBlocks.mapNotNull { it.mediaUri() }
    if (oldUris.size != newUris.size) return null
    fun skeleton(blocks: List<ContentBlock>) =
        serializeBlocksToContent(blocks.withMediaUris(blocks.mapNotNull { it.mediaUri() }.associateWith { "media" }))
    if (skeleton(oldBlocks) != skeleton(newBlocks)) return null
    return oldUris.zip(newUris).filter { (a, b) -> a != b }.toMap()
}

/**
 * Atomically swaps media addresses in the stored note and marks it dirty.
 * Returns the new row, or null when the note is gone or holds none of them.
 */
suspend fun NoteDao.replaceMediaUris(noteId: Long, uris: Map<String, String>): NoteEntity? {
    repeat(5) {
        val current = getNoteById(noteId) ?: return null
        val blocks = parseBlocksFromContent(current.content)
        val replaced = blocks.withMediaUris(uris)
        if (replaced == blocks) return null
        val row = current.copy(
            content = serializeBlocksToContent(replaced),
            dirtyRevision = current.dirtyRevision + 1
        )
        if (updateIfUnedited(row, current.dirtyRevision)) return row
    }
    return null
}
