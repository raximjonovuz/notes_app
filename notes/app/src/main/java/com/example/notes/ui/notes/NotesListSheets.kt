package com.example.notes.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.i18n.appStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortViewBottomSheet(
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
 *  Long-press bottom sheet
 * ===================================================================== */

@Composable
internal fun NoteActionsSheet(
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
