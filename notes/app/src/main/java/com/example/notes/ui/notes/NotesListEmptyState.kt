package com.example.notes.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings

/* ----------------------------------------------------------------------- *
 *  Empty states — drawn with `Canvas` in palette colors                   *
 * ----------------------------------------------------------------------- */

@Composable
internal fun EmptyStateFor(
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
