package com.example.notes.util

import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.RichDocumentAdapter
import com.example.notes.ui.edit.parseBlocksFromContent

/** A note as plain text, for places that cannot draw the editor's blocks. */
object NotePreview {
    fun text(content: String, maxLength: Int = 240): String = blocks(content)
        .filterIsInstance<ContentBlock.TextBlock>()
        .flatMap { it.text.split('\n') }
        .mapNotNull(::line)
        .joinToString("\n")
        .take(maxLength)

    fun hasImage(content: String) = blocks(content).any { it is ContentBlock.ImageBlock }

    fun hasAudio(content: String) = blocks(content).any { it is ContentBlock.AudioBlock }

    private fun blocks(content: String) =
        runCatching { parseBlocksFromContent(content) }.getOrDefault(emptyList())

    /** Checklist rows are stored as "- [x] milk". */
    private fun line(raw: String): String? {
        val parsed = RichDocumentAdapter.parseChecklistLine(raw)
        val text = parsed.cleanText.trim()
        return when {
            text.isEmpty() -> null
            !parsed.hasCheckbox -> text
            parsed.checked -> "☑ $text"
            else -> "☐ $text"
        }
    }
}
