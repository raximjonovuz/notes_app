package com.example.notes.ui.edit

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.util.rememberLoadedImage

/** Taller pictures (screenshots) are cut, so that one does not fill the whole screen. */
private const val TALLEST = 4f / 5f
private const val WIDEST = 3f

internal fun shownAspectRatio(width: Int, height: Int): Float =
    if (width <= 0 || height <= 0) 4f / 3f else (width.toFloat() / height).coerceIn(TALLEST, WIDEST)

/** A picture between the paragraphs of a note: as wide as the text, in its own shape. */
@Composable
internal fun InlineImage(
    uriString: String,
    onTap: () -> Unit,
    onRemove: () -> Unit,
    /** The upload gave up: say so and offer another try. */
    uploadFailed: Boolean = false,
    onRetryUpload: () -> Unit = {}
) {
    val bitmap = rememberLoadedImage(uriString)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                // A tiny picture stretched over the whole width would be a blur.
                .widthIn(max = bitmap?.width?.coerceAtLeast(160)?.dp ?: 4000.dp)
                .fillMaxWidth()
                .aspectRatio(bitmap?.let { shownAspectRatio(it.width, it.height) } ?: (4f / 3f))
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape)
                .clickable(onClick = onTap)
        ) {
            Crossfade(targetState = bitmap, label = "note image") { loaded ->
                if (loaded != null) {
                    Image(
                        bitmap = loaded,
                        contentDescription = appStrings().imageSingular,
                        modifier = Modifier.fillMaxSize(),
                        // The top of a long screenshot says more than its middle.
                        alignment = if (loaded.height > loaded.width * 1.6f) Alignment.TopCenter else Alignment.Center,
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            // 48 dp to touch, 28 dp to see.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = appStrings().actions.removeImage,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (uploadFailed) UploadFailedNotice(onRetryUpload)
    }
}

@Composable
private fun UploadFailedNotice(onRetry: () -> Unit) {
    val s = appStrings()
    val color = MaterialTheme.colorScheme.onErrorContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            text = s.imageUploadFailedBanner,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        TextButton(onClick = onRetry) { Text(s.retryAction, color = color) }
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** How far a picture may be moved at [zoom] without leaving an empty edge. */
internal fun keepInside(offset: Offset, zoom: Float, size: IntSize): Offset {
    val x = size.width * (zoom - 1f) / 2f
    val y = size.height * (zoom - 1f) / 2f
    return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
}

/** The whole picture. Pinch or double tap to zoom, one tap closes. */
@Composable
internal fun FullScreenImageViewer(uriString: String, onClose: () -> Unit) {
    val bitmap = rememberLoadedImage(uriString)
    var zoom by remember(uriString) { mutableFloatStateOf(1f) }
    var offset by remember(uriString) { mutableStateOf(Offset.Zero) }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uriString) {
                    detectTapGestures(
                        onTap = { onClose() },
                        onDoubleTap = { tap ->
                            if (zoom > 1f) {
                                zoom = 1f
                                offset = Offset.Zero
                            } else {
                                zoom = DOUBLE_TAP_ZOOM
                                val fromCenter = Offset(size.width / 2f, size.height / 2f) - tap
                                offset = keepInside(fromCenter * (zoom - 1f), zoom, size)
                            }
                        }
                    )
                }
                .pointerInput(uriString) {
                    detectTransformGestures { centroid, pan, change, _ ->
                        val next = (zoom * change).coerceIn(1f, MAX_ZOOM)
                        // The point between the fingers stays between them.
                        val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                        val moved = fromCenter - (fromCenter - offset) * (next / zoom) + pan
                        zoom = next
                        offset = keepInside(moved, next, size)
                    }
                }
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = appStrings().actions.fullScreenImage,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offset.x
                            translationY = offset.y
                        },
                    contentScale = ContentScale.Fit
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = appStrings().back,
                    tint = Color.White
                )
            }
        }
    }
}
