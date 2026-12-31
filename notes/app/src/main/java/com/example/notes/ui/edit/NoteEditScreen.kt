package com.example.notes.ui.edit

import androidx.compose.material.icons.filled.PictureAsPdf
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.noteCardColor
import com.example.notes.ui.theme.noteCardOnColor
import com.example.notes.ui.theme.notesHeaderBackground
import kotlinx.coroutines.delay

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
    var makePinVisible by remember { mutableStateOf(false) }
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
                if (block is ContentBlock.TextBlock) {
                    com.example.notes.util.NoteSearch.findAll(block.text, q)
                        .forEach { add(Triple(block.id, it.first, it.last + 1)) }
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

    val repository = (context.applicationContext as com.example.notes.NotesApplication).repository
    val isLocked by remember(state.id) { repository.observeLocked(state.id) }
        .collectAsStateWithLifecycle(initialValue = false)
    val exportScope = rememberCoroutineScope()
    fun shareAsFile(asPdf: Boolean) {
        val title = state.title
        val blocks = state.blocks
        exportScope.launch {
            fun tell(text: String) =
                android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
            try {
                val result = com.example.notes.share.NoteExporter.export(
                    context, title, blocks, asPdf, s.shareNoteChooser
                )
                if (result.incomplete) tell(s.actions.exportIncomplete)
                else if (result.becamePdf) tell(s.actions.exportAsPdf)
                context.startActivity(result.intent)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                com.example.notes.util.Logger.w("NoteExport", "could not export the note", e)
                tell(s.actions.exportFailed)
            } catch (e: OutOfMemoryError) {
                tell(s.actions.exportFailed)
            }
        }
    }
    fun lockNote() {
        // Stays open here until it is left.
        com.example.notes.util.NoteLock.open(state.id)
        viewModel.lockNote()
        android.widget.Toast.makeText(context, s.actions.lock.locked, android.widget.Toast.LENGTH_LONG).show()
    }
    if (makePinVisible) {
        com.example.notes.ui.lock.PinDialog(
            userId = repository.activeUserId(),
            onCancel = { makePinVisible = false },
            onDone = {
                makePinVisible = false
                lockNote()
            }
        )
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
        com.example.notes.util.NoteLock.pickerClosed()
        if (uri != null) {
            // V5.2.1 — pass the transient content:// URI straight to the
            // ViewModel; it copies the bytes into filesDir so the image
            // survives the URI grant expiring.
            viewModel.addImageUri(uri.toString())
        }
    }

    fun choosePicture() {
        com.example.notes.util.NoteLock.pickerOpened()
        imagePickerLauncher.launch("image/*")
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
                            contentDescription = appStrings().back,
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
                                contentDescription = if (state.isPinned) appStrings().unpinAction else appStrings().pinAction,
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
                                contentDescription = appStrings().favoriteAction,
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
                                contentDescription = appStrings().reminders.single,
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
                                contentDescription = appStrings().actions.undo,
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
                                contentDescription = appStrings().actions.redo,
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
                                    contentDescription = appStrings().actions.moreOptions,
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
                                        text = appStrings().search.inNote,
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
                            listOf(false to s.actions.shareImage, true to s.actions.sharePdf).forEach { (asPdf, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
                                                imageVector = if (asPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Image,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        shareAsFile(asPdf)
                                    }
                                )
                            }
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
                            if (state.id > 0L && remember { com.example.notes.widget.NotesWidget.canPin(context) }) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = s.actions.widgetPutNote,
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
                                                imageVector = Icons.Filled.Widgets,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.saveNow()
                                        com.example.notes.widget.NotesWidget.requestPin(context, state.id)
                                    }
                                )
                            }
                            if (state.id > 0L) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isLocked) s.actions.lock.removeLock else s.actions.lock.lock,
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
                                                imageVector = if (isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        when {
                                            isLocked -> viewModel.removeLock()
                                            com.example.notes.data.local.NotePin.isSet(context, repository.activeUserId()) -> lockNote()
                                            else -> makePinVisible = true
                                        }
                                    }
                                )
                            }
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
                                            text = appStrings().search.inNoteHint,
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
                                contentDescription = appStrings().search.previous,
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
                                contentDescription = appStrings().search.next,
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
                                contentDescription = appStrings().search.close,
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
                            text = com.example.notes.ui.components.formatReminderLabel(activeReminderAt, appStrings().reminders),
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
                    latestTextBlock = viewModel::textBlock,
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
                onAddImage = ::choosePicture,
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
            onImage = ::choosePicture,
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
                contentDescription = appStrings().actions.saved,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        is SaveStatus.Failed -> {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = appStrings().saveFailedMessage(saveStatus.message),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
