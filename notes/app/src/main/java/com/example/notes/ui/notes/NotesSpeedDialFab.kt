package com.example.notes.ui.notes

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings

/** Room the two stacked buttons take, for whatever else sits at the bottom. */
internal val AddButtonsClearance = 160.dp

/** The microphone sets a reminder, + starts a text note; holding either shows the other kinds. */
@Composable
internal fun SpeedDialFab(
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
