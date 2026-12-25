package com.example.notes.util

import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.blocksToPlainText
import com.example.notes.ui.edit.parseBlocksFromContent
import java.util.concurrent.ConcurrentHashMap

/**
 * Search over what the user sees. The stored content is a JSON document, so
 * matching it directly would find field names and addresses instead of words.
 */
object NoteSearch {

    /**
     * Lower case, one kind of apostrophe (o' / oʻ / o‘) and е for ё. Keeps the
     * length, so a position found in the result is valid in [text].
     */
    fun fold(text: String): String = buildString(text.length) {
        for (c in text) {
            append(
                when (c) {
                    '\u02BB', '\u02BC', '\u2018', '\u2019', '\u201B', '`', '\u00B4', '\u2032' -> '\''
                    'ё', 'Ё' -> 'е'
                    else -> c.lowercaseChar()
                }
            )
        }
    }

    /** Every place [query] occurs in [text], without overlaps. */
    fun findAll(text: String, query: String): List<IntRange> {
        val q = fold(query.trim())
        if (q.isEmpty()) return emptyList()
        val folded = fold(text)
        return buildList {
            var at = folded.indexOf(q)
            while (at >= 0) {
                add(at until at + q.length)
                at = folded.indexOf(q, at + q.length)
            }
        }
    }

    fun hasImage(note: NoteEntity): Boolean =
        note.imageUris.isNotBlank() ||
            parseBlocksFromContent(note.content).any { it is ContentBlock.ImageBlock }

    /** Remembers each note's readable text, so typing a query does not parse every note again. */
    class Index {
        private class Entry(val title: String, val content: String, val text: String)

        private val entries = ConcurrentHashMap<Long, Entry>()

        fun filter(notes: List<NoteEntity>, query: String): List<NoteEntity> {
            val q = fold(query.trim())
            return if (q.isEmpty()) notes else notes.filter { textOf(it).contains(q) }
        }

        private fun textOf(note: NoteEntity): String {
            entries[note.id]?.let { if (it.title == note.title && it.content == note.content) return it.text }
            val body = blocksToPlainText(parseBlocksFromContent(note.content))
            val text = fold(note.title + "\n" + body)
            entries[note.id] = Entry(note.title, note.content, text)
            return text
        }
    }
}
