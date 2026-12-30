package com.example.notes.ui.edit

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.ui.i18n.appStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorToolbar(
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
                tooltip = appStrings().actions.addImage,
                onClick = onAddImage
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = appStrings().actions.addImage,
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
                tooltip = appStrings().actions.backgroundColor,
                onClick = onBackgroundColorClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatColorFill,
                    contentDescription = appStrings().actions.backgroundColor,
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
                tooltip = appStrings().actions.textColor,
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
                tooltip = appStrings().actions.bold,
                active = isBoldActive,
                onClick = onBoldClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatBold,
                    contentDescription = appStrings().actions.bold,
                    tint = if (isBoldActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = appStrings().actions.italic,
                active = isItalicActive,
                onClick = onItalicClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatItalic,
                    contentDescription = appStrings().actions.italic,
                    tint = if (isItalicActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = appStrings().actions.underline,
                active = isUnderlineActive,
                onClick = onUnderlineClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatUnderlined,
                    contentDescription = appStrings().actions.underline,
                    tint = if (isUnderlineActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            FloatingToolbarButton(
                tooltip = appStrings().actions.strikethrough,
                active = isStrikethroughActive,
                onClick = onStrikethroughClick
            ) {
                Icon(
                    imageVector = Icons.Filled.FormatStrikethrough,
                    contentDescription = appStrings().actions.strikethrough,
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
                            text = appStrings().actions.fontSize,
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
                tooltip = appStrings().actions.checklist,
                active = isChecklistActive,
                onClick = onToggleChecklist
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckBox,
                    contentDescription = appStrings().actions.checklist,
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
 * Toolbar / swatches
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
