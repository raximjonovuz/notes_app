package com.example.notes.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.i18n.appStrings

/* =====================================================================
 *  List / Grid renderers
 * ===================================================================== */

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LinearNoteList(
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
internal fun StaggeredNotesGrid(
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
