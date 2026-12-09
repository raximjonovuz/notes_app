package com.example.notes.ui.edit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable

/**
 * V2.6 — per-character rich-text styling.
 *
 * Each [StyleRange] is a `[start, end)` interval that applies one or more
 * of: bold, italic, underline, strikethrough, colorIndex. Multiple
 * ranges may cover the same character; the renderer unions them, with
 * the *last* range in the list winning per attribute.
 *
 * Ranges are stored *relative to the underlying plain text* of a
 * [ContentBlock.TextBlock]. When the user types or deletes text the
 * ranges are re-aligned via [StyleRanges.shiftOnTextChange].
 *
 * A range with `start == end` is treated as an "anchor" — it carries the
 * active style for the next character the user types. Anchors are stripped
 * before serialization via [StyleRanges.dropAnchors].
 *
 * V5.0: `strikethrough` was added. For backwards compatibility the
 * serialised form keeps the old layout — strikethrough is encoded as an
 * extra field `s` after `b|i|u` (e.g. `b|i|u|sN`). Older builds will
 * ignore the trailing token, newer builds will fail to decode it.
 */
@Immutable
@Serializable
data class StyleRange(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    /** 0 = auto (onSurface), 1 = red, 2 = green, 3 = blue, 4 = purple, 5 = orange */
    val colorIndex: Int = 0,
    /** 0 = inherit block/line default, otherwise explicit 10..48 sp */
    val fontSizeSp: Int = 0
) {
    init {
        require(start >= 0) { "StyleRange start ($start) must be >= 0" }
        require(end >= start) { "StyleRange end ($end) must be >= start ($start)" }
    }

    /** True if any visible style attribute is set. */
    val isStyled: Boolean
        get() = bold || italic || underline || strikethrough || colorIndex != 0 || fontSizeSp > 0
}

/** Identifier for a single per-character style attribute. */
enum class StyleAttribute { BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, COLOR }

/**
 * Snapshot of which of bold/italic/underline/strikethrough/color are
 * active at a given cursor position. Used to communicate "active style
 * for next typed character" between the editor and the ViewModel.
 */
data class StyleAttributeState(
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strikethrough: Boolean = false,
    val colorIndex: Int,
    val fontSizeSp: Int = 0
) {
    /** True if any attribute is set. */
    val isActive: Boolean
        get() = bold || italic || underline || strikethrough || colorIndex != 0 || fontSizeSp > 0

    /** Flip a SINGLE attribute, returning a new state. */
    fun toggled(attribute: StyleAttribute, on: Boolean = true): StyleAttributeState =
        when (attribute) {
            StyleAttribute.BOLD -> copy(bold = on)
            StyleAttribute.ITALIC -> copy(italic = on)
            StyleAttribute.UNDERLINE -> copy(underline = on)
            StyleAttribute.STRIKETHROUGH -> copy(strikethrough = on)
            StyleAttribute.COLOR -> this // Color handled via setColorIndex
        }

    fun withColor(index: Int): StyleAttributeState = copy(colorIndex = index.coerceIn(0, 5))

    fun withFontSizeSp(sp: Int): StyleAttributeState =
        copy(fontSizeSp = if (sp <= 0) 0 else sp.coerceIn(10, 48))

    companion object {
        val EMPTY = StyleAttributeState(
            bold = false,
            italic = false,
            underline = false,
            strikethrough = false,
            colorIndex = 0
        )
    }
}

/* -----------------------------------------------------------------------
 * StyleRanges — utility object owning the algorithmic logic over lists of
 *               [StyleRange]. Stateless; all methods are pure.
 * --------------------------------------------------------------------- */
object StyleRanges {

    /** Resolve a 0..5 colorIndex into a Compose [Color]. 0 = unspecified (auto). */
    fun colorFor(index: Int): Color = when (index.coerceIn(0, 5)) {
        1 -> Color(0xFFD32F2F) // red
        2 -> Color(0xFF388E3C) // green
        3 -> Color(0xFF1976D2) // blue
        4 -> Color(0xFF7B1FA2) // purple
        5 -> Color(0xFFF57C00) // orange
        else -> Color.Unspecified
    }

    /**
     * Render the given plain [text] as an [AnnotatedString] with the styles
     * in [ranges] applied per character. For overlapping positions the
     * *last* range in the list takes precedence per attribute.
     */
    fun toAnnotatedString(text: String, ranges: List<StyleRange>): AnnotatedString {
        if (ranges.isEmpty()) return AnnotatedString(text)
        val len = text.length
        if (len == 0) return AnnotatedString("")
        return buildAnnotatedString {
            var i = 0
            while (i < len) {
                val matching = ranges.filter { it.start <= i && i < it.end }
                if (matching.isEmpty()) {
                    append(text[i])
                    i++
                } else {
                    val bold = matching.any { it.bold }
                    val italic = matching.any { it.italic }
                    val underline = matching.any { it.underline }
                    val strike = matching.any { it.strikethrough }
                    val colorIdx = matching.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0
                    val fontSizeSp = matching.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0
                    // Combine underline + line-through into a single
                    // TextDecoration when both are present.
                    val decorations = buildList {
                        if (underline) add(TextDecoration.Underline)
                        if (strike) add(TextDecoration.LineThrough)
                    }
                    val span = SpanStyle(
                        color = if (colorIdx == 0) Color.Unspecified else colorFor(colorIdx),
                        fontSize = if (fontSizeSp > 0) fontSizeSp.sp else TextUnit.Unspecified,
                        fontWeight = if (bold) FontWeight.Bold else null,
                        fontStyle = if (italic) FontStyle.Italic else null,
                        textDecoration = decorations.takeIf { it.isNotEmpty() }?.let { TextDecoration.combine(it) }
                    )
                    // Extend the styled run as long as the union of styles
                    // stays identical — cheaper than per-char spans.
                    var j = i + 1
                    while (j < len) {
                        val m2 = ranges.filter { it.start <= j && j < it.end }
                        if (m2.isEmpty()) break
                        val b2 = m2.any { it.bold }
                        val i2 = m2.any { it.italic }
                        val u2 = m2.any { it.underline }
                        val s2 = m2.any { it.strikethrough }
                        val c2 = m2.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0
                        val f2 = m2.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0
                        if (b2 != bold || i2 != italic || u2 != underline || s2 != strike || c2 != colorIdx || f2 != fontSizeSp) break
                        j++
                    }
                    withStyle(span) { append(text.substring(i, j)) }
                    i = j
                }
            }
        }
    }

    /* ---------------- Active-state queries ---------------- */

    /**
     * True iff every character in the selection has [attribute] applied.
     * Collapsed selection (cursor only) returns false.
     */
    fun isFullyStyled(
        ranges: List<StyleRange>,
        selection: TextRange,
        textLength: Int,
        attribute: StyleAttribute
    ): Boolean {
        if (selection.collapsed) return false
        val s = selection.min
        val e = selection.max
        if (s >= e || s < 0 || e > textLength) return false
        for (pos in s until e) {
            val matching = ranges.filter { it.start <= pos && pos < it.end }
            if (matching.isEmpty()) return false
            when (attribute) {
                StyleAttribute.BOLD -> if (matching.none { it.bold }) return false
                StyleAttribute.ITALIC -> if (matching.none { it.italic }) return false
                StyleAttribute.UNDERLINE -> if (matching.none { it.underline }) return false
                StyleAttribute.STRIKETHROUGH -> if (matching.none { it.strikethrough }) return false
                StyleAttribute.COLOR -> if (matching.none { it.colorIndex != 0 }) return false
            }
        }
        return true
    }

    /** Resolve the per-character attribute state at a single position. */
    fun attributeAt(ranges: List<StyleRange>, pos: Int): StyleAttributeState {
        // V5.1.6 — anchors (start == end) take priority at the exact cursor
        // position so armed toolbar styles (Bold, Color, etc.) are visible
        // immediately and survive re-toggles.
        val anchor = ranges.lastOrNull { it.start == pos && it.end == pos && it.isStyled }
        if (anchor != null) {
            return StyleAttributeState(
                bold = anchor.bold,
                italic = anchor.italic,
                underline = anchor.underline,
                strikethrough = anchor.strikethrough,
                colorIndex = anchor.colorIndex,
                fontSizeSp = anchor.fontSizeSp
            )
        }
        val covering = ranges.filter { it.start <= pos && pos < it.end }
        if (covering.isEmpty()) return StyleAttributeState.EMPTY
        return StyleAttributeState(
            bold = covering.any { it.bold },
            italic = covering.any { it.italic },
            underline = covering.any { it.underline },
            strikethrough = covering.any { it.strikethrough },
            colorIndex = covering.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0,
            fontSizeSp = covering.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0
        )
    }

    /** Are any characters in the selection bold? Returns null for collapsed selection. */
    fun isMixed(
        ranges: List<StyleRange>,
        selection: TextRange,
        textLength: Int,
        attribute: StyleAttribute
    ): Boolean? {
        if (selection.collapsed) return null
        val s = selection.min
        val e = selection.max
        if (s >= e || s < 0 || e > textLength) return null
        val total = (e - s)
        var onCount = 0
        for (pos in s until e) {
            val r = ranges.find { it.start <= pos && pos < it.end } ?: continue
            val on = when (attribute) {
                StyleAttribute.BOLD -> r.bold
                StyleAttribute.ITALIC -> r.italic
                StyleAttribute.UNDERLINE -> r.underline
                StyleAttribute.STRIKETHROUGH -> r.strikethrough
                StyleAttribute.COLOR -> r.colorIndex != 0
            }
            if (on) onCount++
        }
        return onCount in 1 until total
    }

    private fun StyleRange.slice(from: Int, to: Int): StyleRange = copy(start = from, end = to)

    fun canonical(ranges: List<StyleRange>): List<StyleRange> {
        val nonAnchors = ranges.filter { it.start < it.end }
        val anchors = ranges.filter { it.start == it.end }
        val points = nonAnchors.flatMap { listOf(it.start, it.end) }.distinct().sorted()
        if (points.size < 2) return mergeRanges(nonAnchors) + anchors
        val out = mutableListOf<StyleRange>()
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val covers = nonAnchors.filter { it.start <= a && it.end >= b }
            if (covers.isEmpty()) continue
            val lastColor = covers.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0
            val lastFontSize = covers.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0
            val run = StyleRange(
                start = a,
                end = b,
                bold = covers.any { it.bold },
                italic = covers.any { it.italic },
                underline = covers.any { it.underline },
                strikethrough = covers.any { it.strikethrough },
                colorIndex = lastColor,
                fontSizeSp = lastFontSize
            )
            if (out.lastOrNull()?.let { it.end == run.start && it.copy(end = run.end) == run } == true) {
                out[out.lastIndex] = out.last().copy(end = run.end)
            } else {
                out += run
            }
        }
        return mergeRanges(out) + anchors
    }

    /* ---------------- Selection-aware toggles ---------------- */

    /**
     * Toggle [attribute] (BOLD / ITALIC / UNDERLINE / STRIKETHROUGH) across the selection.
     * If the selection is collapsed the list is returned unchanged; the
     * caller should use [anchorAtCursor] to set the pending style for the
     * next typed character instead.
     *
     * If every character in the selection already has [attribute] the
     * attribute is removed; otherwise it is added to every position in the selection.
     */
    fun toggleAttribute(
        ranges: List<StyleRange>,
        selection: TextRange,
        attribute: StyleAttribute
    ): List<StyleRange> {
        if (selection.collapsed) return ranges
        val s = selection.min.coerceAtLeast(0)
        val e = selection.max
        if (s >= e) return ranges

        val canonicalRanges = canonical(ranges)
        val alreadyOn = isFullyStyled(canonicalRanges, selection, e, attribute)
        val newOnFlag = !alreadyOn

        // Collect all distinct boundary points including selection boundaries
        val points = (canonicalRanges.flatMap { listOf(it.start, it.end) } + listOf(s, e))
            .distinct()
            .sorted()

        val out = mutableListOf<StyleRange>()
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (a >= b) continue

            val covers = canonicalRanges.filter { it.start <= a && it.end >= b }
            val inSelection = a >= s && b <= e

            var bold = covers.any { it.bold }
            var italic = covers.any { it.italic }
            var underline = covers.any { it.underline }
            var strike = covers.any { it.strikethrough }
            val color = covers.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0
            val fontSize = covers.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0

            if (inSelection) {
                when (attribute) {
                    StyleAttribute.BOLD -> bold = newOnFlag
                    StyleAttribute.ITALIC -> italic = newOnFlag
                    StyleAttribute.UNDERLINE -> underline = newOnFlag
                    StyleAttribute.STRIKETHROUGH -> strike = newOnFlag
                    StyleAttribute.COLOR -> Unit
                }
            }

            if (bold || italic || underline || strike || color != 0 || fontSize > 0) {
                out += StyleRange(a, b, bold, italic, underline, strike, color, fontSize)
            }
        }
        return mergeRanges(out)
    }

    /**
     * Set the [colorIndex] across the selection. If [colorIndex] == 0 the
     * selection has its color attribute removed.
     */
    fun setColor(
        ranges: List<StyleRange>,
        selection: TextRange,
        colorIndex: Int
    ): List<StyleRange> {
        if (selection.collapsed) return ranges
        val s = selection.min.coerceAtLeast(0)
        val e = selection.max
        if (s >= e) return ranges
        val ci = colorIndex.coerceIn(0, 5)

        val canonicalRanges = canonical(ranges)
        val points = (canonicalRanges.flatMap { listOf(it.start, it.end) } + listOf(s, e))
            .distinct()
            .sorted()

        val out = mutableListOf<StyleRange>()
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (a >= b) continue

            val covers = canonicalRanges.filter { it.start <= a && it.end >= b }
            val inSelection = a >= s && b <= e

            val bold = covers.any { it.bold }
            val italic = covers.any { it.italic }
            val underline = covers.any { it.underline }
            val strike = covers.any { it.strikethrough }
            val color = if (inSelection) ci else (covers.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0)
            val fontSize = covers.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0

            if (bold || italic || underline || strike || color != 0 || fontSize > 0) {
                out += StyleRange(a, b, bold, italic, underline, strike, color, fontSize)
            }
        }
        return mergeRanges(out)
    }

    /**
     * Set explicit [fontSizeSp] (10..48, or 0 for default) across the selection.
     */
    fun setFontSizeSp(
        ranges: List<StyleRange>,
        selection: TextRange,
        fontSizeSp: Int
    ): List<StyleRange> {
        if (selection.collapsed) return ranges
        val s = selection.min.coerceAtLeast(0)
        val e = selection.max
        if (s >= e) return ranges
        val fs = if (fontSizeSp <= 0) 0 else fontSizeSp.coerceIn(10, 48)

        val canonicalRanges = canonical(ranges)
        val points = (canonicalRanges.flatMap { listOf(it.start, it.end) } + listOf(s, e))
            .distinct()
            .sorted()

        val out = mutableListOf<StyleRange>()
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (a >= b) continue

            val covers = canonicalRanges.filter { it.start <= a && it.end >= b }
            val inSelection = a >= s && b <= e

            val bold = covers.any { it.bold }
            val italic = covers.any { it.italic }
            val underline = covers.any { it.underline }
            val strike = covers.any { it.strikethrough }
            val color = covers.lastOrNull { it.colorIndex != 0 }?.colorIndex ?: 0
            val fontSize = if (inSelection) fs else (covers.lastOrNull { it.fontSizeSp > 0 }?.fontSizeSp ?: 0)

            if (bold || italic || underline || strike || color != 0 || fontSize > 0) {
                out += StyleRange(a, b, bold, italic, underline, strike, color, fontSize)
            }
        }
        return mergeRanges(out)
    }

    /* ----------------- Pending-style anchor for cursor ----------------- */

    /**
     * Replace any anchor at [cursor] with a fresh anchor carrying [pending].
     * Returns the merged range list.
     */
    fun anchorAtCursor(
        ranges: List<StyleRange>,
        cursor: Int,
        pending: StyleAttributeState
    ): List<StyleRange> {
        if (!pending.isActive) return ranges.filterNot { it.start == cursor && it.end == cursor }
        val outside = ranges.filterNot { it.start == cursor && it.end == cursor }
        return mergeRanges(
            outside + StyleRange(
                start = cursor,
                end = cursor,
                bold = pending.bold,
                italic = pending.italic,
                underline = pending.underline,
                strikethrough = pending.strikethrough,
                colorIndex = pending.colorIndex,
                fontSizeSp = pending.fontSizeSp
            )
        )
    }

    /**
     * Remove any anchor at [cursor] — used when the cursor moves to a new
     * location and the pending style should clear.
     */
    fun clearAnchorAt(ranges: List<StyleRange>, cursor: Int): List<StyleRange> =
        ranges.filterNot { it.start == cursor && it.end == cursor }

    /* ---------------- Text-change diffing ---------------- */

    /**
     * Realign the range list when the underlying text changes from
     * [oldText] to [newText]. Anchors at the cursor grow with inserted
     * characters; non-anchor ranges that overlap the changed region are
     * trimmed to the edges.
     */
    fun shiftOnTextChange(
        ranges: List<StyleRange>,
        oldText: String,
        newText: String,
        newCursor: Int? = null
    ): List<StyleRange> {
        if (ranges.isEmpty()) return ranges
        if (oldText == newText) return ranges

        val oldReplaceStart: Int
        val oldReplaceEnd: Int
        val newReplaceStart: Int
        val newReplaceEnd: Int

        val insLen = newText.length - oldText.length
        val delLen = oldText.length - newText.length
        if (newCursor != null && insLen > 0 &&
            newCursor - insLen in 0..oldText.length &&
            newCursor <= newText.length &&
            oldText.regionMatches(0, newText, 0, newCursor - insLen) &&
            oldText.regionMatches(newCursor - insLen, newText, newCursor, oldText.length - (newCursor - insLen))
        ) {
            oldReplaceStart = newCursor - insLen
            oldReplaceEnd = newCursor - insLen
            newReplaceStart = newCursor - insLen
            newReplaceEnd = newCursor
        } else if (newCursor != null && delLen > 0 &&
            newCursor in 0..newText.length &&
            oldText.regionMatches(0, newText, 0, newCursor) &&
            oldText.regionMatches(newCursor + delLen, newText, newCursor, newText.length - newCursor)
        ) {
            oldReplaceStart = newCursor
            oldReplaceEnd = newCursor + delLen
            newReplaceStart = newCursor
            newReplaceEnd = newCursor
        } else {
            // Common prefix length.
            var prefix = 0
            val minLen = minOf(oldText.length, newText.length)
            while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++

            // Common suffix length (clamped so prefix+suffix <= min of lengths).
            var suffix = 0
            val maxSuffix = minOf(oldText.length - prefix, newText.length - prefix)
            while (suffix < maxSuffix &&
                oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
            ) suffix++

            oldReplaceStart = prefix
            oldReplaceEnd = oldText.length - suffix
            newReplaceStart = prefix
            newReplaceEnd = newText.length - suffix
        }

        val delta = newReplaceEnd - oldReplaceEnd
        val isPureDeletion = oldReplaceStart < oldReplaceEnd && newReplaceEnd == newReplaceStart
        val hasExplicitAnchorInEdit = ranges.any {
            it.start == it.end && it.start in oldReplaceStart..oldReplaceEnd && it.isStyled
        }

        val result = mutableListOf<StyleRange>()
        for (r in ranges) {
            // 1. Sticky anchors (start == end): preserve active toolbar tools
            //    (Bold, Color, Italic, Underline, Strikethrough) across typing,
            //    IME composition replacements, AND Backspace/deletion!
            if (r.start == r.end) {
                when {
                    r.start < oldReplaceStart -> {
                        result += r
                    }
                    r.start > oldReplaceEnd -> {
                        val shifted = (r.start + delta).coerceIn(0, newText.length)
                        result += r.copy(start = shifted, end = shifted)
                    }
                    else -> {
                        // r.start is within [oldReplaceStart..oldReplaceEnd].
                        if (newReplaceEnd > newReplaceStart) {
                            // Insertion or replacement at/ending at the anchor:
                            // style the new text and re-arm the sticky anchor right after it.
                            result += r.copy(start = newReplaceStart, end = newReplaceEnd)
                        }
                        if (newReplaceEnd in 0..newText.length) {
                            result += r.copy(start = newReplaceEnd, end = newReplaceEnd)
                        }
                    }
                }
                continue
            }

            // 2. Non-anchor ranges: shift if completely outside the edited region.
            val newStart = remapPos(r.start, oldReplaceStart, oldReplaceEnd, delta)
            val newEnd = remapPos(r.end, oldReplaceStart, oldReplaceEnd, delta)
            val overlaps = r.end > oldReplaceStart && r.start < oldReplaceEnd
            if (!overlaps) {
                if (newStart < newEnd && newStart >= 0 && newEnd <= newText.length) {
                    result += r.copy(start = newStart, end = newEnd)
                }
                continue
            }

            // 3. Overlapping non-anchor range: keep before/after segments,
            //    preserve style across IME replacements if the range covered oldReplaceStart,
            //    and if deleting at the tail/inside of a styled span with no explicit anchor
            //    (e.g. reopened note or selection-formatted text), keep an anchor so typing
            //    replacement characters doesn't drop to unstyled default.
            if (r.start < oldReplaceStart) {
                result += r.copy(start = r.start, end = oldReplaceStart)
            }
            if (newReplaceEnd > newReplaceStart && r.start <= oldReplaceStart) {
                result += r.copy(start = newReplaceStart, end = newReplaceEnd)
            }
            if (r.end > oldReplaceEnd) {
                result += r.copy(
                    start = newReplaceEnd,
                    end = newReplaceEnd + (r.end - oldReplaceEnd)
                )
            }
            if (isPureDeletion && !hasExplicitAnchorInEdit &&
                r.start <= oldReplaceStart && r.end >= oldReplaceEnd &&
                newReplaceStart in 0..newText.length
            ) {
                result += r.copy(start = newReplaceStart, end = newReplaceStart)
            }
        }
        return mergeRanges(result)
    }

    /**
     * Precise realignment for a KNOWN edit: [removedLen] characters at
     * [at] were replaced by [insertedLen] new characters. Unlike
     * [shiftOnTextChange] this does not diff the texts, so it is safe
     * for programmatic edits (checklist prefix, quote prefix) where the
     * inserted text can look like its neighbours.
     *
     * Pure insertion: a range that starts exactly at [at] is pushed
     * right, so the inserted characters are NOT styled.
     */
    fun shiftOnEdit(
        ranges: List<StyleRange>,
        at: Int,
        removedLen: Int,
        insertedLen: Int
    ): List<StyleRange> {
        if (ranges.isEmpty()) return ranges
        val removedEnd = at + removedLen
        val delta = insertedLen - removedLen
        fun map(p: Int, isStart: Boolean): Int = when {
            p < at -> p
            removedLen == 0 && p == at -> if (isStart) p + delta else p
            p >= removedEnd -> p + delta
            else -> at // inside the removed region
        }
        val out = mutableListOf<StyleRange>()
        for (r in ranges) {
            val isAnchor = r.start == r.end
            val ns = map(r.start, isStart = true)
            val ne = if (isAnchor) ns else map(r.end, isStart = false)
            if (ns < 0 || ne < ns) continue
            if (!isAnchor && ns == ne) continue
            out += r.copy(start = ns, end = ne)
        }
        return mergeRanges(out)
    }

    /**
     * Drop anchors (start == end). Anchors are in-memory "active style"
     * markers that should not be persisted.
     */
    fun dropAnchors(ranges: List<StyleRange>): List<StyleRange> =
        ranges.filterNot { it.start == it.end }

    /* ---------------- Range merging ---------------- */

    /**
     * Merge ranges so adjacent ranges with identical flags combine. Ranges
     * with no styling are dropped. Overlapping ranges with different flags
     * are preserved (the renderer handles per-character union).
     *
     * V5.1.6 — anchors (start == end) are kept as separate entries
     * even when their position is adjacent to a preceding range with the
     * same flags. Without this guard the merge would consume the freshly
     * re-armed anchor emitted by [shiftOnTextChange] and break the
     * "B stays on for as long as I keep typing" UX.
     */
    fun mergeRanges(ranges: List<StyleRange>): List<StyleRange> {
        val styled = ranges.filter { it.isStyled }
        if (styled.isEmpty()) return emptyList()
        val sorted = styled.sortedBy { it.start }
        val merged = mutableListOf<StyleRange>()
        for (r in sorted) {
            val isAnchor = r.start == r.end
            val last = merged.lastOrNull()
            // V5.1.6 — anchors (start == end) are kept as separate
            // entries even when adjacent to a range with identical
            // attributes, otherwise [shiftOnTextChange]'s "re-arm"
            // step collapses and the sticky-typing behaviour breaks.
            if (isAnchor && last != null && last.start == last.end && last.start == r.start) {
                // Deduplicate multiple anchors landing on the exact same cursor offset.
                merged[merged.lastIndex] = r
                continue
            }
            val canMerge = !isAnchor &&
                last != null &&
                last.start < last.end &&
                last.end >= r.start &&
                last.bold == r.bold &&
                last.italic == r.italic &&
                last.underline == r.underline &&
                last.strikethrough == r.strikethrough &&
                last.colorIndex == r.colorIndex &&
                last.fontSizeSp == r.fontSizeSp
            if (canMerge) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, r.end))
            } else {
                merged += r
            }
        }
        return merged
    }

    /** V5.1.6 — true if the receiver is an anchor (start == end). */
    private val StyleRange.isAnchorEquivalent: Boolean
        get() = start == end

    // Reference kept for clarity; not actually invoked anywhere right
    // now since [mergeRanges] only needs to know whether `r` is an
    // anchor (which it checks inline with `r.start == r.end`).

    /* ---------------- Private helpers ---------------- */

    private fun remapPos(pos: Int, oldStart: Int, oldEnd: Int, delta: Int): Int =
        when {
            pos <= oldStart -> pos
            pos >= oldEnd -> pos + delta
            else -> oldStart + (pos - oldStart)
        }
}