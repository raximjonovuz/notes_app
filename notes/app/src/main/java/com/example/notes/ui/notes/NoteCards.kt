package com.example.notes.ui.notes

import com.example.notes.ui.theme.bounceScale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.edit.blocksToPlainText
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.noteCardColor
import com.example.notes.ui.theme.noteCardOnColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
internal fun NoteCard(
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
internal fun NoteStaggeredCard(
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

internal fun formatDateShort(ts: Long, locale: Locale = Locale.getDefault()): String {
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
internal fun ThumbnailImage(uriString: String, modifier: Modifier = Modifier) {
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
