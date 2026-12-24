package com.example.notes.ui.edit

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.noteCardColor
import com.example.notes.ui.theme.noteCardOnColor
import com.example.notes.ui.theme.notesHeaderBackground
import com.example.notes.ui.theme.notesPageBackground
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun persistReadPermission(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    } catch (_: SecurityException) {
        // Not all providers support persistable permissions; ignore.
    }
}

/**
 * V4.4 — fire a system share intent with the note's title as the subject
 * and the plain text content as the body. We strip the V2.6 rich-text
 * header (`<s|a|l|k>S<ranges>`) so the recipient sees the actual text.
 */
private fun shareNote(context: Context, title: String, content: String) {
    val s = LanguageManager.currentStrings(context)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { s.defaultNoteSubject })
        putExtra(Intent.EXTRA_TEXT, content)
    }
    val chooser = Intent.createChooser(intent, s.shareNoteChooser)
    chooser.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    context.startActivity(chooser)
}

/* -----------------------------------------------------------------------
 * VisualTransformation that renders the underlying TextFieldValue text as
 * an AnnotatedString built from the block's styleRanges. Per-character
 * bold/italic/underline/color is applied via SpanStyle.
 * --------------------------------------------------------------------- */
private fun richTextVisualTransformation(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditScreen(
    noteId: Long?,
    viewModel: NoteEditViewModel,
    startAsChecklist: Boolean = false,
    initialImageUri: String? = null,
    initialAudioPath: String? = null,
    initialAudioDurationMs: Long = 0L,
    initialVoiceText: String? = null,
    onRequireSignIn: () -> Unit = {},
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    // F-05 — the set of image blocks whose upload gave up. Drives
    // the "Rasm yuklanmadi" badge + the retry action.
    val failedImageUris by viewModel.failedImageUris.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val askForNotifications = com.example.notes.ui.components.rememberNotificationRequest()
    val context = LocalContext.current
    val s = appStrings()
    val firstBlockFocusRequester = remember { FocusRequester() }
    var menuExpanded by remember { mutableStateOf(false) }
    var bgColorPickerVisible by remember { mutableStateOf(false) }
    var textColorPickerVisible by remember { mutableStateOf(false) }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var noteDetailsVisible by remember { mutableStateOf(false) }
    var insertFormatVisible by remember { mutableStateOf(false) }
    var reminderSheetVisible by remember { mutableStateOf(false) }
    var voiceSheetVisible by remember { mutableStateOf(false) }
    var inNoteSearchActive by remember { mutableStateOf(false) }
    var inNoteSearchQuery by remember { mutableStateOf("") }
    var inNoteMatchIndex by remember { mutableIntStateOf(0) }
    val inNoteSearchFocusRequester = remember { FocusRequester() }

    val inNoteMatches = remember(state.blocks, inNoteSearchActive, inNoteSearchQuery) {
        val q = inNoteSearchQuery.trim()
        if (!inNoteSearchActive || q.isEmpty()) emptyList()
        else buildList {
            for (block in state.blocks) {
                if (block is ContentBlock.TextBlock && block.text.isNotEmpty()) {
                    var idx = 0
                    while (idx < block.text.length) {
                        val found = block.text.indexOf(q, startIndex = idx, ignoreCase = true)
                        if (found < 0) break
                        val end = (found + q.length).coerceAtMost(block.text.length)
                        add(Triple(block.id, found, end))
                        idx = end
                    }
                }
            }
        }
    }
    LaunchedEffect(inNoteSearchActive) {
        if (inNoteSearchActive) {
            runCatching { inNoteSearchFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(inNoteMatches.size) {
        if (inNoteMatches.isEmpty()) inNoteMatchIndex = 0
        else if (inNoteMatchIndex >= inNoteMatches.size) inNoteMatchIndex = 0
    }

    DisposableEffect(Unit) {
        onDispose {
            com.example.notes.ui.voice.AudioPlayerManager.stop()
        }
    }

    // For a brand new note, seed an empty TextBlock so the content editor
    // has a target for the user to type into. Auto-focus the first block.
    LaunchedEffect(noteId) {
        viewModel.loadNote(noteId)
        if ((noteId == null || noteId == 0L) &&
            state.blocks.isEmpty()
        ) {
            if (!initialImageUri.isNullOrBlank()) {
                viewModel.addImageUri(initialImageUri)
            }
            if (!initialAudioPath.isNullOrBlank()) {
                viewModel.addAudioRecording(initialAudioPath, initialAudioDurationMs)
            } else if (!initialVoiceText.isNullOrBlank()) {
                viewModel.insertTranscribedText(initialVoiceText)
            }
            viewModel.addEmptyTextBlockAtEnd()
            if (startAsChecklist) {
                viewModel.toggleChecklist()
            }
            delay(80)
            try {
                firstBlockFocusRequester.requestFocus()
            } catch (_: Exception) {
                // Focus may fail if the block isn't yet attached; ignore.
            }
        }
    }

    // V5.0.2 — auto-save means the user is *always* saving. A "Saved"
// snackbar flashing on every keystroke (Folio-style) is just noise,
// so we only surface failures. V4.2 used a visible Save button +
// snackbar; that model would still apply if you wanted manual control
// — flip [showSavedToast] in NoteEditViewModel.
    // The save button appears once the text has changed (an autosave has
    // run) and hides again after the user taps it.
    var showSaveButton by remember { mutableStateOf(false) }
    LaunchedEffect(saveStatus) {
        when (val s = saveStatus) {
            is SaveStatus.Saved -> {
                showSaveButton = true
                // V5.1.5 — keep the "Saved" tick visible for ~1.2s so the
                // user can see something happened, then drop to Idle.
                kotlinx.coroutines.delay(1200L)
                viewModel.consumeSaveStatus()
            }
            is SaveStatus.Failed -> {
                snackbarHostState.showSnackbar(
                    message = LanguageManager.currentStrings(context).saveFailedMessage(s.message),
                    duration = androidx.compose.material3.SnackbarDuration.Long,
                    withDismissAction = true
                )
                viewModel.consumeSaveStatus()
            }
            else -> Unit
        }
    }

    // V5.1 — wire up the ViewModel's transient-message channel so toolbar
    // actions that silently fail (e.g. user tapped Bold before focusing a
    // block) surface a Snackbar instead of just logging a warning. The
    // [collectAsStateWithLifecycle] wrapper isn't right for a SharedFlow
    // (we don't want a re-emission on every recomposition), so we use a
    // plain LaunchedEffect over the flow.
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.transientMessage.collect { msg ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = androidx.compose.material3.SnackbarDuration.Short
                )
            }
        }
    }

    val cardBg = noteCardColor(state.backgroundColor)
    val isDirty = state.isDirty
    val headerBg = notesHeaderBackground()

    // Active block = the one with IME focus. The toolbar queries its
    // selection-aware state from this block.
    val activeBlock = state.activeBlock
    // V5.2.3 — toolbar reads the EFFECTIVE value for the line that
    // contains the caret so it reflects per-line overrides (e.g. a
    // single bullet within an otherwise plain block).
    val activeLineIdx = activeBlock?.let { ab ->
        if (ab is ContentBlock.TextBlock) {
            val cursor = ab.selection.start.coerceIn(0, ab.text.length)
            var idx = 0
            for (i in 0 until cursor) if (ab.text[i] == '\n') idx++
            idx
        } else 0
    } ?: 0
    val activeFontSizeSp = activeBlock?.let { viewModel.effectiveFontSizeSp(it) } ?: 16
    val activeTextAlign = activeBlock?.textAlign ?: 0
    val activeListType = when (val ab = activeBlock) {
        is ContentBlock.TextBlock ->
            ab.listTypesByLine[activeLineIdx] ?: ab.listType
        else -> 0
    }
    val activeIsChecklist = when (val ab = activeBlock) {
        is ContentBlock.TextBlock -> {
            val lines = ab.text.split('\n')
            val line = lines.getOrNull(activeLineIdx) ?: ""
            RichDocumentAdapter.parseChecklistLine(line).hasCheckbox
        }
        else -> false
    }

    // Per-attribute "fully styled" flags (only meaningful with a non-collapsed
    // selection). The activeBlockId is in scope so recomposition is fine.
    val activeRanges = activeBlock?.styleRanges.orEmpty()
    val activeTextLength = activeBlock?.text?.length ?: 0
    val activeSelection = activeBlock?.selection ?: TextFieldValue().selection

    /**
     * V5.1.3 — return the [StyleAttributeState] that's actually live at
     * the caret position. Two sources contribute:
     *   - regular spans that *cover* the caret (range.start <= pos <
     *     range.end), and
     *   - the **pending anchor** sitting *at* the caret
     *     (range.start == range.end == pos) — this is what the
     *     V5.1.3 "type-mode" toggle relies on; without it the B/I/U/S
     *     buttons would read OFF between pressing the button and the
     *     user typing the next character.
     *
     * Collapsed selection → read at the caret. Otherwise [isFullyStyled]
     * is the right query.
     */
    fun attributeAtCaret(
        ranges: List<StyleRange>,
        pos: Int,
        attribute: StyleAttribute
    ): Boolean {
        val stateAtCaret = StyleRanges.attributeAt(ranges, pos)
        return when (attribute) {
            StyleAttribute.BOLD -> stateAtCaret.bold
            StyleAttribute.ITALIC -> stateAtCaret.italic
            StyleAttribute.UNDERLINE -> stateAtCaret.underline
            StyleAttribute.STRIKETHROUGH -> stateAtCaret.strikethrough
            StyleAttribute.COLOR -> stateAtCaret.colorIndex != 0
        }
    }

    val isBoldActive = activeRanges.let {
        if (activeSelection.collapsed) {
            attributeAtCaret(it, activeSelection.start, StyleAttribute.BOLD)
        } else {
            StyleRanges.isFullyStyled(it, activeSelection, activeTextLength, StyleAttribute.BOLD)
        }
    }
    val isItalicActive = activeRanges.let {
        if (activeSelection.collapsed)
            attributeAtCaret(it, activeSelection.start, StyleAttribute.ITALIC)
        else
            StyleRanges.isFullyStyled(it, activeSelection, activeTextLength, StyleAttribute.ITALIC)
    }
    val isUnderlineActive = activeRanges.let {
        if (activeSelection.collapsed)
            attributeAtCaret(it, activeSelection.start, StyleAttribute.UNDERLINE)
        else
            StyleRanges.isFullyStyled(it, activeSelection, activeTextLength, StyleAttribute.UNDERLINE)
    }
    // V5.0 — strike-through toggle visibility.
    val isStrikethroughActive = activeRanges.let {
        if (activeSelection.collapsed)
            attributeAtCaret(it, activeSelection.start, StyleAttribute.STRIKETHROUGH)
        else
            StyleRanges.isFullyStyled(it, activeSelection, activeTextLength, StyleAttribute.STRIKETHROUGH)
    }
    val activeTextColor = activeRanges.let {
        if (activeSelection.collapsed) {
            StyleRanges.attributeAt(it, activeSelection.start).colorIndex
        } else {
            // Show the color of the first styled character in the range.
            (activeSelection.min until activeSelection.max).firstNotNullOfOrNull { pos ->
                val c = StyleRanges.attributeAt(it, pos).colorIndex
                if (c != 0) c else null
            } ?: 0
        }
    }

    // Image picker launcher.
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            // V5.2.1 — pass the transient content:// URI straight to the
            // ViewModel; it copies the bytes into filesDir so the image
            // survives the URI grant expiring.
            viewModel.addImageUri(uri.toString())
        }
    }

    fullScreenImageUri?.let { uriString ->
        FullScreenImageViewer(
            uriString = uriString,
            onClose = { fullScreenImageUri = null }
        )
        return
    }

    // V4.4 — confirm before hard-deleting from the editor's overflow menu.
    if (showDeleteConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(s.deleteNoteConfirmTitle) },
            text = { Text(s.deleteNoteConfirmBody) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.moveToTrash()
                    onBack()
                }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(s.cancel)
                }
            }
        )
    }

    BackHandler {
        viewModel.saveNow()
        viewModel.flushPendingPush()
        onBack()
    }

    val onColor = noteCardOnColor(state.backgroundColor)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = cardBg,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveNow()
                        viewModel.flushPendingPush()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = onColor
                        )
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        if (showSaveButton) {
                            val savedText = LanguageManager.currentStrings(context).noteSavedMessage
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.saveNow()
                                        showSaveButton = false
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                message = savedText,
                                                duration = androidx.compose.material3.SnackbarDuration.Short
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = savedText,
                                    tint = onColor.copy(alpha = 0.8f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        val pinScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (state.isPinned) 1.15f else 1.0f,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                            ),
                            label = "pinBounce"
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (state.isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                    else Color.Transparent
                                )
                                .clickable { viewModel.togglePinned() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (state.isPinned) "Unpin" else "Pin",
                                tint = if (state.isPinned) MaterialTheme.colorScheme.primary else onColor.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = pinScale
                                        scaleY = pinScale
                                    }
                            )
                        }

                        val starScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (state.isFavorite) 1.18f else 1.0f,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                            ),
                            label = "starBounce"
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (state.isFavorite) Color(0xFFF4B400).copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .clickable { viewModel.toggleFavorite() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "Favorite",
                                tint = if (state.isFavorite) Color(0xFFF4B400) else onColor.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = starScale
                                        scaleY = starScale
                                    }
                            )
                        }

                        val reminderAt = state.reminderAt
                        val hasReminder = reminderAt != null
                        val isOverdue = reminderAt != null && reminderAt < System.currentTimeMillis()
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isOverdue -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                        hasReminder -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { reminderSheetVisible = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasReminder) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
                                contentDescription = "Eslatma",
                                tint = when {
                                    isOverdue -> MaterialTheme.colorScheme.error
                                    hasReminder -> MaterialTheme.colorScheme.primary
                                    else -> onColor.copy(alpha = 0.8f)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = canUndo) { viewModel.undo() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) onColor else onColor.copy(alpha = 0.25f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = canRedo) { viewModel.redo() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) onColor else onColor.copy(alpha = 0.25f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { menuExpanded = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = onColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            shadowElevation = 8.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Qayd ichida qidirish",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    inNoteSearchActive = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = s.noteDetailsMenu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    noteDetailsVisible = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = s.share,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    shareNote(context, state.title, state.content)
                                }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = s.delete,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cardBg,
                    titleContentColor = onColor,
                    actionIconContentColor = onColor,
                    navigationIconContentColor = onColor
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(cardBg)
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .imePadding()
        ) {
            if (inNoteSearchActive) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        BasicTextField(
                            value = inNoteSearchQuery,
                            onValueChange = {
                                inNoteSearchQuery = it
                                inNoteMatchIndex = 0
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(inNoteSearchFocusRequester),
                            decorationBox = { inner ->
                                Box {
                                    if (inNoteSearchQuery.isEmpty()) {
                                        Text(
                                            text = "Qayd ichida qidirish...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                        if (inNoteSearchQuery.isNotBlank()) {
                            val total = inNoteMatches.size
                            val currentDisp = if (total == 0) 0 else (inNoteMatchIndex + 1)
                            Text(
                                text = "$currentDisp / $total",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (total == 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (inNoteMatches.isNotEmpty()) {
                                    inNoteMatchIndex = if (inNoteMatchIndex <= 0) inNoteMatches.lastIndex else inNoteMatchIndex - 1
                                }
                            },
                            enabled = inNoteMatches.isNotEmpty(),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Oldingi",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (inNoteMatches.isNotEmpty()) {
                                    inNoteMatchIndex = (inNoteMatchIndex + 1) % inNoteMatches.size
                                }
                            },
                            enabled = inNoteMatches.isNotEmpty(),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Keyingi",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                inNoteSearchActive = false
                                inNoteSearchQuery = ""
                                inNoteMatchIndex = 0
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Yopish",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            BasicTextField(
                value = TextFieldValue(
                    text = state.title,
                    selection = state.titleSelection
                ),
                onValueChange = viewModel::onTitleChange,
                singleLine = false,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = onColor
                ),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 8.dp),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (state.title.isEmpty()) {
                            Text(
                                text = s.titlePlaceholder,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = onColor.copy(alpha = 0.45f)
                            )
                        }
                        inner()
                    }
                }
            )

            val activeReminderAt = state.reminderAt
            if (activeReminderAt != null) {
                val isOverdue = activeReminderAt < System.currentTimeMillis()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isOverdue) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    },
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .clickable { reminderSheetVisible = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (state.reminderAlertMode == com.example.notes.alarm.NoteAlarmScheduler.ALERT_ALARM) {
                                androidx.compose.material.icons.Icons.Filled.Alarm
                            } else {
                                androidx.compose.material.icons.Icons.Filled.NotificationsActive
                            },
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (isOverdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                        Text(
                            text = com.example.notes.ui.components.formatReminderLabel(activeReminderAt),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOverdue) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val currentActiveMatch = inNoteMatches.getOrNull(inNoteMatchIndex)
                BlocksEditor(
                    blocks = state.blocks,
                    activeBlockId = state.activeBlockId,
                    onBlockValueChange = viewModel::onBlockValueChange,
                    onBlockFocused = viewModel::onBlockFocused,
                    onRemoveImage = { blockId -> viewModel.removeImageBlock(blockId) },
                    onRemoveAudio = { blockId -> viewModel.removeAudioBlock(blockId) },
                    onTapImage = { uri -> fullScreenImageUri = uri },
                    failedImageUris = failedImageUris,
                    onRetryImageUpload = { uri -> viewModel.retryImageUpload(uri) },
                    autoFocusFirstBlock = !inNoteSearchActive,
                    autoFocusRequester = firstBlockFocusRequester,
                    inNoteSearchQuery = if (inNoteSearchActive) inNoteSearchQuery else "",
                    activeMatch = currentActiveMatch
                )
            }

            Spacer(Modifier.height(4.dp))

            // V6: the formatting toolbar stays docked above the keyboard
            // (the screen Column has `imePadding()`, so the toolbar —
            // which is the last child — rises with the IME).
            EditorToolbar(
                activeFontSizeSp = activeFontSizeSp,
                isBoldActive = isBoldActive,
                isItalicActive = isItalicActive,
                isUnderlineActive = isUnderlineActive,
                isStrikethroughActive = isStrikethroughActive,
                activeTextColorIndex = activeTextColor,
                isChecklistActive = activeIsChecklist,
                onToggleChecklist = viewModel::toggleChecklist,
                onAddImage = { imagePickerLauncher.launch("image/*") },
                onVoiceInput = { voiceSheetVisible = true },
                onBackgroundColorClick = { bgColorPickerVisible = true },
                onBoldClick = viewModel::toggleBold,
                onItalicClick = viewModel::toggleItalic,
                onUnderlineClick = viewModel::toggleUnderline,
                onStrikethroughClick = viewModel::toggleStrikethrough,
                onDecreaseSizeClick = viewModel::decreaseTextSize,
                onIncreaseSizeClick = viewModel::increaseTextSize,
                onSelectFontSizeSp = viewModel::setTextSizeSp,
                onShowTextColorPicker = { textColorPickerVisible = true }
            )
        }
    }

    if (reminderSheetVisible) {
        com.example.notes.ui.components.ReminderPickerSheet(
            initialReminderAt = state.reminderAt,
            initialRepeat = state.reminderRepeat,
            initialAlertMode = state.reminderAlertMode,
            onDismiss = { reminderSheetVisible = false },
            onSave = { reminderAt, repeat, alertMode ->
                reminderSheetVisible = false
                viewModel.setReminder(context, reminderAt, repeat, alertMode)
                askForNotifications()
            },
            onRemove = {
                reminderSheetVisible = false
                viewModel.clearReminder(context)
            }
        )
    }

    if (voiceSheetVisible) {
        com.example.notes.ui.voice.VoiceInputBottomSheet(
            onDismiss = { voiceSheetVisible = false },
            onAudioSaved = { filePath, durationMs ->
                viewModel.addAudioRecording(filePath, durationMs)
            },
            onAiTextReady = { text ->
                viewModel.insertTranscribedText(text)
            },
            onSignInClick = onRequireSignIn
        )
    }

    if (noteDetailsVisible) {
        NoteDetailsBottomSheet(
            state = state,
            onTogglePin = { viewModel.togglePinned() },
            onToggleFavorite = { viewModel.toggleFavorite() },
            onEditReminder = {
                noteDetailsVisible = false
                reminderSheetVisible = true
            },
            onMoveToTrash = {
                noteDetailsVisible = false
                viewModel.moveToTrash()
                onBack()
            },
            onDismiss = { noteDetailsVisible = false }
        )
    }

    if (insertFormatVisible) {
        InsertFormatBottomSheet(
            onHeading = { viewModel.insertHeading(1) },
            onTitle = { viewModel.insertHeading(2) },
            onSubtitle = { viewModel.insertHeading(3) },
            onChecklist = { viewModel.toggleChecklist() },
            onBulletList = { viewModel.setListType(1) },
            onNumberedList = { viewModel.setListType(2) },
            onCodeBlock = { viewModel.insertCodeBlock() },
            onQuote = { viewModel.insertQuote() },
            onDivider = { viewModel.insertDivider() },
            onImage = { imagePickerLauncher.launch("image/*") },
            onLink = { viewModel.insertLink("link", "https://") },
            onDismiss = { insertFormatVisible = false }
        )
    }

    // ----- V6: color pickers live in bottom sheets, not dropdowns -----
    // Both sheets are hosted above the rest of the UI so they share the
    // same blur/scrim behaviour; they only mount while the user is
    // choosing a color, so the active block's lifecycle is unaffected.
    if (bgColorPickerVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { bgColorPickerVisible = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            ColorPickerSheet(
                title = s.noteColorTitle,
                swatches = listOf(
                    s.colorDefault to noteCardColor(0),
                    s.colorYellow to noteCardColor(1),
                    s.colorBlue to noteCardColor(2),
                    s.colorPink to noteCardColor(3),
                    s.colorGreen to noteCardColor(4),
                    s.colorOrange to noteCardColor(5),
                    s.colorPurple to noteCardColor(6),
                    s.colorRed to noteCardColor(7),
                    s.colorTeal to noteCardColor(8),
                    s.colorClay to noteCardColor(9)
                ),
                currentIndex = state.backgroundColor,
                onSelect = { index ->
                    viewModel.setBackgroundColorIndex(index)
                    bgColorPickerVisible = false
                }
            )
        }
    }

    if (textColorPickerVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { textColorPickerVisible = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            ColorPickerSheet(
                title = s.textColorTitle,
                swatches = listOf(
                    s.colorAuto to MaterialTheme.colorScheme.onSurface,
                    s.colorRed to textColorFor(1),
                    s.colorGreen to textColorFor(2),
                    s.colorBlue to textColorFor(3),
                    s.colorPurple to textColorFor(4),
                    s.colorOrange to textColorFor(5)
                ),
                currentIndex = activeTextColor,
                onSelect = { index ->
                    viewModel.setTextColorIndex(index)
                    textColorPickerVisible = false
                }
            )
        }
    }
}

/* -----------------------------------------------------------------------
 * Toolbar (V4.3.1 — classic 2-row, B/I/U as direct toggles)
 *
 * Compared with V2.6 this exposes the most-used inline formats
 * (Bold/Italic/Underline, Bullets/Numbered/Checklist, Align L/C/R,
 * Text size, Text color, Background, Image) as one-tap toggles instead
 * of three dropdowns. The active state is reflected by the primary-color
 * tint + a soft circle background so the user always knows which formats
 * are currently applied at the cursor.
 * --------------------------------------------------------------------- */

/**
 * V5.1.5 — small spinner / checkmark / warning chip rendered into the
 * top app bar so the user always knows whether their edits have been
 * persisted. Idle = invisible (don't render anything so the bar
 * stays visually clean), Saving = mini spinner, Saved = green tick
 * that auto-fades after 1.5s, Failed = red warning with the error.
 */
@Composable
private fun SaveStatusIndicator(saveStatus: SaveStatus) {
    when (saveStatus) {
        SaveStatus.Idle -> Unit
        SaveStatus.Saving -> {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        is SaveStatus.Saved -> {
            Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = "Saved",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        is SaveStatus.Failed -> {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Save failed: ${saveStatus.message}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorToolbar(
    activeFontSizeSp: Int,
    isBoldActive: Boolean,
    isItalicActive: Boolean,
    isUnderlineActive: Boolean,
    isStrikethroughActive: Boolean,
    activeTextColorIndex: Int,
    isChecklistActive: Boolean = false,
    onToggleChecklist: () -> Unit = {},
    onAddImage: () -> Unit,
    onVoiceInput: () -> Unit = {},
    onBackgroundColorClick: () -> Unit,
    onBoldClick: () -> Unit,
    onItalicClick: () -> Unit,
    onUnderlineClick: () -> Unit,
    onStrikethroughClick: () -> Unit,
    onDecreaseSizeClick: () -> Unit,
    onIncreaseSizeClick: () -> Unit,
    onSelectFontSizeSp: (Int) -> Unit,
    onShowTextColorPicker: () -> Unit
) {
    var fontSizeMenuExpanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingToolbarButton(
                tooltip = "Rasm qo'shish",
                onClick = onAddImage
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = "Rasm qo'shish",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }

            FloatingToolbarButton(
                tooltip = appStrings().voiceToolbarTooltip,
                onClick = onVoiceInput
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = appStrings().voiceToolbarTooltip,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }

            ToolbarDivider()

            // Background / Highlight color button
            FloatingToolbarButton(
                tooltip = "Fon rangi",
                onClick = onBackgroundColorClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatColorFill,
                    contentDescription = "Fon rangi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Text color button: letter 'A' + underline bar colored in the actual chosen color (no blue circle!)
            val chosenTextColor = if (activeTextColorIndex != 0) {
                textColorFor(activeTextColorIndex)
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            FloatingToolbarButton(
                tooltip = "Matn rangi",
                onClick = onShowTextColorPicker
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "A",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = chosenTextColor,
                        lineHeight = 16.sp
                    )
                    Box(
                        modifier = Modifier
                            .width(15.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(chosenTextColor)
                    )
                }
            }

            ToolbarDivider()

            // Formatting buttons — light blue rounded-square active state (Notion / Google Docs style)
            FloatingToolbarButton(
                tooltip = "Qalin (Bold)",
                active = isBoldActive,
                onClick = onBoldClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatBold,
                    contentDescription = "Bold",
                    tint = if (isBoldActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = "Qiya (Italic)",
                active = isItalicActive,
                onClick = onItalicClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatItalic,
                    contentDescription = "Italic",
                    tint = if (isItalicActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = "Tagiga chizish",
                active = isUnderlineActive,
                onClick = onUnderlineClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatUnderlined,
                    contentDescription = "Underline",
                    tint = if (isUnderlineActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = "Ustidan chizish",
                active = isStrikethroughActive,
                onClick = onStrikethroughClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatStrikethrough,
                    contentDescription = "Strikethrough",
                    tint = if (isStrikethroughActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            ToolbarDivider()

            // Modern compact font-size stepper pill: [ - | Current Size | + ] (10..48, step 2)
            // Tapping the current size opens a sleek font-size picker!
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.height(36.dp)
                ) {
                    val canDec = activeFontSizeSp > 10
                    val canInc = activeFontSizeSp < 48
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = canDec, onClick = onDecreaseSizeClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "−",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canDec) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { fontSizeMenuExpanded = true }
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeFontSizeSp.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = canInc, onClick = onIncreaseSizeClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canInc) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = fontSizeMenuExpanded,
                    onDismissRequest = { fontSizeMenuExpanded = false },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp
                ) {
                    val presets = listOf(10, 12, 14, 16, 18, 20, 24, 28, 32, 36, 42, 48)
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Shrift o'lchami",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        presets.chunked(4).forEach { rowSizes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowSizes.forEach { sizeVal ->
                                    val isCurrent = sizeVal == activeFontSizeSp
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        },
                                        modifier = Modifier
                                            .width(46.dp)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                fontSizeMenuExpanded = false
                                                onSelectFontSizeSp(sizeVal)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = sizeVal.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isCurrent) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ToolbarDivider()

            FloatingToolbarButton(
                tooltip = "Ro'yxat (Checklist)",
                active = isChecklistActive,
                onClick = onToggleChecklist
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckBox,
                    contentDescription = "Checklist",
                    tint = if (isChecklistActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloatingToolbarButton(
    tooltip: String,
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    androidx.compose.material3.TooltipBox(
        positionProvider = androidx.compose.material3.TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = tooltip,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        state = androidx.compose.material3.rememberTooltipState()
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                    else Color.Transparent
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Thin vertical separator between toolbar groups. Stays at full toolbar
 * height (≈ 36dp) so it visually groups the related buttons without
 * breaking the icon's 40dp touch target.
 */
@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .height(24.dp)
            .padding(horizontal = 4.dp)
    ) {
        androidx.compose.material3.VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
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
private fun BlocksEditor(
    blocks: List<ContentBlock>,
    activeBlockId: String?,
    onBlockValueChange: (blockId: String, newValue: TextFieldValue) -> Unit,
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
                            value = block.value,
                            paragraphs = paragraphs,
                            spans = spans,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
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
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null
                        )
                    } else if (block.listType != 0) {
                        ListBlockEditor(
                            block = block,
                            activeBlockId = activeBlockId,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
                            onBlockFocused = { onBlockFocused(block.id) },
                            focusRequester = if (autoFocusFirstBlock && idx == 0) autoFocusRequester else null
                        )
                    } else {
                        TextBlockEditor(
                            block = block,
                            activeBlockId = activeBlockId,
                            onValueChange = { v -> onBlockValueChange(block.id, v) },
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
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    val baseStyle = textStyleFor(block)
    val transformation = remember(block.styleRanges, block.fontSizesByLine) {
        richTextVisualTransformation(block.styleRanges, block.fontSizesByLine)
    }

    // BUG FIX: track the block's value locally so we can react to cursor-only
    // changes that don't trigger onValueChange on older Compose BOMs.
    var localValue by remember(block.id) { mutableStateOf(block.value) }

    // Sync external changes (undo/redo, programmatic) back into localValue.
    LaunchedEffect(block.value) {
        if (block.value.text != localValue.text || block.value.selection != localValue.selection) {
            localValue = block.value
        }
    }

    BasicTextField(
        value = localValue,
        onValueChange = { newValue ->
            val oldSel = localValue.selection
            val newSel = newValue.selection
            // Only treat as a "selection-only" update if the text didn't
            // change but the cursor moved; in that case still forward so
            // the toolbar active-state queries hit the right position.
            val selectionOnly = newValue.text == localValue.text && newSel != oldSel
            localValue = newValue
            onValueChange(newValue)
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
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    val baseStyle = textStyleFor(block)
    val transformation = remember(block.styleRanges, block.fontSizesByLine) {
        richTextVisualTransformation(block.styleRanges, block.fontSizesByLine)
    }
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
            value = block.value,
            onValueChange = onValueChange,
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
private fun ChecklistBlockEditor(
    block: ContentBlock.TextBlock,
    activeBlockId: String?,
    onValueChange: (TextFieldValue) -> Unit,
    onBlockFocused: () -> Unit,
    focusRequester: FocusRequester?
) {
    android.util.Log.d("CHECKLIST_FLOW", "ChecklistBlockEditor recompose: block.text='${block.text}'")
    var itemsState by remember(block.id) { mutableStateOf(parseItems(block.text)) }
    var pendingFocus by remember { mutableStateOf<PendingFocus?>(null) }
    var lastSplitTime by remember { mutableStateOf(0L) }

    // Toolbar (toggleChecklist) or undo/redo changed block.text from outside -> re-parse.
    LaunchedEffect(block.text) {
        val serialized = serializeItems(itemsState)
        android.util.Log.d("CHECKLIST_FLOW", "LaunchedEffect: block.text='${block.text}' serialized='$serialized'")
        if (serialized != block.text) {
            itemsState = parseItems(block.text, previous = itemsState)
            android.util.Log.d("CHECKLIST_FLOW", "LaunchedEffect: re-parsed itemsState.size=${itemsState.size}")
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
        android.util.Log.d("CHECKLIST_FLOW", "commitUpdate: updated.size=${updated.size} text='$text'")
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
                    isOnlyLine = isOnly,
                    isLastLine = isLast,
                    baseStyle = rowStyle,
                    rowRanges = rowRanges,
                    shouldFocus = pendingFocus?.itemId == item.id,
                    focusCursor = pendingFocus?.cursor ?: -1,
                    onFocusConsumed = { if (pendingFocus?.itemId == item.id) pendingFocus = null },
                    onCheckedChange = {
                        val working = itemsState.toMutableList()
                        android.util.Log.d("CHECKLIST_FLOW", "onCheckedChange: lineIdx=$lineIdx oldDone=${working.getOrNull(lineIdx)?.done}")
                        if (lineIdx in working.indices) {
                            working[lineIdx] = working[lineIdx].copy(done = !working[lineIdx].done)
                            // "- [ ] " and "- [x] " have the same length -> caret offsets stay valid.
                            commitUpdate(working, block.selection)
                        }
                    },
                    onTextChange = { newText, localSel, composing ->
                        val working = itemsState.toMutableList()
                        android.util.Log.d("CHECKLIST_FLOW", "onTextChange: lineIdx=$lineIdx newText='$newText'")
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
                            android.util.Log.d("CHECKLIST_FLOW", "onSplitAndAddLine debounced: ignored duplicate within ${now - lastSplitTime}ms")
                            return@ChecklistLineRow
                        }
                        lastSplitTime = now
                        val working = itemsState.toMutableList()
                        android.util.Log.d("CHECKLIST_FLOW", "onSplitAndAddLine: lineIdx=$lineIdx before='$beforeNewline' after='$afterNewline'")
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
        if (localValue.text != item.text) {
            val cursor = localValue.selection.start.coerceAtMost(item.text.length)
            localValue = TextFieldValue(text = item.text, selection = TextRange(cursor))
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

private data class ChecklistLine(val hasCheckbox: Boolean, val done: Boolean, val text: String)

private fun parseChecklistLine(line: String): ChecklistLine {
    val res = RichDocumentAdapter.parseChecklistLine(line)
    return ChecklistLine(hasCheckbox = res.hasCheckbox, done = res.checked, text = res.cleanText)
}

/* -----------------------------------------------------------------------
 * Inline image block
 * --------------------------------------------------------------------- */

@Composable
private fun InlineImage(
    uriString: String,
    onTap: () -> Unit,
    onRemove: () -> Unit,
    // F-05 — the image's upload gave up (the background push pass
    // burned its retry budget). We show a warning strip with a
    // "retry" action so the user knows the image never reached the
    // server and can try again.
    uploadFailed: Boolean = false,
    onRetryUpload: () -> Unit = {}
) {
    // V5.2.3 — moved off the UI thread. The previous synchronous
    // `remember { loadImageBitmapFromUri(...) }` blocked the main thread
    // on a slow `https://…` fetch and surfaced as "the image
    // disappeared" the moment the public URL was wired in.
    val bitmap: ImageBitmap? = com.example.notes.ui.util.rememberLoadedImage(uriString)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onTap)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Note image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove image",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // F-05 — the "never uploaded" notice + retry action. Only
        // rendered for images whose upload actually failed, so a
        // healthy note is completely unaffected.
        if (uploadFailed) {
            val s = appStrings()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = s.imageUploadFailedBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRetryUpload) {
                    Text(
                        s.retryAction,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

/* -----------------------------------------------------------------------
 * Toolbar / swatches / full-screen viewer / loader
 * --------------------------------------------------------------------- */

@Composable
private fun ToolbarIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false,
    enabled: Boolean = true
) {
    val effectiveTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        active -> MaterialTheme.colorScheme.primary
        else -> tint
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = effectiveTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FullScreenImageViewer(
    uriString: String,
    onClose: () -> Unit
) {
    // V5.2.3 — moved off the UI thread (see [rememberLoadedImage]). The
    // full-screen viewer used to be the worst offender: tapping an image
    // would freeze the screen until the network fetch returned.
    val bitmap: ImageBitmap? = com.example.notes.ui.util.rememberLoadedImage(uriString)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Full screen image",
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onClose),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(96.dp)
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        }
    }
}

/* -----------------------------------------------------------------------
 * V5.2.3 — image decoding used to live in `loadImageBitmapFromUri`
 * below this line. That version ran OkHttp + BitmapFactory on the UI
 * thread inside `remember { … }`, which on a slow network turned the
 * public-URL rewrite that fires after a successful upload into "the
 * image disappears". The decode itself is now in
 * [com.example.notes.ui.util.rememberLoadedImage] and runs on
 * Dispatchers.IO via a LaunchedEffect; this file just calls it.
 * --------------------------------------------------------------------- */

/* -----------------------------------------------------------------------
 * Color swatches
 * --------------------------------------------------------------------- */

@Composable
private fun ColorPickerSheet(
    title: String,
    swatches: List<Pair<String, Color>>,
    currentIndex: Int,
    onSelect: (Int) -> Unit
) {
    // V6 — bottom-sheet color picker. Header row + 4-up grid of round
    // swatches. The selected swatch gets both a thick primary border
    // AND a centered check icon so it's unmistakable even for users
    // with reduced color vision.
    val rows = swatches.chunked(4)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = swatches.getOrNull(currentIndex)?.first ?: "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(16.dp))
        rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                row.forEachIndexed { colIdx, (label, color) ->
                    val index = rowIdx * 4 + colIdx
                    ColorSwatch(
                        color = color,
                        label = label,
                        selected = currentIndex == index,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
                // Pad the last row to keep swatches aligned when the
                // row has fewer than 4 entries (8 colors → 4+4, but
                // helper stays generic for the 6-row text-color sheet).
                if (row.size < 4) {
                    repeat(4 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                val onColor = if (isLight(color)) Color(0xFF0B2B26) else Color(0xFFDAF1DE)
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = onColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Returns true when [c] is bright enough to take the dark M3 on-color
 * (#0B2B26) instead of the light one (#DAF1DE). Used by the color
 * picker so the check icon stays legible against any swatch.
 */
private fun isLight(c: Color): Boolean {
    val r = c.red
    val g = c.green
    val b = c.blue
    // perceptual luminance
    val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
    return lum > 0.55f
}

/* =====================================================================
 *  Note Details bottom sheet (Screen 13)
 * ===================================================================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteDetailsBottomSheet(
    state: NoteEditState,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditReminder: () -> Unit,
    onMoveToTrash: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = appStrings()
    val locale = LanguageManager.currentLocale
    val words = remember(state.content) {
        state.content.split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val readTime = maxOf(1, (words + 199) / 200)
    val imageCount = remember(state.blocks) {
        state.blocks.count { it is ContentBlock.ImageBlock }
    }
    val checklistCount = remember(state.blocks) {
        state.blocks.sumOf { block ->
            if (block is ContentBlock.TextBlock && block.isChecklist) {
                block.text.lines().count { it.isNotBlank() }
            } else 0
        }
    }
    val dateTimeFmt = remember(locale) { java.text.SimpleDateFormat("MMM d, yyyy · HH:mm", locale) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.noteDetailsMenu,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = s.close)
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2x2 stats grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    value = "$words",
                    label = s.wordsLabel,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = s.readTimeMin(readTime),
                    label = s.readTimeLabel,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    value = "$imageCount",
                    label = if (imageCount == 1) s.imageSingular else s.imagesPlural,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = "$checklistCount",
                    label = s.checklistsLabel,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            // Metadata rows
            DetailInfoRow(
                icon = Icons.Filled.CalendarToday,
                label = s.createdLabel,
                value = dateTimeFmt.format(java.util.Date(state.createdAt))
            )
            DetailInfoRow(
                icon = Icons.Filled.Schedule,
                label = s.modifiedLabel,
                value = dateTimeFmt.format(java.util.Date(state.updatedAt))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onEditReminder() }
            ) {
                DetailInfoRow(
                    icon = Icons.Filled.NotificationsActive,
                    label = "Eslatma",
                    value = state.reminderAt?.let {
                        com.example.notes.ui.components.formatReminderLabel(it)
                    } ?: s.notSetValue
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            // Switches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = s.pinToTop,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = state.isPinned,
                    onCheckedChange = { onTogglePin() }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = s.addToFavorites,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = state.isFavorite,
                    onCheckedChange = { onToggleFavorite() }
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            // Actions
            Surface(
                onClick = onMoveToTrash,
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = s.moveToTrash,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/* =====================================================================
 *  Insert & Format bottom sheet (Screen 16)
 * ===================================================================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InsertFormatBottomSheet(
    onHeading: () -> Unit,
    onTitle: () -> Unit,
    onSubtitle: () -> Unit,
    onChecklist: () -> Unit,
    onBulletList: () -> Unit,
    onNumberedList: () -> Unit,
    onCodeBlock: () -> Unit,
    onQuote: () -> Unit,
    onDivider: () -> Unit,
    onImage: () -> Unit,
    onLink: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = appStrings()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = s.insertTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = s.insertSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = s.close)
                }
            }

            Spacer(Modifier.height(20.dp))

            // Row 1: Heading, Title, Subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsertTile(
                    icon = Icons.Filled.Title,
                    label = s.insertHeading,
                    modifier = Modifier.weight(1f),
                    onClick = { onHeading(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.FormatSize,
                    label = s.insertTitleTile,
                    modifier = Modifier.weight(1f),
                    onClick = { onTitle(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.TextFields,
                    label = s.insertSubtitleTile,
                    modifier = Modifier.weight(1f),
                    onClick = { onSubtitle(); onDismiss() }
                )
            }

            Spacer(Modifier.height(10.dp))

            // Row 2: Checklist, Bullet list, Numbered list
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsertTile(
                    icon = Icons.Filled.Checklist,
                    label = s.insertChecklist,
                    modifier = Modifier.weight(1f),
                    onClick = { onChecklist(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    label = s.insertBulletList,
                    modifier = Modifier.weight(1f),
                    onClick = { onBulletList(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.FormatListNumbered,
                    label = s.insertNumberedList,
                    modifier = Modifier.weight(1f),
                    onClick = { onNumberedList(); onDismiss() }
                )
            }

            Spacer(Modifier.height(10.dp))

            // Row 3: Code block, Quote, Divider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsertTile(
                    icon = Icons.Filled.Code,
                    label = s.insertCodeBlock,
                    modifier = Modifier.weight(1f),
                    onClick = { onCodeBlock(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.FormatQuote,
                    label = s.insertQuote,
                    modifier = Modifier.weight(1f),
                    onClick = { onQuote(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.HorizontalRule,
                    label = s.insertDivider,
                    modifier = Modifier.weight(1f),
                    onClick = { onDivider(); onDismiss() }
                )
            }

            Spacer(Modifier.height(10.dp))

            // Row 4: Image, Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsertTile(
                    icon = Icons.Filled.Image,
                    label = s.insertImage,
                    modifier = Modifier.weight(1f),
                    onClick = { onImage(); onDismiss() }
                )
                InsertTile(
                    icon = Icons.Filled.Link,
                    label = s.insertLink,
                    modifier = Modifier.weight(1f),
                    onClick = { onLink(); onDismiss() }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun InsertTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

