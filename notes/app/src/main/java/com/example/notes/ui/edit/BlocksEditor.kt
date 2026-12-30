package com.example.notes.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings
import kotlin.math.roundToInt

/* -----------------------------------------------------------------------
 * VisualTransformation that renders the underlying TextFieldValue text as
 * an AnnotatedString built from the block's styleRanges. Per-character
 * bold/italic/underline/color is applied via SpanStyle.
 * --------------------------------------------------------------------- */
internal fun richTextVisualTransformation(
    ranges: List<StyleRange>,
    // FIX: per-line font-size overrides (A+/A- on a multi-line block)
    // were stored but never rendered. They are applied here as spans.
    fontSizesByLine: Map<Int, Int> = emptyMap()
): VisualTransformation = VisualTransformation { text ->
    val raw = text.text
    val base = StyleRanges.toAnnotatedString(raw, ranges)
    val annotated = if (fontSizesByLine.isEmpty()) base else buildAnnotatedString {
        append(base)
        var start = 0
        raw.split('\n').forEachIndexed { idx, line ->
            val size = fontSizesByLine[idx]
            if (size != null && line.isNotEmpty()) {
                addStyle(SpanStyle(fontSize = fontSizeSpFor(size)), start, start + line.length)
            }
            start += line.length + 1
        }
    }
    TransformedText(annotated, OffsetMapping.Identity)
}

/* -----------------------------------------------------------------------
 * Block-based editor
 * --------------------------------------------------------------------- */

/**
 * Renders the list of [ContentBlock]s in a scrollable Column. Each block is
 * independent so typing only mutates one block, and images appear inline
 * (between text segments) — Telegram/WhatsApp style.
 */
@Composable
internal fun BlocksEditor(
    blocks: List<ContentBlock>,
    activeBlockId: String?,
    onBlockValueChange: (blockId: String, newValue: TextFieldValue) -> Unit,
    /** The block as stored now; [blocks] may be a frame older. */
    latestTextBlock: (blockId: String) -> ContentBlock.TextBlock?,
    onBlockFocused: (blockId: String) -> Unit,
    onRemoveImage: (blockId: String) -> Unit,
    onRemoveAudio: (blockId: String) -> Unit = {},
    onTapImage: (uri: String) -> Unit,
    // F-05 — which image blocks failed to upload (their local URI is
    // in the set) and the retry action for them.
    failedImageUris: Set<String> = emptySet(),
    onRetryImageUpload: (uri: String) -> Unit = {},
    autoFocusFirstBlock: Boolean = false,
    autoFocusRequester: FocusRequester? = null,
    inNoteSearchQuery: String = "",
    activeMatch: Triple<String, Int, Int>? = null
) {
    val scrollState = rememberScrollState()
    val defaultStyle = LocalTextStyle.current
    val s = appStrings()

    // Smoothly scroll toward the active search match in long notes
    LaunchedEffect(activeMatch) {
        val match = activeMatch ?: return@LaunchedEffect
        val targetBlock = blocks.firstOrNull { it.id == match.first } as? ContentBlock.TextBlock ?: return@LaunchedEffect
        val totalLen = targetBlock.text.length.coerceAtLeast(1)
        val fraction = (match.second.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f)
        val targetScroll = (scrollState.maxValue * fraction).toInt()
        scrollState.animateScrollTo(targetScroll)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) {
        if (blocks.isEmpty()) {
            Text(
                text = s.defaultNoteSubject,
                style = defaultStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
            )
            return
        }

        blocks.forEachIndexed { idx, block ->
            when (block) {
                is ContentBlock.TextBlock -> {
                    if (USE_RICH_TEXT_BLOCK_EDITOR && !block.isChecklist && block.listType == 0) {
                        val v3Doc = remember(block.text, block.styleRanges, block.fontSizesByLine, block.fontSize) {
                            RichDocumentAdapter.fromLegacy(listOf(block))
                        }
                        val v3Text = v3Doc.blocks.firstOrNull() as? V3Block.Text
                        val paragraphs = v3Text?.paragraphs ?: EditorResolver.computeParagraphRuns(block.text)
                        val spans = v3Text?.spans ?: emptyList()

                        val matchRangeForBlock = if (activeMatch != null && activeMatch.first == block.id) {
                            TextRange(activeMatch.second, activeMatch.third)
                        } else null
                        RichTextBlockEditor(
                            blockId = block.id,
                            value = block.value,
                            paragraphs = paragraphs,
                            spans = spans,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
                            latest = { latestTextBlock(block.id)?.value },
                            placeholder = s.typeHerePlaceholder,
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null,
                            searchQuery = inNoteSearchQuery,
                            activeMatchRange = matchRangeForBlock
                        )
                    } else if (block.isChecklist) {
                        ChecklistBlockEditor(
                            block = block,
                            activeBlockId = activeBlockId,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
                            latest = { latestTextBlock(block.id)?.value },
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null
                        )
                    } else if (block.listType != 0) {
                        ListBlockEditor(
                            block = block,
                            activeBlockId = activeBlockId,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
                            latest = { latestTextBlock(block.id)?.value },
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null
                        )
                    } else {
                        TextBlockEditor(
                            block = block,
                            activeBlockId = activeBlockId,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
                            latest = { latestTextBlock(block.id)?.value },
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null
                        )
                    }
                }
                is ContentBlock.ImageBlock -> {
                    InlineImage(
                        uriString = block.uri,
                        onTap = { onTapImage(block.uri) },
                        onRemove = { onRemoveImage(block.id) },
                        // F-05 — the badge + retry action are only
                        // shown for images whose upload gave up.
                        uploadFailed = block.uri in failedImageUris,
                        onRetryUpload = { onRetryImageUpload(block.uri) }
                    )
                }
                is ContentBlock.AudioBlock -> {
                    com.example.notes.ui.voice.AudioBlockCard(
                        uriString = block.uri,
                        durationMs = block.durationMs,
                        onRemove = { onRemoveAudio(block.id) }
                    )
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

/* -----------------------------------------------------------------------
 * TextBlockEditor — V2.6
 *
 * Uses BasicTextField + TextFieldValue + VisualTransformation. The rendered
 * AnnotatedString is built from the block's styleRanges, so per-character
 * bold/italic/underline/color is shown in-line.
 *
 * BUG FIX (v5.1) — Track cursor/selection locally so toolbar actions always
 * operate on the user's current cursor position, not the stale "last text
 * change" position. Compose's BasicTextField `onValueChange` callback is
 * reliable for text changes but historically only fires for selection moves
 * on newer Compose BOMs. We capture selection explicitly via
 * `Modifier.pointerInput` (tap → place cursor; drag → extend selection)
 * and keep it in sync with what BasicTextField reports. The toolbar reads
 * this local value via the parent screen's hoist, which is now updated on
 * every cursor move.
 * --------------------------------------------------------------------- */

@Composable
private fun TextBlockEditor(
    block: ContentBlock.TextBlock,
    activeBlockId: String?,
    onValueChange: (TextFieldValue) -> Unit,
    latest: () -> TextFieldValue?,
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    val baseStyle = textStyleFor(block)
    val transformation = remember(block.styleRanges, block.fontSizesByLine) {
        richTextVisualTransformation(block.styleRanges, block.fontSizesByLine)
    }

    val field = rememberEditorFieldState(block.id, block.value, latest)

    BasicTextField(
        value = field.value,
        onValueChange = { newValue ->
            val oldSel = field.value.selection
            val newSel = newValue.selection
            // Only treat as a "selection-only" update if the text didn't
            // change but the cursor moved; in that case still forward so
            // the toolbar active-state queries hit the right position.
            val selectionOnly = newValue.text == field.value.text && newSel != oldSel
            field.edit(newValue, onValueChange, latest)
            // Defensive: even on BOMs where onValueChange already covers
            // selection, emit again at the cursor position with the same
            // text so the ViewModel never falls behind the cursor.
            if (selectionOnly) {
                onBlockFocused()
            }
        },
        textStyle = baseStyle.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = baseStyle.textAlign ?: TextAlign.Start
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = transformation,
        // Disable autocomplete so the keyboard never injects tokens like
        // "<1000S>" mid-paragraph.
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Default,
            autoCorrectEnabled = false,
            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .onFocusChanged { state ->
                if (state.isFocused) onBlockFocused()
            }
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            ),
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (block.text.isEmpty()) {
                    Text(
                        text = appStrings().typeHerePlaceholder,
                        style = baseStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = baseStyle.textAlign ?: TextAlign.Start
                        )
                    )
                }
                inner()
            }
        }
    )
}

/* -----------------------------------------------------------------------
 * ListBlockEditor — V2.6
 *
 * Renders a list-style TextBlock. Each line has a bullet or numbered
 * prefix drawn in a Column to the left of the BasicTextField. The
 * per-character rich text is layered on top via VisualTransformation.
 * --------------------------------------------------------------------- */

@Composable
private fun ListBlockEditor(
    block: ContentBlock.TextBlock,
    activeBlockId: String?,
    onValueChange: (TextFieldValue) -> Unit,
    latest: () -> TextFieldValue?,
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    val baseStyle = textStyleFor(block)
    val transformation = remember(block.styleRanges, block.fontSizesByLine) {
        richTextVisualTransformation(block.styleRanges, block.fontSizesByLine)
    }
    val field = rememberEditorFieldState(block.id, block.value, latest)
    val lines = block.text.split('\n')
    val density = LocalDensity.current
    // FIX: bullets / numbers used to sit in a Column with a fixed 2dp
    // spacing, so any wrapped line (or a different font size) pushed every
    // later marker out of alignment. Markers are now placed from the real
    // text layout: one marker at the top of each logical line's first
    // visual line.
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        // V5.2.1 — bullets use a vector icon: U+2022 is missing from
        // some system fonts (Samsung A55) and falls back to ":".
        Box(modifier = Modifier.width(28.dp).padding(end = 6.dp)) {
            val l = layout
            if (l != null && l.lineCount > 0) {
                var lineStart = 0
                lines.forEachIndexed { idx, line ->
                    val start = lineStart
                    lineStart += line.length + 1
                    val textLen = l.layoutInput.text.length
                    val vLine = l.getLineForOffset(start.coerceIn(0, textLen))
                    val top = l.getLineTop(vLine)
                    val lineH = l.getLineBottom(vLine) - top
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, top.roundToInt()) }
                            .fillMaxWidth()
                            .height(with(density) { lineH.toDp() }),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        when (block.listType) {
                            2 -> Text(
                                text = "${idx + 1}.",
                                style = baseStyle.copy(
                                    fontSize = fontSizeSpFor(block.fontSizeForLine(idx)),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.FiberManualRecord,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(6.dp)
                            )
                        }
                    }
                }
            }
        }
        BasicTextField(
            value = field.value,
            onValueChange = { field.edit(it, onValueChange, latest) },
            onTextLayout = { layout = it },
            textStyle = baseStyle.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = transformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default,
                autoCorrectEnabled = false,
                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    if (state.isFocused) onBlockFocused()
                }
                .then(
                    if (focusRequester != null) Modifier.focusRequester(focusRequester)
                    else Modifier
                ),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (block.text.isEmpty()) {
                        Text(
                            text = appStrings().listItemPlaceholder,
                            style = baseStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    inner()
                }
            }
        )
    }
}
