package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Dauer eines Shimmer-Durchlaufs. */
private const val SHIMMER_DURATION_MS = 1300

/**
 * Platzhalter-Fläche während des Ladens. Bei [visible] = false bleibt der Inhalt unverändert.
 * [animated] = null folgt der Systemeinstellung: bei reduzierter Bewegung statisch (kein Shimmer).
 */
fun Modifier.skeleton(
    visible: Boolean = true,
    shape: Shape? = null,
    animated: Boolean? = null,
): Modifier = if (!visible) this else composed {
    val motion = C0reTheme.motion
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainerHighest
    val highlight = if (C0reTheme.glass.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
    val resolvedShape = shape ?: MaterialTheme.shapes.small
    val shimmer = animated ?: !motion.reducedMotion
    val progress = if (shimmer) {
        val transition = rememberInfiniteTransition(label = "c0reSkeleton")
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_DURATION_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "c0reSkeletonProgress",
        ).value
    } else {
        null
    }
    this
        .clearAndSetSemantics { }
        .clip(resolvedShape)
        .background(base)
        .drawWithContent {
            // Inhalt wird bewusst nicht gezeichnet: das Skeleton ersetzt ihn visuell.
            if (progress != null) {
                val width = size.width
                val start = width * progress
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, highlight, Color.Transparent),
                        start = Offset(start - width / 2f, 0f),
                        end = Offset(start + width / 2f, size.height),
                    ),
                )
            }
        }
}

/** Freistehender Skeleton-Block (Größe über [modifier]). */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    animated: Boolean? = null,
) {
    Box(modifier = modifier.skeleton(shape = shape, animated = animated))
}
