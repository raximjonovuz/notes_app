package com.example.notes.ui.notes

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.edit.blocksToPlainText
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.notesHeaderBackground
import java.util.Locale

enum class ViewMode { LINEAR, GRID }

/* =====================================================================
 *  Screen
 * ===================================================================== */

private const val SIGN_IN_OFFER_DELAY_MS = 800L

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

    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    val isInitialLoading = !loaded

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
                    if (isInitialLoading) {
                        // Nothing for the few milliseconds the database takes.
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

        // Slides up over the add buttons a moment after the list is shown.
        val showOffer = offerSignIn && entryNotice == null && !sessionExpired && !isInitialLoading &&
            !isSearchActive && !isSelectionMode &&
            com.example.notes.ui.lock.pinResetNotice(activeUserId) == null
        var offerRaised by remember { mutableStateOf(false) }
        LaunchedEffect(showOffer) {
            if (showOffer) kotlinx.coroutines.delay(SIGN_IN_OFFER_DELAY_MS)
            offerRaised = showOffer
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = offerRaised && showOffer,
            enter = androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(450),
                initialOffsetY = { it }
            ) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) +
                androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            SignInOfferCard(
                onSignIn = onRequireSignIn,
                onLater = {
                    com.example.notes.data.local.GuestStart.dismissSignInOffer(context, noteCount)
                    signInOfferDismissed = true
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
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
