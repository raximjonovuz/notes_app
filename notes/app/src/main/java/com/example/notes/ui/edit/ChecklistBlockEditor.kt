package com.example.notes.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings

/* -----------------------------------------------------------------------
 * ChecklistBlockEditor — V5.1 inline rewrite
 *
 * V2.6 had a confused layout: the visual checklist was a list of *read-only*
 * Text widgets stacked above a hidden BasicTextField where the user had
 * to type raw `- [ ] something` markdown. Users couldn't tap to edit an
 * existing item and a freshly entered line without the `- [ ]` prefix
 * would silently get one prepended, swallowing what they typed.
 *
 * The V5.1 rewrite does what every modern notes app does:
 *   - one Editable row per item (Checkbox + BasicTextField)
 *   - Enter at end of an item appends a fresh empty item below
 *   - Backspace on an empty item removes the row (only when there are
 *     already multiple items — single empty list is preserved as a
 *     drafting target)
 *   - the block.text canonical form is re-derived from the in-memory line
 *     list whenever a row changes, so the on-disk `- [ ] text\n- [x] text`
 *     format stays stable for the parser.
 * --------------------------------------------------------------------- */

private fun serializeItems(items: List<ChecklistItemState>): String =
    items.joinToString("\n") { item ->
        if (item.hasCheckbox) (if (item.done) "- [x] " else "- [ ] ") + item.text
        else item.text
    }

private fun parseItems(text: String, previous: List<ChecklistItemState> = emptyList()): List<ChecklistItemState> {
    val parsed = text.split('\n').mapIndexed { index, line ->
        val p = parseChecklistLine(line)
        ChecklistItemState(
            id = previous.getOrNull(index)?.id ?: java.util.UUID.randomUUID().toString(),
            hasCheckbox = p.hasCheckbox,
            done = p.done,
            text = p.text
        )
    }
    return parsed.ifEmpty {
        listOf(ChecklistItemState(id = java.util.UUID.randomUUID().toString(), hasCheckbox = true, done = false, text = ""))
    }
}

/** Offset (inside the serialized block text) where row [idx]'s own text begins. */
private fun rowTextStart(items: List<ChecklistItemState>, idx: Int): Int {
    var off = 0
    for (i in 0 until idx) off += (if (items[i].hasCheckbox) 6 else 0) + items[i].text.length + 1
    return off + (if (items[idx].hasCheckbox) 6 else 0)
}

/** Slice the block-level style ranges down to one row (row-local offsets). */
private fun rangesForRow(ranges: List<StyleRange>, textStart: Int, textLen: Int): List<StyleRange> {
    val textEnd = textStart + textLen
    val out = ArrayList<StyleRange>()
    for (r in ranges) {
        if (r.start == r.end) {
            if (r.start in textStart..textEnd) out += r.copy(start = r.start - textStart, end = r.start - textStart)
        } else {
            val s = maxOf(r.start, textStart)
            val e = minOf(r.end, textEnd)
            if (e > s) out += r.copy(start = s - textStart, end = e - textStart)
        }
    }
    return out
}

/** Which row should grab focus next, and where its caret goes (-1 = end). */
private data class PendingFocus(val itemId: String, val cursor: Int)

@Composable
internal fun ChecklistBlockEditor(
    block: ContentBlock.TextBlock,
    activeBlockId: String?,
    onValueChange: (TextFieldValue) -> Unit,
    latest: () -> TextFieldValue?,
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    var itemsState by remember(block.id) { mutableStateOf(parseItems(block.text)) }
    var pendingFocus by remember { mutableStateOf<PendingFocus?>(null) }
    var lastSplitTime by remember { mutableStateOf(0L) }

    // Toolbar (toggleChecklist) or undo/redo changed block.text from outside -> re-parse.
    LaunchedEffect(block.text) {
        // block.text may be older than what was just typed, see rememberEditorFieldState.
        val stored = latest()?.text ?: block.text
        if (serializeItems(itemsState) != stored) {
            itemsState = parseItems(stored, previous = itemsState)
        }
    }

    // FIX: the caret used to be reported as TextRange(0) after every
    // edit and per-row cursor moves never reached the ViewModel, so every
    // toolbar action (checklist toggle, A+/A-, B/I/U/colour) operated on
    // line 0 / offset 0. Now the real caret, translated into an offset in
    // the serialized block text, is sent with every update.
    fun commitUpdate(
        updated: List<ChecklistItemState>,
        selection: TextRange,
        composing: Boolean = false
    ) {
        itemsState = updated
        val text = serializeItems(updated)
        val sel = TextRange(selection.start.coerceIn(0, text.length), selection.end.coerceIn(0, text.length))
        onValueChange(
            TextFieldValue(
                text = text,
                selection = sel,
                // A non-null composition tells the ViewModel the IME is
                // mid-word, so it doesn't push an undo snapshot per key.
                composition = if (composing) TextRange(sel.min, sel.max) else null
            )
        )
    }

    fun rowSelection(items: List<ChecklistItemState>, idx: Int, local: TextRange): TextRange {
        val start = rowTextStart(items, idx)
        val len = items[idx].text.length
        return TextRange(start + local.start.coerceIn(0, len), start + local.end.coerceIn(0, len))
    }

    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        itemsState.forEachIndexed { lineIdx, item ->
            key(item.id) {
                val isLast = lineIdx == itemsState.lastIndex
                val isOnly = itemsState.size == 1
                // Per-line font size is rendered here too (block default + override).
                val rowStyle = textStyleFor(block).copy(
                    fontSize = fontSizeSpFor(block.fontSizeForLine(lineIdx))
                )
                val rowRanges = rangesForRow(
                    block.styleRanges,
                    rowTextStart(itemsState, lineIdx),
                    item.text.length
                )
                ChecklistLineRow(
                    item = item,
                    latestText = { itemsState.firstOrNull { it.id == item.id }?.text },
                    isOnlyLine = isOnly,
                    isLastLine = isLast,
                    baseStyle = rowStyle,
                    rowRanges = rowRanges,
                    shouldFocus = pendingFocus?.itemId == item.id,
                    focusCursor = pendingFocus?.cursor ?: -1,
                    onFocusConsumed = { if (pendingFocus?.itemId == item.id) pendingFocus = null },
                    onCheckedChange = {
                        val working = itemsState.toMutableList()
                        if (lineIdx in working.indices) {
                            working[lineIdx] = working[lineIdx].copy(done = !working[lineIdx].done)
                            // "- [ ] " and "- [x] " have the same length -> caret offsets stay valid.
                            commitUpdate(working, block.selection)
                        }
                    },
                    onTextChange = { newText, localSel, composing ->
                        val working = itemsState.toMutableList()
                        if (lineIdx in working.indices) {
                            working[lineIdx] = working[lineIdx].copy(text = newText)
                            commitUpdate(working, rowSelection(working, lineIdx, localSel), composing)
                        }
                    },
                    onSelectionChange = { localSel ->
                        if (lineIdx in itemsState.indices) {
                            commitUpdate(itemsState, rowSelection(itemsState, lineIdx, localSel))
                        }
                    },
                    // Enter / paste: split this row at the caret.
                    onSplitAndAddLine = { beforeNewline, afterNewline ->
                        val now = System.currentTimeMillis()
                        if (now - lastSplitTime < 300L) {
                            return@ChecklistLineRow
                        }
                        lastSplitTime = now
                        val working = itemsState.toMutableList()
                        if (lineIdx in working.indices) {
                            val hasBox = working[lineIdx].hasCheckbox
                            working[lineIdx] = working[lineIdx].copy(text = beforeNewline)
                            val pieces = afterNewline.split('\n')
                            var firstNewId = ""
                            var lastNewId = ""
                            pieces.forEachIndexed { i, piece ->
                                val newId = java.util.UUID.randomUUID().toString()
                                if (i == 0) firstNewId = newId
                                lastNewId = newId
                                working.add(
                                    lineIdx + 1 + i,
                                    ChecklistItemState(id = newId, hasCheckbox = hasBox, done = false, text = piece)
                                )
                            }
                            // Typed Enter -> caret at the START of the moved text.
                            // Multi-line paste -> caret at the end of the last pasted row.
                            val single = pieces.size == 1
                            val targetId = if (single) firstNewId else lastNewId
                            val targetIdx = lineIdx + (if (single) 1 else pieces.size)
                            val targetLocal = if (single) 0 else working[targetIdx].text.length
                            val caret = rowTextStart(working, targetIdx) + targetLocal
                            commitUpdate(working, TextRange(caret))
                            pendingFocus = PendingFocus(targetId, if (single) 0 else -1)
                        }
                    },
                    // Backspace at the very start of a row: merge it into the previous row.
                    // (Also covers the old "Backspace on an empty row removes it".)
                    onBackspaceAtStart = {
                        if (lineIdx > 0) {
                            val working = itemsState.toMutableList()
                            val prev = working[lineIdx - 1]
                            working[lineIdx - 1] = prev.copy(text = prev.text + working[lineIdx].text)
                            working.removeAt(lineIdx)
                            val caret = rowTextStart(working, lineIdx - 1) + prev.text.length
                            commitUpdate(working, TextRange(caret))
                            pendingFocus = PendingFocus(prev.id, prev.text.length)
                            true
                        } else false
                    },
                    onFocused = onBlockFocused,
                    initialFocusRequester = if (lineIdx == 0) focusRequester else null
                )
            }
        }
    }
}

@Composable
private fun ChecklistLineRow(
    item: ChecklistItemState,
    latestText: () -> String?,
    isOnlyLine: Boolean,
    isLastLine: Boolean,
    baseStyle: TextStyle,
    rowRanges: List<StyleRange>,
    shouldFocus: Boolean,
    focusCursor: Int,
    onFocusConsumed: () -> Unit,
    onCheckedChange: () -> Unit,
    onTextChange: (text: String, selection: TextRange, composing: Boolean) -> Unit,
    onSelectionChange: (TextRange) -> Unit,
    onSplitAndAddLine: (before: String, after: String) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    onFocused: () -> Unit,
    initialFocusRequester: FocusRequester?
) {
    val rowFocusRequester = initialFocusRequester ?: remember { FocusRequester() }

    var localValue by remember {
        mutableStateOf(TextFieldValue(item.text, selection = TextRange(item.text.length)))
    }

    LaunchedEffect(shouldFocus) {
        if (shouldFocus) {
            if (focusCursor >= 0) {
                val c = focusCursor.coerceAtMost(localValue.text.length)
                localValue = localValue.copy(selection = TextRange(c))
            } else {
                localValue = localValue.copy(selection = TextRange(localValue.text.length))
            }
            runCatching { rowFocusRequester.requestFocus() }
            onFocusConsumed()
        }
    }

    // Text changed from outside (undo/redo, toolbar) -> keep the caret if possible.
    LaunchedEffect(item.text) {
        val stored = latestText() ?: item.text
        if (localValue.text != stored) {
            val cursor = localValue.selection.start.coerceAtMost(stored.length)
            localValue = TextFieldValue(text = stored, selection = TextRange(cursor))
        }
    }

    val transformation = remember(rowRanges) { richTextVisualTransformation(rowRanges) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.hasCheckbox) {
            IconButton(onClick = onCheckedChange, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = if (item.done) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (item.done) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }

        BasicTextField(
            value = localValue,
            onValueChange = { newValue ->
                val raw = newValue.text
                if (raw.contains('\n')) {
                    val nl = raw.indexOf('\n')
                    // Split at the first newline; everything after it moves down.
                    val before = raw.substring(0, nl)
                    val after = raw.substring(nl + 1)
                    localValue = TextFieldValue(text = before, selection = TextRange(before.length))
                    onSplitAndAddLine(before, after)
                    return@BasicTextField
                }
                val textChanged = raw != localValue.text
                localValue = newValue
                if (textChanged) {
                    onTextChange(raw, newValue.selection, newValue.composition != null)
                } else {
                    onSelectionChange(newValue.selection)
                }
            },
            textStyle = baseStyle.copy(
                textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = transformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default,
                autoCorrectEnabled = false,
                capitalization = KeyboardCapitalization.Sentences
            ),
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 4.dp)
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        onFocused()
                        // Tell the ViewModel which row/caret is active so the
                        // toolbar acts on this line, not on line 0.
                        onSelectionChange(localValue.selection)
                    }
                }
                .focusRequester(rowFocusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.Backspace &&
                        localValue.selection.collapsed &&
                        localValue.selection.start == 0
                    ) {
                        onBackspaceAtStart()
                    } else if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        val caret = localValue.selection.start.coerceIn(0, localValue.text.length)
                        val text = localValue.text
                        val before = text.substring(0, caret)
                        val after = text.substring(caret)
                        localValue = TextFieldValue(text = before, selection = TextRange(before.length))
                        onSplitAndAddLine(before, after)
                        true
                    } else false
                },
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (item.text.isEmpty()) {
                        val s = appStrings()
                        val placeholder = when {
                            isOnlyLine && item.hasCheckbox -> s.checklistItemPlaceholder
                            isOnlyLine && !item.hasCheckbox -> s.enterTextPlaceholder
                            isLastLine && item.hasCheckbox -> s.checklistItemPlaceholder
                            else -> null
                        }
                        if (placeholder != null) {
                            Text(
                                text = placeholder,
                                style = baseStyle.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                    inner()
                }
            }
        )
    }
}

private data class ChecklistItemState(
    val id: String = java.util.UUID.randomUUID().toString(),
    val hasCheckbox: Boolean,
    val done: Boolean,
    val text: String
)

internal data class ChecklistLine(val hasCheckbox: Boolean, val done: Boolean, val text: String)

internal fun parseChecklistLine(line: String): ChecklistLine {
    val res = RichDocumentAdapter.parseChecklistLine(line)
    return ChecklistLine(hasCheckbox = res.hasCheckbox, done = res.checked, text = res.cleanText)
}
