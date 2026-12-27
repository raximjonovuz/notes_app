package com.example.notes.ui.notes

import android.content.Context
import androidx.activity.compose.BackHandler
import com.example.notes.ui.theme.bounceScale
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.edit.blocksToPlainText
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.noteCardColor
import com.example.notes.ui.theme.noteCardOnColor
import com.example.notes.ui.theme.notesHeaderBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ViewMode { LINEAR, GRID }

enum class SearchTimeFilter { ALL, TODAY, THIS_WEEK, HAS_IMAGE, STARRED, PINNED }

object SearchHistoryManager {
    private const val PREFS_NAME = "notes_search_history"
    private const val KEY_HISTORY = "recent_queries"
    private const val MAX_HISTORY = 10

    fun getHistory(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return withoutTypingSteps(raw.split("|||").filter { it.isNotBlank() })
    }

    /**
     * Up to 1.3.1 every typed letter was saved as a search of its own
     * ("non", "no", "n", newest first): keep only the finished word.
     */
    internal fun withoutTypingSteps(queries: List<String>): List<String> =
        queries.filterIndexed { i, q ->
            val newer = queries.getOrNull(i - 1)
            newer == null || newer.length != q.length + 1 || !newer.startsWith(q)
        }

    fun addQuery(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val current = getHistory(context).toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        val trimmedList = current.take(MAX_HISTORY)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_HISTORY, trimmedList.joinToString("|||")).apply()
    }

    fun removeQuery(context: Context, query: String) {
        val current = getHistory(context).toMutableList()
        current.remove(query.trim())
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_HISTORY, current.joinToString("|||")).apply()
    }

    fun clearAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_HISTORY).apply()
    }
}

/* =====================================================================
 *  Screen
 * ===================================================================== */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesListScreen(
    viewModel: NotesListViewModel,
    filter: NotesFilter,
    isDrawerOpen: Boolean = false,
    onAddNote: () -> Unit,
    onAddChecklistNote: () -> Unit = onAddNote,
    onAddNoteWithImage: (String) -> Unit = { onAddNote() },
    onAddNoteWithVoiceAudio: (String, Long) -> Unit = { _, _ -> onAddNote() },
    onAddNoteWithVoiceText: (String) -> Unit = { onAddNote() },
    onRequireSignIn: () -> Unit = {},
    onNoteClick: (Long) -> Unit,
    onMenuClick: () -> Unit,
    onLogout: () -> Unit = {},
    /** VOICE or SEARCH when the app was opened from its icon's long-press menu. */
    startAction: com.example.notes.StartAction? = null,
    onStartActionDone: () -> Unit = {}
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val noteCount by viewModel.noteCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()

    val context = androidx.compose.ui.platform.LocalContext.current
    val s = appStrings()
    var showOfflineBanner by remember { mutableStateOf(false) }

    val imagePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            onAddNoteWithImage(uri.toString())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshActiveUser()
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val net = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(net)
        val isOnline = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        if (!isOnline) {
            showOfflineBanner = true
            kotlinx.coroutines.delay(1200)
            showOfflineBanner = false
        }
    }

    val sessionExpired by com.example.notes.data.local.AuthStore.sessionExpired.collectAsStateWithLifecycle()
    val activeEmail = remember(sessionExpired) {
        com.example.notes.data.local.AuthStore.getActive(context)?.email ?: ""
    }
    val activeUserId = remember(sessionExpired) {
        com.example.notes.data.local.AuthStore.getActive(context)?.userId ?: 0
    }
    val isGuest = activeEmail.isBlank()
    var signInOfferDismissed by remember { mutableStateOf(false) }
    val offerSignIn = isGuest && !signInOfferDismissed && !com.example.notes.data.local.GuestStart.askedThisStart && filter == NotesFilter.ALL &&
        com.example.notes.data.local.GuestStart.shouldOfferSignIn(context, noteCount)
    val avatarLetter = activeEmail.take(1).uppercase().ifEmpty { "O" }
    var showAccountDialog by remember { mutableStateOf(false) }

    var isSearchActive by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var viewMode by remember { mutableStateOf(ViewMode.GRID) }
    /** Notes to lock (true) or unlock (false) once the PIN is made or given. */
    var askPinFor by remember { mutableStateOf<Pair<Set<Long>, Boolean>?>(null) }
    var showSortViewSheet by remember { mutableStateOf(false) }
    var longPressedNoteId by remember { mutableStateOf<Long?>(null) }
    var searchTimeFilter by remember { mutableStateOf(SearchTimeFilter.ALL) }
    var searchHistory by remember { mutableStateOf(SearchHistoryManager.getHistory(context)) }
    var lastBackPressTime by remember { mutableStateOf(0L) }
    var showVoiceInputSheet by remember { mutableStateOf(false) }
    var showVoiceReminder by remember { mutableStateOf(false) }
    // Lives here, not in the sheet: its "notifications are off" dialog must outlast it.
    val requestNotifications = com.example.notes.ui.components.rememberNotificationRequest()
    LaunchedEffect(startAction) {
        when (startAction) {
            com.example.notes.StartAction.VOICE -> showVoiceInputSheet = true
            com.example.notes.StartAction.SEARCH -> isSearchActive = true
            else -> return@LaunchedEffect
        }
        // The first list screen is composed again once the drawer appears
        // around it, and only the second one stays.
        kotlinx.coroutines.delay(500)
        onStartActionDone()
    }

    var entryNotice by remember { mutableStateOf<com.example.notes.data.local.GuestStart.EntryNotice?>(null) }
    var hiddenNotes by remember { mutableStateOf(0) }
    LaunchedEffect(isGuest, filter) {
        if (isGuest && filter == NotesFilter.ALL) {
            hiddenNotes = viewModel.accountNoteCount()
            entryNotice = com.example.notes.data.local.GuestStart.entryNotice(context, hiddenNotes)
        }
    }

    // Initial shimmer skeleton loader on entry
    var isInitialLoading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(450)
        isInitialLoading = false
    }

    // When selection mode is active, back press clears selection
    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    // When search is active, back press closes search
    BackHandler(enabled = !isSelectionMode && isSearchActive) {
        isSearchActive = false
        viewModel.onSearchQueryChange("")
    }

    // When on ALL notes list (root) and drawer is closed, require double back press within 2s to exit
    BackHandler(enabled = !isDrawerOpen && !isSelectionMode && !isSearchActive && filter == NotesFilter.ALL) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastBackPressTime < 2000L) {
            (context as? android.app.Activity)?.finish()
        } else {
            lastBackPressTime = currentTime
            android.widget.Toast.makeText(
                context,
                s.pressBackAgainToExit,
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun onPerformSearch(q: String) {
        viewModel.onSearchQueryChange(q)
        if (q.isNotBlank()) {
            SearchHistoryManager.addQuery(context, q)
            searchHistory = SearchHistoryManager.getHistory(context)
        }
    }

    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val linearListState = rememberLazyListState()
    val staggeredGridState = rememberLazyStaggeredGridState()

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) searchFocusRequester.requestFocus()
    }

    fun setLocked(ids: Set<Long>, locked: Boolean) {
        viewModel.setLocked(ids, locked)
        if (locked) {
            android.widget.Toast.makeText(context, s.actions.lock.locked, android.widget.Toast.LENGTH_LONG).show()
        }
        isSelectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelection(noteId: Long) {
        selectedIds = if (selectedIds.contains(noteId)) selectedIds - noteId
        else selectedIds + noteId
        if (selectedIds.isEmpty()) isSelectionMode = false
    }

    val titleText = when (filter) {
        NotesFilter.ALL -> s.allNotes
        NotesFilter.FAVORITES -> s.favorites
        NotesFilter.REMINDERS -> s.reminders.title
        NotesFilter.TRASH -> s.trash
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${selectedIds.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            isSelectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = appStrings().actions.exitSelection)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            selectedIds.forEach { id ->
                                val note = notes.find { it.id == id }
                                if (note != null) viewModel.togglePin(note)
                            }
                            isSelectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Filled.PushPin, contentDescription = appStrings().pinAction)
                        }
                        IconButton(onClick = {
                            selectedIds.forEach { id ->
                                val note = notes.find { it.id == id }
                                if (note != null) viewModel.toggleFavorite(note)
                            }
                            isSelectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Filled.Star, contentDescription = appStrings().favoriteAction)
                        }
                        IconButton(onClick = {
                            selectedIds.forEach { id ->
                                val note = notes.find { it.id == id }
                                if (note != null) {
                                    if (filter == NotesFilter.TRASH) viewModel.deleteNote(note)
                                    else viewModel.moveToTrash(note)
                                }
                            }
                            isSelectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = appStrings().delete, tint = MaterialTheme.colorScheme.error)
                        }
                        val allSelected = selectedIds.size == notes.size
                        TextButton(onClick = {
                            selectedIds = if (allSelected) emptySet() else notes.map { it.id }.toSet()
                        }) {
                            Text(
                                text = if (allSelected) s.deselect else s.selectAll,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            } else if (isSearchActive) {
                val voiceSearchLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                    val spoken = matches?.firstOrNull()?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        onPerformSearch(spoken)
                    }
                }
                TopAppBar(
                    title = {
                        SearchPillField(
                            query = searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onSubmit = {
                                if (searchQuery.trim().length >= 2) onPerformSearch(searchQuery)
                                focusManager.clearFocus()
                            },
                            onVoiceSearch = {
                                runCatching {
                                    val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(
                                            android.speech.RecognizerIntent.EXTRA_LANGUAGE,
                                            java.util.Locale.getDefault()
                                        )
                                        putExtra(
                                            android.speech.RecognizerIntent.EXTRA_PROMPT,
                                            s.actions.voiceSearchPrompt
                                        )
                                    }
                                    voiceSearchLauncher.launch(intent)
                                }
                            },
                            focusRequester = searchFocusRequester,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            isSearchActive = false
                            viewModel.onSearchQueryChange("")
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = appStrings().actions.closeSearch)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 2.dp,
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onMenuClick) {
                                Icon(Icons.Filled.Menu, contentDescription = appStrings().actions.menu)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { isSearchActive = true }
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = if (filter == NotesFilter.TRASH) s.searchInTrash
                                    else if (filter == NotesFilter.FAVORITES) s.searchInFavorites
                                    else if (filter == NotesFilter.REMINDERS) s.reminders.searchHint
                                    else s.searchYourNotes,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                viewMode = if (viewMode == ViewMode.GRID) ViewMode.LINEAR else ViewMode.GRID
                            }) {
                                Icon(
                                    imageVector = if (viewMode == ViewMode.GRID) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                                    contentDescription = appStrings().actions.switchLayout
                                )
                            }
                            IconButton(onClick = { showAccountDialog = true }) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = avatarLetter,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!isSelectionMode && filter == NotesFilter.TRASH && notes.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        notes.forEach { viewModel.restoreFromTrash(it) }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Restore,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = s.restoreAll,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        bottomBar = {
            if (isSelectionMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val selected = notes.filter { it.id in selectedIds }
                        val unlock = selected.isNotEmpty() && selected.all { it.isLocked }
                        SelectionActionButton(
                            icon = if (unlock) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            label = if (unlock) s.actions.lock.removeLockShort else s.actions.lock.lock,
                            enabled = selected.isNotEmpty(),
                            onClick = {
                                if (unlock || !com.example.notes.data.local.NotePin.isSet(context, activeUserId)) {
                                    askPinFor = selectedIds to !unlock
                                } else {
                                    setLocked(selectedIds, true)
                                }
                            }
                        )
                        SelectionActionButton(
                            icon = Icons.Filled.Star,
                            label = s.favoriteAction,
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                selectedIds.forEach { id ->
                                    val note = notes.find { it.id == id }
                                    if (note != null) viewModel.toggleFavorite(note)
                                }
                                isSelectionMode = false
                                selectedIds = emptySet()
                            }
                        )
                        SelectionActionButton(
                            icon = Icons.Filled.Delete,
                            label = if (filter == NotesFilter.TRASH) s.delete else s.trashAction,
                            tint = MaterialTheme.colorScheme.error,
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                selectedIds.forEach { id ->
                                    val note = notes.find { it.id == id }
                                    if (note != null) {
                                        if (filter == NotesFilter.TRASH) viewModel.deleteNote(note)
                                        else viewModel.moveToTrash(note)
                                    }
                                }
                                isSelectionMode = false
                                selectedIds = emptySet()
                            }
                        )
                        SelectionActionButton(
                            icon = Icons.Filled.Share,
                            label = s.share,
                            // The list does not have the text of a locked note.
                            enabled = selected.isNotEmpty() && selected.none { it.isLocked },
                            onClick = {
                                val selectedNotes = notes.filter { selectedIds.contains(it.id) }
                                val shareText = selectedNotes.joinToString("\n\n---\n\n") { n ->
                                    val plain = blocksToPlainText(parseBlocksFromContent(n.content))
                                    "${n.title}\n$plain"
                                }
                                val sendIntent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                    type = "text/plain"
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, s.shareNotesChooser))
                                isSelectionMode = false
                                selectedIds = emptySet()
                            }
                        )
                        // Some home screens do not take a widget from an app.
                        if (filter != NotesFilter.TRASH &&
                            remember { com.example.notes.widget.NotesWidget.canPin(context) }
                        ) {
                            SelectionActionButton(
                                icon = Icons.Filled.Widgets,
                                label = s.actions.widget,
                                enabled = selectedIds.size == 1,
                                onClick = {
                                    selectedIds.singleOrNull()?.let {
                                        com.example.notes.widget.NotesWidget.requestPin(context, it)
                                    }
                                    isSelectionMode = false
                                    selectedIds = emptySet()
                                }
                            )
                        }
                    }
                }
            }
        },
        containerColor = notesHeaderBackground()
    ) { innerPadding ->
        val now = remember { System.currentTimeMillis() }
        val todayMidnight = remember(now) {
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }
        val weekStart = remember(todayMidnight) { todayMidnight - 7L * 24 * 3600 * 1000 }

        val filteredNotes: List<NoteEntity> = remember(notes, isSearchActive, searchTimeFilter) {
            if (!isSearchActive) notes
            else {
                when (searchTimeFilter) {
                    SearchTimeFilter.ALL -> notes
                    SearchTimeFilter.TODAY -> notes.filter { it.updatedAt >= todayMidnight }
                    SearchTimeFilter.THIS_WEEK -> notes.filter { it.updatedAt >= weekStart }
                    SearchTimeFilter.HAS_IMAGE -> notes.filter(com.example.notes.util.NoteSearch::hasImage)
                    SearchTimeFilter.STARRED -> notes.filter { it.isFavorite }
                    SearchTimeFilter.PINNED -> notes.filter { it.isPinned }
                }
            }
        }

        if (isSearchActive) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SearchChipsBar(
                    selectedFilter = searchTimeFilter,
                    onSelectFilter = { searchTimeFilter = it }
                )

                val showResults = searchQuery.isNotBlank() || searchTimeFilter != SearchTimeFilter.ALL
                if (!showResults) {
                    SearchRecentView(
                        history = searchHistory,
                        onSelectQuery = { q -> onPerformSearch(q) },
                        onRemoveQuery = { q ->
                            SearchHistoryManager.removeQuery(context, q)
                            searchHistory = SearchHistoryManager.getHistory(context)
                        },
                        onClearAll = {
                            SearchHistoryManager.clearAll(context)
                            searchHistory = emptyList()
                        }
                    )
                } else if (filteredNotes.isEmpty()) {
                    EmptyStateFor(
                        filter = filter,
                        searchQuery = searchQuery.ifBlank { searchTimeFilter.name },
                        isTrash = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                s.searchResultsCount(filteredNotes.size, searchQuery)
                            } else {
                                s.search.found(filteredNotes.size)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HighlightedSearchResultsList(
                        results = filteredNotes,
                        query = searchQuery,
                        onClickNote = { id ->
                            if (searchQuery.trim().length >= 2) {
                                SearchHistoryManager.addQuery(context, searchQuery.trim())
                                searchHistory = SearchHistoryManager.getHistory(context)
                            }
                            onNoteClick(id)
                        }
                    )
                }
            }
        } else {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = syncStatus.syncing,
                onRefresh = { viewModel.syncNow() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (sessionExpired) {
                        Surface(
                            onClick = onRequireSignIn,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .zIndex(1f)
                                // Clear of the buttons at the bottom.
                                .padding(start = 16.dp, end = 16.dp, bottom = AddButtonsClearance)
                        ) {
                            Text(
                                text = s.sessionExpiredError,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                    val resetNotice = com.example.notes.ui.lock.pinResetNotice(activeUserId)
                    if (!sessionExpired) resetNotice?.invoke(
                        Modifier
                            .align(Alignment.BottomStart)
                            .zIndex(1f)
                            // Clear of the buttons at the bottom.
                            .padding(start = 16.dp, end = 16.dp, bottom = AddButtonsClearance)
                    )
                    if (offerSignIn && entryNotice == null && resetNotice == null && !sessionExpired && !isInitialLoading) {
                        SignInOfferCard(
                            onSignIn = onRequireSignIn,
                            onLater = {
                                com.example.notes.data.local.GuestStart.dismissSignInOffer(context, noteCount)
                                signInOfferDismissed = true
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .zIndex(1f)
                                // Clear of the buttons at the bottom.
                                .padding(start = 16.dp, end = 16.dp, bottom = AddButtonsClearance)
                        )
                    }
                    if (isInitialLoading) {
                        NotesListSkeleton()
                    } else if (notes.isEmpty()) {
                        EmptyStateFor(
                            filter = filter,
                            searchQuery = searchQuery,
                            isTrash = filter == NotesFilter.TRASH,
                            onSignIn = onRequireSignIn.takeIf { isGuest && filter == NotesFilter.ALL },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                        )
                    } else {
                        val (pinned, others) = remember(notes) { notes.partition { it.isPinned } }
                        if (viewMode == ViewMode.LINEAR) {
                            LinearNoteList(
                                pinned = pinned,
                                others = others,
                                filter = filter,
                                linearListState = linearListState,
                                isSelectionMode = isSelectionMode,
                                isSelected = { selectedIds.contains(it) },
                                onClickNote = { id ->
                                    if (isSelectionMode) toggleSelection(id)
                                    else if (filter != NotesFilter.TRASH) onNoteClick(id)
                                },
                                onLongPress = { id ->
                                    if (!isSelectionMode && filter != NotesFilter.TRASH) {
                                        isSelectionMode = true
                                        selectedIds = setOf(id)
                                    } else if (filter == NotesFilter.TRASH) {
                                        longPressedNoteId = id
                                    }
                                },
                                onToggleSelected = { id -> toggleSelection(id) },
                                onRestoreNote = { viewModel.restoreFromTrash(it) },
                                onPermanentDeleteNote = { viewModel.deleteNote(it) }
                            )
                        } else {
                            StaggeredNotesGrid(
                                pinned = pinned,
                                others = others,
                                filter = filter,
                                staggeredGridState = staggeredGridState,
                                isSelectionMode = isSelectionMode,
                                isSelected = { selectedIds.contains(it) },
                                onClickNote = { id ->
                                    if (isSelectionMode) toggleSelection(id)
                                    else if (filter != NotesFilter.TRASH) onNoteClick(id)
                                },
                                onLongPress = { id ->
                                    if (!isSelectionMode && filter != NotesFilter.TRASH) {
                                        isSelectionMode = true
                                        selectedIds = setOf(id)
                                    } else if (filter == NotesFilter.TRASH) {
                                        longPressedNoteId = id
                                    }
                                },
                                onToggleSelected = { id -> toggleSelection(id) },
                                onRestoreNote = { viewModel.restoreFromTrash(it) },
                                onPermanentDeleteNote = { viewModel.deleteNote(it) }
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showOfflineBanner,
                        enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) + androidx.compose.animation.fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                    ) {
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            tonalElevation = 6.dp,
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.inverseOnSurface
                                )
                                Text(
                                    text = s.offline,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }

        if (!isSelectionMode && filter != NotesFilter.TRASH) {
            var addMenuOpen by remember { mutableStateOf(false) }
            if (addMenuOpen) {
                androidx.activity.compose.BackHandler { addMenuOpen = false }
                // A tap anywhere else closes the menu and does nothing more.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = { addMenuOpen = false }
                        )
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 16.dp)
            ) {
                SpeedDialFab(
                    isExpanded = addMenuOpen,
                    onToggleExpand = { addMenuOpen = !addMenuOpen },
                    onDismiss = { addMenuOpen = false },
                    onAddNote = onAddNote,
                    onAddChecklistNote = onAddChecklistNote,
                    onAddVoiceNote = { showVoiceInputSheet = true },
                    onAddImageNote = { imagePickerLauncher.launch("image/*") },
                    onRemind = { showVoiceReminder = true }
                )
            }
        }
    }

    // Waits until a search or a recording that the user has started is over.
    val notice = entryNotice
    if (notice != null && isGuest && startAction == null && !showVoiceInputSheet && !isSearchActive) {
        val hidden = notice == com.example.notes.data.local.GuestStart.EntryNotice.HIDDEN_NOTES
        fun answer() {
            com.example.notes.data.local.GuestStart.answerEntryNotice(context)
            entryNotice = null
        }
        AlertDialog(
            onDismissRequest = ::answer,
            title = { Text(if (hidden) s.actions.hiddenNotesTitle else s.actions.notSignedInTitle) },
            text = { Text(if (hidden) s.actions.hiddenNotesBody(hiddenNotes) else s.actions.notSignedInBody) },
            confirmButton = {
                androidx.compose.material3.Button(onClick = { answer(); onRequireSignIn() }) { Text(s.signIn) }
            },
            dismissButton = { TextButton(onClick = ::answer) { Text(s.signInOfferLater) } }
        )
    }

    if (showVoiceInputSheet) {
        com.example.notes.ui.voice.VoiceInputBottomSheet(
            onDismiss = { showVoiceInputSheet = false },
            onAudioSaved = { filePath, durationMs ->
                onAddNoteWithVoiceAudio(filePath, durationMs)
            },
            onAiTextReady = { text ->
                onAddNoteWithVoiceText(text)
            },
            onSignInClick = onRequireSignIn
        )
    }

    if (showVoiceReminder) {
        val savedText = s.reminders.reminderSaved
        com.example.notes.ui.voice.VoiceReminderSheet(
            onDismiss = { showVoiceReminder = false },
            onSave = { title, sentence, reminderAt, repeat, alertMode ->
                viewModel.addReminderNote(context, title, sentence, reminderAt, repeat, alertMode)
                showVoiceReminder = false
                requestNotifications()
                com.example.notes.ui.components.askForExactAlarms(context)
                val label = com.example.notes.ui.components.formatReminderLabel(reminderAt, s.reminders)
                android.widget.Toast.makeText(context, "$savedText: $label", android.widget.Toast.LENGTH_LONG).show()
            }
        )
    }

    longPressedNoteId?.let { id ->
        val note = notes.find { it.id == id }
        if (note != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { longPressedNoteId = null },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                NoteActionsSheet(
                    note = note,
                    onTogglePin = {
                        viewModel.togglePin(note)
                        longPressedNoteId = null
                    },
                    onToggleFavorite = {
                        viewModel.toggleFavorite(note)
                        longPressedNoteId = null
                    },
                    onDelete = {
                        if (filter == NotesFilter.TRASH) {
                            viewModel.deleteNote(note)
                        } else {
                            viewModel.moveToTrash(note)
                        }
                        longPressedNoteId = null
                    },
                    isTrashContext = filter == NotesFilter.TRASH
                )
            }
        } else {
            longPressedNoteId = null
        }
    }

    askPinFor?.let { (ids, lock) ->
        com.example.notes.ui.lock.PinDialog(
            userId = activeUserId,
            onCancel = { askPinFor = null },
            onDone = {
                askPinFor = null
                setLocked(ids, lock)
            }
        )
    }

    if (showSortViewSheet) {
        SortViewBottomSheet(
            viewMode = viewMode,
            onViewModeChange = { viewMode = it },
            sort = sort,
            onSortChange = { viewModel.setSort(it) },
            onDismiss = { showSortViewSheet = false }
        )
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 4.dp,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.googleAccountTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showAccountDialog = false },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = s.close,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = avatarLetter,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (activeEmail.isNotBlank()) activeEmail else s.noAccountSignedIn,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isGuest -> s.guestLocalOnly
                            sessionExpired -> s.sessionExpiredError
                            else -> s.cloudSyncActive
                        },
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    if (isGuest || sessionExpired) {
                        androidx.compose.material3.Button(
                            onClick = {
                                showAccountDialog = false
                                onRequireSignIn()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) { Text(s.signIn) }
                    }
                    if (!isGuest) androidx.compose.material3.OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            onLogout()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = s.logOut,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortViewBottomSheet(
    viewMode: ViewMode,
    onViewModeChange: (ViewMode) -> Unit,
    sort: NotesSort,
    onSortChange: (NotesSort) -> Unit,
    onDismiss: () -> Unit
) {
    val s = appStrings()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(2.dp)
                    )
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = s.sortAndViewTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = s.sortAndViewSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))

            // VIEW SECTION
            Text(
                text = s.viewSection,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            SortViewOptionRow(
                icon = Icons.Filled.ViewAgenda,
                label = s.listView,
                subtitle = null,
                selected = viewMode == ViewMode.LINEAR,
                onClick = {
                    onViewModeChange(ViewMode.LINEAR)
                    onDismiss()
                }
            )

            SortViewOptionRow(
                icon = Icons.Filled.GridView,
                label = s.gridView,
                subtitle = null,
                selected = viewMode == ViewMode.GRID,
                onClick = {
                    onViewModeChange(ViewMode.GRID)
                    onDismiss()
                }
            )

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(16.dp))

            // SORT BY SECTION
            Text(
                text = s.sortBySection,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            SortViewOptionRow(
                icon = Icons.AutoMirrored.Filled.Sort,
                label = s.sortUpdated,
                subtitle = s.sortUpdatedSubtitle,
                selected = sort == NotesSort.UPDATED_DESC,
                onClick = {
                    onSortChange(NotesSort.UPDATED_DESC)
                    onDismiss()
                }
            )

            SortViewOptionRow(
                icon = Icons.Filled.Edit,
                label = s.sortCreated,
                subtitle = s.sortCreatedSubtitle,
                selected = sort == NotesSort.CREATED_DESC,
                onClick = {
                    onSortChange(NotesSort.CREATED_DESC)
                    onDismiss()
                }
            )

            SortViewOptionRow(
                icon = Icons.AutoMirrored.Filled.Sort,
                label = s.sortTitle,
                subtitle = s.sortTitleSubtitle,
                selected = sort == NotesSort.TITLE_ASC,
                onClick = {
                    onSortChange(NotesSort.TITLE_ASC)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun SortViewOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            androidx.compose.material3.RadioButton(
                selected = selected,
                onClick = onClick,
                colors = androidx.compose.material3.RadioButtonDefaults.colors(
                    selectedColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

/* =====================================================================
 *  List / Grid renderers
 * ===================================================================== */

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinearNoteList(
    pinned: List<NoteEntity>,
    others: List<NoteEntity>,
    filter: NotesFilter,
    linearListState: androidx.compose.foundation.lazy.LazyListState,
    isSelectionMode: Boolean,
    isSelected: (Long) -> Boolean,
    onClickNote: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
    onToggleSelected: (Long) -> Unit,
    onRestoreNote: (NoteEntity) -> Unit,
    onPermanentDeleteNote: (NoteEntity) -> Unit
) {
    val s = appStrings()
    val isTrash = filter == NotesFilter.TRASH
    LazyColumn(
        state = linearListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = AddButtonsClearance
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isTrash) {
            item(key = "trash_banner") {
                TrashInfoBanner()
            }
        }
        if (pinned.isNotEmpty()) {
            item(key = "section:pinned") {
                SectionHeader(s.pinnedSection, pinned.size)
            }
            items(items = pinned, key = { it.id }) { note ->
                NoteCard(
                    note = note,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected(note.id),
                    isTrash = isTrash,
                    onClick = { onClickNote(note.id) },
                    onLongClick = { onLongPress(note.id) },
                    onToggleSelected = { onToggleSelected(note.id) },
                    onRestore = { onRestoreNote(note) },
                    onPermanentDelete = { onPermanentDeleteNote(note) }
                )
            }
        }
        if (others.isNotEmpty()) {
            if (pinned.isNotEmpty()) {
                item(key = "section:others") {
                    SectionHeader(s.othersSection, others.size)
                }
            }
            items(items = others, key = { it.id }) { note ->
                NoteCard(
                    note = note,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected(note.id),
                    isTrash = isTrash,
                    onClick = { onClickNote(note.id) },
                    onLongClick = { onLongPress(note.id) },
                    onToggleSelected = { onToggleSelected(note.id) },
                    onRestore = { onRestoreNote(note) },
                    onPermanentDelete = { onPermanentDeleteNote(note) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StaggeredNotesGrid(
    pinned: List<NoteEntity>,
    others: List<NoteEntity>,
    filter: NotesFilter,
    staggeredGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    isSelectionMode: Boolean,
    isSelected: (Long) -> Boolean,
    onClickNote: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
    onToggleSelected: (Long) -> Unit,
    onRestoreNote: (NoteEntity) -> Unit,
    onPermanentDeleteNote: (NoteEntity) -> Unit
) {
    val s = appStrings()
    val isTrash = filter == NotesFilter.TRASH
    LazyVerticalStaggeredGrid(
        state = staggeredGridState,
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp, top = 8.dp, bottom = AddButtonsClearance
        ),
        verticalItemSpacing = 8.dp,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isTrash) {
            item(key = "trash_banner", span = StaggeredGridItemSpan.FullLine) {
                TrashInfoBanner()
            }
        }
        if (pinned.isNotEmpty()) {
            item(key = "section:pinned", span = StaggeredGridItemSpan.FullLine) {
                SectionHeader(s.pinnedSection, pinned.size)
            }
            items(items = pinned, key = { it.id }) { note ->
                NoteStaggeredCard(
                    note = note,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected(note.id),
                    isTrash = isTrash,
                    onClick = { onClickNote(note.id) },
                    onLongClick = { onLongPress(note.id) },
                    onToggleSelected = { onToggleSelected(note.id) },
                    onRestore = { onRestoreNote(note) },
                    onPermanentDelete = { onPermanentDeleteNote(note) }
                )
            }
        }
        if (others.isNotEmpty()) {
            if (pinned.isNotEmpty()) {
                item(key = "section:others", span = StaggeredGridItemSpan.FullLine) {
                    SectionHeader(s.othersSection, others.size)
                }
            }
            items(items = others, key = { it.id }) { note ->
                NoteStaggeredCard(
                    note = note,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected(note.id),
                    isTrash = isTrash,
                    onClick = { onClickNote(note.id) },
                    onLongClick = { onLongPress(note.id) },
                    onToggleSelected = { onToggleSelected(note.id) },
                    onRestore = { onRestoreNote(note) },
                    onPermanentDelete = { onPermanentDeleteNote(note) }
                )
            }
        }
    }
}

/* =====================================================================
 *  Helpers
 * ===================================================================== */

@Composable
private fun SyncStatusText(status: SyncStatus) {
    val text = when {
        status.syncing -> "Syncing..."
        status.error != null -> status.error
        status.lastSyncAgoMs == null -> null
        else -> {
            val ago = System.currentTimeMillis() - status.lastSyncAgoMs
            when {
                ago < 60_000L -> "Last sync: just now"
                ago < 60L * 60_000L -> "Last sync: ${ago / 60_000L}m ago"
                ago < 24L * 60L * 60_000L -> "Last sync: ${ago / (60L * 60_000L)}h ago"
                else -> "Last sync: a long time ago"
            }
        }
    } ?: return

    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Normal
    )
}

@Composable
private fun SectionHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/* ----------------------------------------------------------------------- *
 *  Empty states — drawn with `Canvas` in palette colors                   *
 * ----------------------------------------------------------------------- */

@Composable
private fun EmptyStateFor(
    filter: NotesFilter,
    searchQuery: String,
    isTrash: Boolean,
    modifier: Modifier = Modifier,
    /** Set for a guest: someone with a new phone needs a way to their notes. */
    onSignIn: (() -> Unit)? = null
) {
    val s = appStrings()
    val hasQuery = searchQuery.isNotBlank()
    val (heading, body, kind) = when {
        hasQuery -> Triple(
            s.emptySearchHeading,
            s.emptySearchBody,
            EmptyIllustrationKind.SEARCH
        )
        filter == NotesFilter.FAVORITES -> Triple(
            s.emptyFavoritesHeading,
            s.emptyFavoritesBody,
            EmptyIllustrationKind.FAVORITE
        )
        filter == NotesFilter.REMINDERS -> Triple(
            s.reminders.emptyHeading,
            s.reminders.emptyBody,
            EmptyIllustrationKind.NOTE
        )
        isTrash -> Triple(
            s.emptyTrashHeading,
            s.emptyTrashBody,
            EmptyIllustrationKind.TRASH
        )
        else -> Triple(
            s.emptyNotesHeading,
            s.emptyNotesBody,
            EmptyIllustrationKind.NOTE
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            EmptyIllustration(kind)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = heading,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (onSignIn != null && !hasQuery) {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onSignIn) { Text(s.haveAccountSignIn) }
        }
    }
}

/** Offered to a guest after the first note, see [com.example.notes.data.local.GuestStart]. */
@Composable
private fun SignInOfferCard(onSignIn: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val s = appStrings()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)) {
            Text(
                text = s.signInOfferTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(text = s.signInOfferBody, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onLater) { Text(s.signInOfferLater) }
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.Button(onClick = onSignIn) { Text(s.signIn) }
            }
        }
    }
}

private enum class EmptyIllustrationKind { NOTE, SEARCH, FAVORITE, TRASH }

@Composable
private fun EmptyIllustration(kind: EmptyIllustrationKind) {
    val outline = MaterialTheme.colorScheme.onPrimaryContainer
    val accent = MaterialTheme.colorScheme.primary
    when (kind) {
        EmptyIllustrationKind.NOTE -> {
            com.example.notes.ui.components.AnimatedEmptyNotes(
                size = 120.dp,
                accentColor = accent,
                outlineColor = outline
            )
        }
        EmptyIllustrationKind.SEARCH -> {
            com.example.notes.ui.components.AnimatedEmptySearch(
                size = 120.dp,
                accentColor = accent,
                outlineColor = outline
            )
        }
        EmptyIllustrationKind.TRASH -> {
            com.example.notes.ui.components.AnimatedEmptyTrash(
                size = 120.dp,
                outlineColor = outline
            )
        }
        EmptyIllustrationKind.FAVORITE -> {
            Canvas(modifier = Modifier.size(120.dp)) {
                drawFavoriteIllustration(accent, outline)
            }
        }
    }
}

private fun DrawScope.drawNoteIllustration(accent: Color, outline: Color) {
    val stroke = 4.dp.toPx()
    val w = size.width
    val h = size.height

    drawRoundedCard(
        fill = accent.copy(alpha = 0.30f),
        outlineColor = outline.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.32f, h * 0.18f),
        cardSize = Size(w * 0.62f, h * 0.78f),
        cornerRadius = 14.dp.toPx(),
        strokeWidth = stroke
    )
    drawRoundedCard(
        fill = Color.White,
        outlineColor = outline,
        topLeft = Offset(w * 0.18f, h * 0.30f),
        cardSize = Size(w * 0.62f, h * 0.62f),
        cornerRadius = 16.dp.toPx(),
        strokeWidth = stroke
    )

    val cx = w * 0.18f
    val cy = h * 0.30f
    val cw = w * 0.62f
    val lineWidths = listOf(0.75f, 0.55f, 0.30f)
    lineWidths.forEachIndexed { i, f ->
        val y = cy + (h * 0.62f) * (0.30f + i * 0.16f)
        drawLine(
            color = outline.copy(alpha = 0.65f),
            start = Offset(cx + cw * 0.12f, y),
            end = Offset(cx + cw * (0.12f + f), y),
            strokeWidth = 3.dp.toPx()
        )
    }
}

private fun DrawScope.drawSearchIllustration(accent: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val r = w * 0.30f
    val cx = w * 0.46f
    val cy = h * 0.46f

    drawCircle(color = Color.White, radius = r, center = Offset(cx, cy))
    drawCircle(
        color = outline, radius = r, center = Offset(cx, cy),
        style = Stroke(width = 4.dp.toPx())
    )
    drawLine(
        color = outline,
        start = Offset(cx + r * 0.7f, cy + r * 0.7f),
        end = Offset(cx + r * 1.45f, cy + r * 1.45f),
        strokeWidth = 5.dp.toPx()
    )

    val m = 4.dp.toPx()
    drawLine(
        color = accent,
        start = Offset(cx - m * 4, cy - m * 4),
        end = Offset(cx + m * 4, cy + m * 4),
        strokeWidth = 4.dp.toPx()
    )
    drawLine(
        color = accent,
        start = Offset(cx + m * 4, cy - m * 4),
        end = Offset(cx - m * 4, cy + m * 4),
        strokeWidth = 4.dp.toPx()
    )
}

private fun DrawScope.drawFavoriteIllustration(accent: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val outerR = w * 0.36f
    val innerR = w * 0.16f
    val pts = 5

    val path = Path()
    for (i in 0 until pts * 2) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = Math.PI / 2 + i * Math.PI / pts
        val px = cx + r * kotlin.math.cos(angle).toFloat()
        val py = cy - r * kotlin.math.sin(angle).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()

    drawPath(path, Color.White)
    drawPath(path, outline, style = Stroke(width = 4.dp.toPx()))
    drawCircle(
        color = accent.copy(alpha = 0.65f),
        radius = innerR * 0.45f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawTrashIllustration(accent: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val lidY = h * 0.32f
    val bodyTop = h * 0.42f
    val bodyBottom = h * 0.86f
    val lidW = w * 0.62f
    val lidX = (w - lidW) / 2f
    val bodyW = w * 0.50f
    val bodyX = (w - bodyW) / 2f

    drawRoundRect(
        color = outline,
        topLeft = Offset(lidX, lidY - 6.dp.toPx()),
        size = Size(lidW, 8.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(w / 2f - w * 0.10f, lidY - 18.dp.toPx()),
        size = Size(w * 0.20f, 8.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx())
    )

    drawLine(
        color = outline,
        start = Offset(bodyX, bodyTop),
        end = Offset(bodyX + bodyW, bodyTop),
        strokeWidth = 4.dp.toPx()
    )
    drawLine(
        color = outline,
        start = Offset(bodyX, bodyTop),
        end = Offset(bodyX + bodyW * 0.06f, bodyBottom),
        strokeWidth = 4.dp.toPx()
    )
    drawLine(
        color = outline,
        start = Offset(bodyX + bodyW, bodyTop),
        end = Offset(bodyX + bodyW * 0.94f, bodyBottom),
        strokeWidth = 4.dp.toPx()
    )
    drawLine(
        color = outline,
        start = Offset(bodyX + bodyW * 0.06f, bodyBottom),
        end = Offset(bodyX + bodyW * 0.94f, bodyBottom),
        strokeWidth = 4.dp.toPx()
    )

    val creases = listOf(0.32f, 0.50f, 0.68f)
    creases.forEach { f ->
        val x = bodyX + bodyW * f
        drawLine(
            color = outline.copy(alpha = 0.55f),
            start = Offset(x, bodyTop + 6.dp.toPx()),
            end = Offset(x, bodyBottom - 6.dp.toPx()),
            strokeWidth = 3.dp.toPx()
        )
    }

    drawCircle(
        color = accent.copy(alpha = 0.50f),
        radius = 14.dp.toPx(),
        center = Offset(w / 2f, h * 0.55f)
    )
}

private fun DrawScope.drawRoundedCard(
    fill: Color,
    outlineColor: Color,
    topLeft: Offset,
    cardSize: Size,
    cornerRadius: Float,
    strokeWidth: Float
) {
    drawRoundRect(
        color = fill,
        topLeft = topLeft,
        size = cardSize,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius)
    )
    drawRoundRect(
        color = outlineColor,
        topLeft = topLeft,
        size = cardSize,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        style = Stroke(width = strokeWidth)
    )
}

/* =====================================================================
 *  Pill search bar
 * ===================================================================== */

@Composable
private fun SearchPillField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onVoiceSearch: () -> Unit = {},
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        appStrings().searchNotesPlaceholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSubmit() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal
                ),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = appStrings().actions.clearSearch,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = onVoiceSearch) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = appStrings().search.voiceSearch,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
            )
        }
    }
}

@Composable
private fun HighlightedSearchResultsList(
    results: List<NoteEntity>,
    query: String,
    onClickNote: (Long) -> Unit
) {
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    val locale = LanguageManager.currentLocale

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(results, key = { it.id }) { note ->
            val cardBg = noteCardColor(note.backgroundColor)
            val onColor = noteCardOnColor(note.backgroundColor)
            val plainBody = remember(note.content) {
                com.example.notes.ui.edit.parseBlocksFromContent(note.content)
                    .filterIsInstance<com.example.notes.ui.edit.ContentBlock.TextBlock>()
                    .joinToString(" ") { it.text }
            }
            val snippet = remember(plainBody, query) {
                com.example.notes.util.buildMatchingSnippet(plainBody, query, maxChars = 140)
            }
            val firstImageUri = remember(note.imageUris, note.content) {
                val fromField = note.imageUris.split("|||").firstOrNull { it.isNotBlank() }
                fromField ?: com.example.notes.ui.edit.parseBlocksFromContent(note.content)
                    .filterIsInstance<com.example.notes.ui.edit.ContentBlock.ImageBlock>()
                    .firstOrNull()?.uri
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onClickNote(note.id) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val titleText = note.title.ifBlank { appStrings().untitled }
                        Text(
                            text = com.example.notes.util.highlightSearchMatches(
                                text = titleText,
                                query = query,
                                highlightBg = highlightBg,
                                highlightTextColor = highlightFg
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = onColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (snippet.isNotBlank()) {
                            Text(
                                text = com.example.notes.util.highlightSearchMatches(
                                    text = snippet,
                                    query = query,
                                    highlightBg = highlightBg,
                                    highlightTextColor = highlightFg
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = onColor.copy(alpha = 0.78f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = formatDateShort(note.updatedAt, locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = onColor.copy(alpha = 0.6f)
                            )
                            if (note.isLocked) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = appStrings().actions.lock.lockedNote,
                                    tint = onColor.copy(alpha = 0.6f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (note.isPinned) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (note.isFavorite) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF4B400),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (note.reminderAt != null) {
                                val overdue = note.reminderAt < System.currentTimeMillis()
                                Icon(
                                    imageVector = Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    if (firstImageUri != null) {
                        ThumbnailImage(
                            uriString = firstImageUri,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchChipsBar(
    selectedFilter: SearchTimeFilter,
    onSelectFilter: (SearchTimeFilter) -> Unit
) {
    val s = appStrings()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SearchTimeFilter.values().forEach { filter ->
            val isSelected = filter == selectedFilter
            val chipLabel = when (filter) {
                SearchTimeFilter.ALL -> s.filterAll
                SearchTimeFilter.TODAY -> s.filterToday
                SearchTimeFilter.THIS_WEEK -> s.filterThisWeek
                SearchTimeFilter.HAS_IMAGE -> s.filterHasImage
                SearchTimeFilter.STARRED -> s.search.starred
                SearchTimeFilter.PINNED -> s.search.pinned
            }
            Surface(
                onClick = { onSelectFilter(filter) },
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
            ) {
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchRecentView(
    history: List<String>,
    onSelectQuery: (String) -> Unit,
    onRemoveQuery: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val s = appStrings()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.recentSearches,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onClearAll) {
                    Text(
                        text = s.clearAll,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            history.forEach { query ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectQuery(query) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = query,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onRemoveQuery(query) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = appStrings().actions.removeSearch,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        Text(
            text = s.searchTips,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = s.searchTipsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.searchTipsBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/* =====================================================================
 *  Note cards — list & staggered grid
 * ===================================================================== */

@Composable
private fun NoteChecklistPreview(
    items: List<Pair<String, Boolean>>,
    onColor: Color,
    maxItems: Int = 4
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items.take(maxItems).forEach { (text, isDone) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (isDone) onColor.copy(alpha = 0.40f) else onColor.copy(alpha = 0.65f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        textDecoration = if (isDone) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None
                    ),
                    color = if (isDone) onColor.copy(alpha = 0.40f) else onColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (items.size > maxItems) {
            Text(
                text = appStrings().moreItemsCount(items.size - maxItems),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = onColor.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 18.dp, top = 2.dp)
            )
        }
    }
}

@Composable
private fun NoteCard(
    note: NoteEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isTrash: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelected: () -> Unit,
    onRestore: () -> Unit = {},
    onPermanentDelete: () -> Unit = {}
) {
    NoteCardContainer(
        note = note,
        isSelectionMode = isSelectionMode,
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick
    ) { onColor, firstImageUri, plainExcerpt, checklistItems ->
        Column(modifier = Modifier.padding(14.dp)) {
            NoteCardHeader(
                title = note.title,
                isLocked = note.isLocked,
                isPinned = note.isPinned,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                onColor = onColor,
                titleStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                pinIconSize = 16.dp,
                onToggleSelected = onToggleSelected
            )

            Spacer(Modifier.height(8.dp))

            if (checklistItems.isNotEmpty()) {
                NoteChecklistPreview(
                    items = checklistItems,
                    onColor = onColor,
                    maxItems = 4
                )
            } else if (firstImageUri != null) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThumbnailImage(
                        uriString = firstImageUri,
                        modifier = Modifier
                            .size(width = 52.dp, height = 58.dp)
                    )
                    Text(
                        text = plainExcerpt.ifBlank { if (note.isLocked) appStrings().actions.lock.lockedNoteText else appStrings().noContent },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = onColor.copy(alpha = 0.72f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = plainExcerpt.ifBlank { if (note.isLocked) appStrings().actions.lock.lockedNoteText else appStrings().noContent },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = onColor.copy(alpha = 0.72f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))

            NoteCardFooter(
                updatedAt = note.updatedAt,
                isFavorite = note.isFavorite,
                reminderAt = note.reminderAt,
                isSelectionMode = isSelectionMode,
                isTrash = isTrash,
                onRestore = onRestore,
                onPermanentDelete = onPermanentDelete,
                onColor = onColor,
                starSize = 14.dp
            )
        }
    }
}

@Composable
private fun NoteStaggeredCard(
    note: NoteEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isTrash: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelected: () -> Unit,
    onRestore: () -> Unit = {},
    onPermanentDelete: () -> Unit = {}
) {
    NoteCardContainer(
        note = note,
        isSelectionMode = isSelectionMode,
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick
    ) { onColor, firstImageUri, plainExcerpt, checklistItems ->
        Column(modifier = Modifier.padding(12.dp)) {
            NoteCardHeader(
                title = note.title,
                isLocked = note.isLocked,
                isPinned = note.isPinned,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                onColor = onColor,
                titleStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 2,
                pinIconSize = 14.dp,
                onToggleSelected = onToggleSelected
            )

            if (firstImageUri != null) {
                Spacer(Modifier.height(8.dp))
                ThumbnailImage(
                    uriString = firstImageUri,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            if (checklistItems.isNotEmpty()) {
                NoteChecklistPreview(
                    items = checklistItems,
                    onColor = onColor,
                    maxItems = 6
                )
            } else {
                Text(
                    text = plainExcerpt.ifBlank { if (note.isLocked) appStrings().actions.lock.lockedNoteText else appStrings().noContent },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = onColor.copy(alpha = 0.72f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))

            NoteCardFooter(
                updatedAt = note.updatedAt,
                isFavorite = note.isFavorite,
                reminderAt = note.reminderAt,
                isSelectionMode = isSelectionMode,
                isTrash = isTrash,
                onRestore = onRestore,
                onPermanentDelete = onPermanentDelete,
                onColor = onColor,
                starSize = 13.dp
            )
        }
    }
}

@Composable
private fun NoteCardContainer(
    note: NoteEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable (onColor: Color, firstImageUri: String?, plainExcerpt: String, checklistItems: List<Pair<String, Boolean>>) -> Unit
) {
    val cardColor = noteCardColor(note.backgroundColor)
    val onColor = noteCardOnColor(note.backgroundColor)
    val firstImageUri = remember(note.id, note.imageUris, note.content) {
        note.imageUris
            .substringBefore("|||")
            .takeIf { it.isNotBlank() && it != note.imageUris }
            ?: note.imageUris.takeIf { it.isNotBlank() && !it.contains("|||") }
            ?: extractFirstImageUriFromContent(note.content)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val plainExcerpt = remember(note.content) {
        val blocks = parseBlocksFromContent(note.content)
        val plain = blocksToPlainText(blocks)
        if (plain.isNotBlank()) {
            plain
        } else {
            val audioBlock = blocks.filterIsInstance<ContentBlock.AudioBlock>().firstOrNull()
            if (audioBlock != null) {
                val label = LanguageManager.currentStrings(context).voiceAudioNoteTitle
                "🎙 $label (${com.example.notes.ui.voice.formatVoiceDuration(audioBlock.durationMs)})"
            } else {
                ""
            }
        }
    }
    val checklistItems = remember(note.content) {
        val blocks = parseBlocksFromContent(note.content)
        val checkBlock = blocks.filterIsInstance<ContentBlock.TextBlock>().firstOrNull { it.isChecklist }
        if (checkBlock != null) {
            checkBlock.text.lines()
                .mapNotNull { rawLine ->
                    val trimmed = rawLine.trim()
                    if (trimmed.isEmpty()) return@mapNotNull null
                    val res = com.example.notes.ui.edit.RichDocumentAdapter.parseChecklistLine(trimmed)
                    val clean = res.cleanText.trim()
                    if (clean.isNotEmpty()) Pair(clean, res.checked) else null
                }
        } else {
            emptyList()
        }
    }

    val cardInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .bounceScale(cardInteractionSource, scaleDown = 0.97f)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = cardInteractionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor, contentColor = onColor),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected)
                MaterialTheme.colorScheme.primary
            else if (note.backgroundColor == 0)
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            else
                Color.Transparent
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content(onColor, firstImageUri, plainExcerpt, checklistItems)
    }
}

@Composable
private fun NoteCardHeader(
    title: String,
    isLocked: Boolean,
    isPinned: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onColor: Color,
    titleStyle: TextStyle,
    maxLines: Int,
    pinIconSize: androidx.compose.ui.unit.Dp,
    onToggleSelected: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        if (isLocked) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = appStrings().actions.lock.lockedNote,
                tint = onColor.copy(alpha = 0.72f),
                modifier = Modifier.padding(end = 6.dp, top = 2.dp).size(16.dp)
            )
        }
        Text(
            text = title.ifBlank { appStrings().untitled },
            style = titleStyle,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            color = onColor,
            modifier = Modifier.weight(1f)
        )
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Transparent
                    )
                    .then(
                        if (!isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        else Modifier
                    )
                    .clickable { onToggleSelected() },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = appStrings().actions.selected,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else if (isPinned) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = appStrings().actions.pinned,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(pinIconSize)
            )
        }
    }
}

@Composable
private fun NoteCardFooter(
    updatedAt: Long,
    isFavorite: Boolean,
    reminderAt: Long? = null,
    isSelectionMode: Boolean,
    isTrash: Boolean = false,
    onRestore: () -> Unit = {},
    onPermanentDelete: () -> Unit = {},
    onColor: Color,
    starSize: androidx.compose.ui.unit.Dp
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isTrash) {
            Text(
                text = appStrings().deleted30DaysLeft,
                style = MaterialTheme.typography.labelSmall,
                color = onColor.copy(alpha = 0.65f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onRestore,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = appStrings().actions.restore,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onPermanentDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = appStrings().deletePermanently,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            val locale = LanguageManager.currentLocale
            Text(
                text = formatDateShort(updatedAt, locale),
                style = MaterialTheme.typography.labelSmall,
                color = onColor.copy(alpha = 0.65f)
            )
            if (!isSelectionMode && (isFavorite || reminderAt != null)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (reminderAt != null) {
                        val isOverdue = reminderAt < System.currentTimeMillis()
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = appStrings().reminders.single,
                            tint = if (isOverdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(starSize)
                        )
                    }
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = appStrings().favoriteAction,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(starSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashInfoBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = appStrings().trashAutoDeleteBanner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SelectionActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.38f
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = Color.Transparent,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint.copy(alpha = alpha),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = alpha)
            )
        }
    }
}

private fun formatDateShort(ts: Long, locale: Locale = Locale.getDefault()): String {
    val fmt = SimpleDateFormat("MMM d", locale)
    return fmt.format(Date(ts))
}

private fun extractFirstImageUriFromContent(raw: String): String? {
    if (raw.isBlank()) return null
    val tokenIdx = raw.indexOf("\n|||IMG:")
    if (tokenIdx < 0) return null
    val uriStart = tokenIdx + "\n|||IMG:".length
    val endIdx = raw.indexOf("|||\n", uriStart)
    if (endIdx < 0) return null
    return raw.substring(uriStart, endIdx)
}

@Composable
private fun ThumbnailImage(uriString: String, modifier: Modifier = Modifier) {
    val bitmap = com.example.notes.ui.util.rememberLoadedImage(uriString)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/* =====================================================================
 *  Long-press bottom sheet
 * ===================================================================== */

@Composable
private fun NoteActionsSheet(
    note: NoteEntity,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    isTrashContext: Boolean
) {
    val s = appStrings()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp)
    ) {
        Text(
            text = note.title.ifBlank { s.untitled },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(16.dp))

        BottomSheetAction(
            icon = if (note.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
            label = if (note.isPinned) s.unpinAction else s.pinAction,
            onClick = onTogglePin
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BottomSheetAction(
            icon = if (note.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            label = if (note.isFavorite) s.removeFromFavorites else s.addToFavorites,
            onClick = onToggleFavorite
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BottomSheetAction(
            icon = Icons.Filled.Delete,
            label = if (isTrashContext) s.deletePermanently else s.moveToTrash,
            tint = MaterialTheme.colorScheme.error,
            onClick = onDelete
        )
    }
}

@Composable
private fun BottomSheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
        contentColor = tint
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Room the two stacked buttons take, for whatever else sits at the bottom. */
private val AddButtonsClearance = 160.dp

/** The microphone sets a reminder, + starts a text note; holding either shows the other kinds. */
@Composable
private fun SpeedDialFab(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
    onAddNote: () -> Unit,
    onAddChecklistNote: () -> Unit,
    onAddVoiceNote: () -> Unit,
    onAddImageNote: () -> Unit,
    onRemind: () -> Unit
) {
    val fabRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isExpanded) 45f else 0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.75f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "fab_rotation"
    )

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = isExpanded,
            enter = androidx.compose.animation.slideInVertically(
                initialOffsetY = { it },
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.8f,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                )
            ) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
            exit = androidx.compose.animation.slideOutVertically(
                targetOffsetY = { it },
                animationSpec = androidx.compose.animation.core.tween(200)
            ) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))
        ) {
            val s = appStrings()
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpeedDialMenuItem(
                    label = s.speedDialChecklist,
                    icon = Icons.Filled.CheckBox,
                    onClick = {
                        onDismiss()
                        onAddChecklistNote()
                    }
                )
                SpeedDialMenuItem(
                    label = s.speedDialImage,
                    icon = Icons.Filled.Image,
                    onClick = {
                        onDismiss()
                        onAddImageNote()
                    }
                )
                SpeedDialMenuItem(
                    label = s.speedDialVoice,
                    icon = Icons.Filled.Mic,
                    onClick = {
                        onDismiss()
                        onAddVoiceNote()
                    }
                )
            }
        }

        // A small button for writing, and below it the large one for speaking a reminder.
        Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) {
            RoundAddButton(
                size = 48.dp,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { if (isExpanded) onDismiss() else onAddNote() },
                onLongClick = onToggleExpand
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = appStrings().actions.newNote,
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(fabRotation)
                )
            }
        }

        RoundAddButton(
            size = 64.dp,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            onClick = {
                onDismiss()
                onRemind()
            },
            onLongClick = onToggleExpand
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = appStrings().reminders.voiceReminder,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun RoundAddButton(
    size: androidx.compose.ui.unit.Dp,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Surface(
        shape = CircleShape,
        color = color,
        contentColor = contentColor,
        shadowElevation = 6.dp,
        tonalElevation = 6.dp,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = appStrings().actions.moreOptions,
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun SpeedDialMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
        modifier = Modifier
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(end = 6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 3.dp,
            modifier = Modifier.padding(end = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shadowElevation = 4.dp,
            tonalElevation = 4.dp,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
