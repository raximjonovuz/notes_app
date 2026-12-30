package com.example.notes.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings

/* -----------------------------------------------------------------------
 * Color swatches
 * --------------------------------------------------------------------- */

@Composable
internal fun ColorPickerSheet(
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
                    contentDescription = appStrings().actions.selected,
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
