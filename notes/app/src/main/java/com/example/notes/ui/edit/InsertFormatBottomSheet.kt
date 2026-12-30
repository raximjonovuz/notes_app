package com.example.notes.ui.edit

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings

/* =====================================================================
 *  Insert & Format bottom sheet (Screen 16)
 * ===================================================================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InsertFormatBottomSheet(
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
