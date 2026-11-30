package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.translate
import com.c0replayer.core.designsystem.glass.rememberGlassCapability
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val AMBIENT_CYCLE_MS = 48_000
private const val TWO_PI = 6.2831855f

/**
 * Dezente, langsam driftende Blau-Lichtflächen hinter dem Inhalt (reine Brush-Verläufe, keine Bitmaps).
 * Statisch bei reduzierter Bewegung und auf Low-RAM-Geräten. Der Inhalt liegt darüber.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val capability = rememberGlassCapability()
    val animate = !C0reTheme.motion.reducedMotion && !capability.lowRamDevice
    val phase: State<Float> = if (animate) {
        rememberInfiniteTransition(label = "c0reAmbient").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(AMBIENT_CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "c0reAmbientPhase",
        )
    } else {
        remember { mutableFloatStateOf(0.15f) }
    }
    val dark = C0reTheme.glass.isDark
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier.drawWithCache {
            val radius = min(size.width, size.height).coerceAtLeast(1f) * 0.85f
            val a = if (dark) 0.30f else 0.34f
            val first = Brush.radialGradient(
                listOf((if (dark) C0reBrand.Royal else C0reBrand.Sky).copy(alpha = a), C0reBrand.Royal.copy(alpha = 0f)),
                center = Offset.Zero,
                radius = radius,
            )
            val second = Brush.radialGradient(
                listOf((if (dark) C0reBrand.DeepBlue else C0reBrand.Azure).copy(alpha = a * 0.8f), C0reBrand.DeepBlue.copy(alpha = 0f)),
                center = Offset.Zero,
                radius = radius * 1.1f,
            )
            val third = Brush.radialGradient(
                listOf((if (dark) C0reBrand.Azure else C0reBrand.Ice).copy(alpha = a * 0.5f), C0reBrand.Azure.copy(alpha = 0f)),
                center = Offset.Zero,
                radius = radius * 0.8f,
            )
            onDrawBehind {
                drawRect(background)
                val t = phase.value * TWO_PI
                val w = size.width
                val h = size.height
                translate(left = w * (0.2f + 0.10f * cos(t)), top = h * (0.15f + 0.08f * sin(t))) { drawCircle(first, radius = radius) }
                translate(left = w * (0.85f + 0.08f * sin(t * 1f + 1.7f)), top = h * (0.55f + 0.10f * cos(t + 0.9f))) { drawCircle(second, radius = radius * 1.1f) }
                translate(left = w * (0.45f + 0.12f * sin(t + 3.1f)), top = h * (0.95f + 0.05f * cos(t + 2.2f))) { drawCircle(third, radius = radius * 0.8f) }
            }
        },
        content = content,
    )
}
