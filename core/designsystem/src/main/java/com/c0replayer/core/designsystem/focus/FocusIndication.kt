package com.c0replayer.core.designsystem.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Vergrößerung eines fokussierten Elements (D-Pad/TV). */
const val FOCUS_SCALE = 1.05f

/**
 * Sichtbarer Fokus für D-Pad/Tastatur/TV: Rahmen in `primary` und leichtes Vergrößern mit Feder.
 * Muss in der Modifier-Kette **vor** dem fokussierbaren Element (z. B. `clickable`) stehen.
 * Bei reduzierter Bewegung erscheint nur der Rahmen – ohne Skalierung und ohne Animation.
 */
fun Modifier.c0reFocusIndication(
    shape: Shape? = null,
    borderWidth: Dp = 3.dp,
    focusedScale: Float = FOCUS_SCALE,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val motion = C0reTheme.motion
    val color = MaterialTheme.colorScheme.primary
    val resolvedShape = shape ?: MaterialTheme.shapes.medium
    val targetScale = if (focused && !motion.reducedMotion) focusedScale else 1f
    val scale by animateFloatAsState(targetScale, animationSpec = motion.emphasized(), label = "c0reFocusScale")
    // Als State (nicht per `by`) gehalten und erst in der Draw-Phase gelesen: die Rahmen-Animation zeichnet nur neu,
    // statt jedes fokussierbare Element pro Frame neu zu komponieren.
    val borderAlpha = animateFloatAsState(if (focused) 1f else 0f, animationSpec = motion.standard(), label = "c0reFocusBorder")
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithCache {
            // Wie Modifier.border: Strich vollständig innerhalb der Grenzen (um die halbe Breite eingerückt).
            val stroke = borderWidth.toPx()
            val inset = stroke / 2f
            val outline = resolvedShape.createOutline(
                Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
                layoutDirection,
                this,
            )
            onDrawWithContent {
                drawContent()
                val alpha = borderAlpha.value
                if (alpha > 0f && stroke > 0f) {
                    translate(inset, inset) {
                        drawOutline(outline, color = color.copy(alpha = alpha), style = Stroke(width = stroke))
                    }
                }
            }
        }
}
