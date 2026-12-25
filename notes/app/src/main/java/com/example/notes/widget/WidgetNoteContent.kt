package com.example.notes.widget

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.RichDocumentAdapter
import com.example.notes.ui.edit.TEXT_SIZE_VALUES
import com.example.notes.ui.edit.parseBlocksFromContent

/** One row of the widget's list. */
internal sealed interface WidgetRow {
    data class Text(val text: CharSequence) : WidgetRow
    data class Picture(val uri: String) : WidgetRow
    data object Voice : WidgetRow
}

/** A note's content cut into rows the home screen can draw. */
internal object WidgetNoteContent {
    /** The rows travel to the launcher in one message of limited size. */
    const val MAX_CHARS = 20_000
    private const val ROW_CHARS = 800
    private const val NORMAL_SIZE = 16f

    fun rows(content: String): List<WidgetRow> {
        val rows = mutableListOf<WidgetRow>()
        var left = MAX_CHARS
        for (block in runCatching { parseBlocksFromContent(content) }.getOrDefault(emptyList())) {
            when (block) {
                is ContentBlock.ImageBlock -> rows += WidgetRow.Picture(block.uri)
                is ContentBlock.AudioBlock -> rows += WidgetRow.Voice
                is ContentBlock.TextBlock -> if (left > 0) {
                    textRows(block, left).forEach {
                        rows += it
                        left -= it.text.length
                    }
                }
            }
        }
        return rows
    }

    private fun textRows(block: ContentBlock.TextBlock, limit: Int): List<WidgetRow.Text> {
        if (block.text.isBlank()) return emptyList()
        val rows = mutableListOf<WidgetRow.Text>()
        var row = SpannableStringBuilder()
        var used = 0
        var lineStart = 0
        for ((index, line) in block.text.split('\n').withIndex()) {
            if (used >= limit) break
            if (row.length >= ROW_CHARS) {
                rows += WidgetRow.Text(row)
                row = SpannableStringBuilder()
            } else if (index > 0) {
                row.append('\n')
            }
            val before = row.length
            row.appendLine(block, line.take(limit - used), lineStart, block.fontSizeForLine(index))
            used += row.length - before + 1
            lineStart += line.length + 1
        }
        if (row.isNotBlank()) rows += WidgetRow.Text(row)
        return rows
    }

    private fun SpannableStringBuilder.appendLine(
        block: ContentBlock.TextBlock,
        line: String,
        lineStart: Int,
        sizeIndex: Int
    ) {
        val rowStart = length
        // Checklist rows are stored as "- [x] milk".
        val parsed = RichDocumentAdapter.parseChecklistLine(line)
        if (parsed.hasCheckbox) append(if (parsed.checked) "☑ " else "☐ ")
        val textStart = length
        append(parsed.cleanText)
        if (length == rowStart) return
        if (parsed.checked) span(StrikethroughSpan(), textStart, length)
        val size = TEXT_SIZE_VALUES[sizeIndex.coerceIn(0, TEXT_SIZE_VALUES.lastIndex)]
        if (size.toFloat() != NORMAL_SIZE) span(RelativeSizeSpan(size / NORMAL_SIZE), rowStart, length)
        // From positions in the block to positions in this row.
        val shift = textStart - lineStart - parsed.strippedPrefixLen
        for (style in block.styleRanges) {
            val from = (style.start + shift).coerceAtLeast(textStart)
            val to = (style.end + shift).coerceAtMost(length)
            if (from >= to) continue
            if (style.bold) span(StyleSpan(Typeface.BOLD), from, to)
            if (style.italic) span(StyleSpan(Typeface.ITALIC), from, to)
            if (style.underline) span(UnderlineSpan(), from, to)
            if (style.strikethrough) span(StrikethroughSpan(), from, to)
        }
    }

    private fun SpannableStringBuilder.span(what: Any, from: Int, to: Int) {
        if (from < to) setSpan(what, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}
