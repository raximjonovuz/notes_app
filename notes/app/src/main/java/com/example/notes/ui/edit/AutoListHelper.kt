package com.example.notes.ui.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Smart auto-list and auto-indent helper for plain text blocks.
 *
 * - Typing `1. ` (or `- ` / `* `) at the start of a line automatically indents it
 *   with two leading spaces (`  1. ` / `  - `).
 * - Pressing Enter on a numbered (`  1. Item`) or bulleted (`  - Item`) line
 *   automatically continues the list on the next line (`  2. ` / `  - `) with
 *   the same indentation.
 * - Pressing Enter on an empty list item (`  2. ` / `  - `) exits the list
 *   and clears the empty prefix.
 */
object AutoListHelper {

    private const val DEFAULT_INDENT = "  "

    private val NUMBERED_TRIGGER_REGEX = Regex("""^(\d+)([.)]) $""")
    private val BULLET_TRIGGER_REGEX = Regex("""^([-*•]) $""")

    private val NUMBERED_LINE_REGEX = Regex("""^(\s*)(\d+)([.)])\s+(.*)$""")
    private val BULLET_LINE_REGEX = Regex("""^(\s*)([-*•])\s+(.*)$""")

    fun apply(oldText: String, newValue: TextFieldValue): TextFieldValue {
        // Only act on single-character insertions with a collapsed cursor and no active IME composition.
        if (newValue.composition != null) return newValue
        if (!newValue.selection.collapsed) return newValue
        val newText = newValue.text
        if (newText.length != oldText.length + 1) return newValue

        val cursor = newValue.selection.start
        if (cursor <= 0 || cursor > newText.length) return newValue

        val insertedChar = newText[cursor - 1]
        return when (insertedChar) {
            ' ' -> handleSpaceTrigger(newText, cursor, newValue)
            '\n' -> handleEnterContinuation(newText, cursor, newValue)
            else -> newValue
        }
    }

    private fun handleSpaceTrigger(
        text: String,
        cursor: Int,
        original: TextFieldValue
    ): TextFieldValue {
        val lineStart = text.lastIndexOf('\n', startIndex = cursor - 1) + 1
        val lineUpToCursor = text.substring(lineStart, cursor)

        // Only auto-indent if the user typed the marker at column 0 (no leading indent yet).
        val isNumberedTrigger = NUMBERED_TRIGGER_REGEX.matches(lineUpToCursor)
        val isBulletTrigger = BULLET_TRIGGER_REGEX.matches(lineUpToCursor)
        if (!isNumberedTrigger && !isBulletTrigger) return original

        val updatedText = buildString(text.length + DEFAULT_INDENT.length) {
            append(text, 0, lineStart)
            append(DEFAULT_INDENT)
            append(text, lineStart, text.length)
        }
        val newCursor = cursor + DEFAULT_INDENT.length
        return original.copy(
            text = updatedText,
            selection = TextRange(newCursor)
        )
    }

    private fun handleEnterContinuation(
        text: String,
        cursor: Int,
        original: TextFieldValue
    ): TextFieldValue {
        // `cursor - 1` is the newly inserted '\n'. Find the line immediately before it.
        val newlineIndex = cursor - 1
        val prevLineStart = if (newlineIndex == 0) {
            0
        } else {
            text.lastIndexOf('\n', startIndex = newlineIndex - 1) + 1
        }
        val prevLine = text.substring(prevLineStart, newlineIndex)

        val numberedMatch = NUMBERED_LINE_REGEX.matchEntire(prevLine)
        if (numberedMatch != null) {
            val indent = numberedMatch.groupValues[1]
            val number = numberedMatch.groupValues[2].toIntOrNull() ?: return original
            val delim = numberedMatch.groupValues[3]
            val rest = numberedMatch.groupValues[4]

            return if (rest.isBlank()) {
                // Empty list item -> exit list by removing the empty prefix and the newline.
                exitList(text, prevLineStart, cursor, original)
            } else {
                val nextPrefix = "$indent${number + 1}$delim "
                insertPrefix(text, cursor, nextPrefix, original)
            }
        }

        val bulletMatch = BULLET_LINE_REGEX.matchEntire(prevLine)
        if (bulletMatch != null) {
            val indent = bulletMatch.groupValues[1]
            val bullet = bulletMatch.groupValues[2]
            val rest = bulletMatch.groupValues[3]

            return if (rest.isBlank()) {
                exitList(text, prevLineStart, cursor, original)
            } else {
                val nextPrefix = "$indent$bullet "
                insertPrefix(text, cursor, nextPrefix, original)
            }
        }

        return original
    }

    private fun insertPrefix(
        text: String,
        cursor: Int,
        prefix: String,
        original: TextFieldValue
    ): TextFieldValue {
        val updatedText = buildString(text.length + prefix.length) {
            append(text, 0, cursor)
            append(prefix)
            append(text, cursor, text.length)
        }
        val newCursor = cursor + prefix.length
        return original.copy(
            text = updatedText,
            selection = TextRange(newCursor)
        )
    }

    private fun exitList(
        text: String,
        prevLineStart: Int,
        cursor: Int,
        original: TextFieldValue
    ): TextFieldValue {
        val updatedText = buildString(text.length) {
            append(text, 0, prevLineStart)
            append(text, cursor, text.length)
        }
        return original.copy(
            text = updatedText,
            selection = TextRange(prevLineStart)
        )
    }
}
