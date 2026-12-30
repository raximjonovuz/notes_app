package com.example.notes.ui.splash

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.example.notes.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val MicSize = 96.dp
/** The mic button of the list, and its distance from the corner. */
private val ButtonSize = 64.dp
private val ButtonMargin = 16.dp
/** A dot of the microphone: where it comes from and where in the circle it lands. */
private class Dot(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val late: Float,
    val radius: Float
)

/** Positions relative to the centre, in radii of the microphone. */
private fun dots(): List<Dot> {
    val random = Random(7)
    return List(220) {
        val from = random.nextFloat() * 2 * PI.toFloat()
        val far = 2.5f + random.nextFloat() * 4f
        val to = random.nextFloat() * 2 * PI.toFloat()
        // The square root spreads the dots evenly over the circle.
        val inside = sqrt(random.nextFloat()) * 0.94f
        Dot(
            fromX = cos(from) * far,
            fromY = sin(from) * far,
            toX = cos(to) * inside,
            toY = sin(to) * inside,
            late = random.nextFloat() * 0.35f,
            radius = 0.03f + random.nextFloat() * 0.05f
        )
    }
}

/**
 * The opening scene: on the plain background of the system splash the
 * microphone gathers from dots, above the studio's signature, and then
 * slides to where the mic button of the list is.
 */
@Composable
fun SplashScreen(
    onTimeout: () -> Unit
) {
    val done by rememberUpdatedState(onTimeout)
    val gather = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val wave = remember { Animatable(0f) }
    val flight = remember { Animatable(0f) }
    val particles = remember { dots() }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { gather.animateTo(1f, tween(750, easing = LinearEasing)) }
            launch { name.animateTo(1f, tween(300, delayMillis = 500)) }
        }
        wave.animateTo(1f, tween(450, easing = LinearOutSlowInEasing))
        coroutineScope {
            launch { name.animateTo(0f, tween(150)) }
            launch { flight.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        }
        done()
    }

    val primary = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // A tap skips the scene.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { done() }
    ) {
        val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // The mic appears solid as the last dots arrive.
        val solid = ((gather.value - 0.75f) / 0.25f).coerceIn(0f, 1f)
        // Everything but the microphone leaves as it flies away.
        val staying = 1f - flight.value

        // Who made the app, signed at the foot of the screen.
        val grey = MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navigationBar + 24.dp)
                .graphicsLayer { alpha = gather.value * staying }
        ) {
            Image(
                painter = painterResource(R.drawable.studio),
                contentDescription = null,
                colorFilter = ColorFilter.tint(grey),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text("RAXIMJONOV", style = MaterialTheme.typography.labelLarge, letterSpacing = 3.sp, color = grey)
            Text("STUDIO", style = MaterialTheme.typography.labelSmall, letterSpacing = 4.sp, color = grey)
        }

        Text(
            text = "Smart Notes",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 92.dp)
                .graphicsLayer { alpha = name.value }
        )

        if (solid < 1f) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = MicSize.toPx() / 2
                for (dot in particles) {
                    val own = ((gather.value - dot.late) / (1f - dot.late)).coerceIn(0f, 1f)
                    if (own == 0f) continue
                    val eased = FastOutSlowInEasing.transform(own)
                    val x = dot.fromX + (dot.toX - dot.fromX) * eased
                    val y = dot.fromY + (dot.toY - dot.fromY) * eased
                    drawCircle(
                        color = primary,
                        radius = dot.radius * radius,
                        center = Offset(center.x + x * radius, center.y + y * radius),
                        alpha = own * (1f - solid)
                    )
                }
            }
        }

        Box(
            Modifier
                .align(Alignment.Center)
                .size(MicSize)
                .graphicsLayer {
                    val scale = 1f + wave.value * 1.1f
                    scaleX = scale
                    scaleY = scale
                    alpha = if (wave.value == 0f) 0f else 1f - wave.value
                }
                .border(3.dp, primary, CircleShape)
        )

        val size = lerp(MicSize, ButtonSize, flight.value)
        Surface(
            shape = CircleShape,
            color = primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = lerp(0.dp, 6.dp, flight.value),
            modifier = Modifier
                // Positions of the top left corner of the circle.
                .offset(
                    lerp((maxWidth - MicSize) / 2, maxWidth - ButtonMargin - ButtonSize, flight.value),
                    lerp((maxHeight - MicSize) / 2, maxHeight - navigationBar - ButtonMargin - ButtonSize, flight.value)
                )
                .size(size)
                .graphicsLayer { alpha = solid }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(lerp(45.dp, 30.dp, flight.value))
                )
            }
        }

    }
}
