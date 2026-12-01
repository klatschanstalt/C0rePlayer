package com.c0replayer.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.LocalC0reColorScheme
import com.c0replayer.core.designsystem.theme.LocalC0reMotion
import com.c0replayer.core.designsystem.theme.LocalC0reShapes
import kotlinx.coroutines.launch

/** Vergrößerung eines fokussierten Elements (D-Pad/TV). */
const val FOCUS_SCALE = 1.05f

/**
 * Sichtbarer Fokus für D-Pad/Tastatur/TV: Rahmen in `primary` und leichtes Vergrößern mit Feder.
 * Muss in der Modifier-Kette **vor** dem fokussierbaren Element (z. B. `clickable`) stehen.
 * Bei reduzierter Bewegung erscheint nur der Rahmen – ohne Skalierung und ohne Animation.
 *
 * Umgesetzt als `Modifier.Node`: Fokuswechsel und Animationen laufen in der Layout-/Draw-Phase,
 * es findet keine Recomposition statt.
 */
fun Modifier.c0reFocusIndication(
    shape: Shape? = null,
    borderWidth: Dp = 3.dp,
    focusedScale: Float = FOCUS_SCALE,
): Modifier = this then FocusIndicationElement(shape, borderWidth, focusedScale)

internal data class FocusIndicationElement(
    val shape: Shape?,
    val borderWidth: Dp,
    val focusedScale: Float,
) : ModifierNodeElement<FocusIndicationNode>() {
    override fun create() = FocusIndicationNode(shape, borderWidth, focusedScale)

    override fun update(node: FocusIndicationNode) {
        node.update(shape, borderWidth, focusedScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "c0reFocusIndication"
        properties["shape"] = shape
        properties["borderWidth"] = borderWidth
        properties["focusedScale"] = focusedScale
    }
}

internal class FocusIndicationNode(
    private var shape: Shape?,
    private var borderWidth: Dp,
    private var focusedScale: Float,
) : Modifier.Node(),
    FocusEventModifierNode,
    LayoutModifierNode,
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private val scaleAnim = Animatable(1f)
    private val borderAlpha = Animatable(0f)
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        val now = focusState.isFocused || focusState.hasFocus
        if (now == focused) return
        focused = now
        animateToFocus()
    }

    fun update(shape: Shape?, borderWidth: Dp, focusedScale: Float) {
        val scaleChanged = this.focusedScale != focusedScale
        this.shape = shape
        this.borderWidth = borderWidth
        this.focusedScale = focusedScale
        if (scaleChanged && focused) animateToFocus()
        invalidateDraw()
    }

    private fun animateToFocus() {
        val motion = currentValueOf(LocalC0reMotion)
        val targetScale = if (focused && !motion.reducedMotion) focusedScale else 1f
        val targetAlpha = if (focused) 1f else 0f
        coroutineScope.launch {
            if (motion.reducedMotion) {
                scaleAnim.snapTo(targetScale)
                borderAlpha.snapTo(targetAlpha)
            } else {
                launch { scaleAnim.animateTo(targetScale, motion.emphasized()) }
                launch { borderAlpha.animateTo(targetAlpha, motion.standard()) }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = borderAlpha.value
        val stroke = borderWidth.toPx()
        if (alpha <= 0f || stroke <= 0f) return
        val color = currentValueOf(LocalC0reColorScheme).primary
        val resolvedShape = shape ?: currentValueOf(LocalC0reShapes).medium
        // Wie Modifier.border: Strich vollständig innerhalb der Grenzen (um die halbe Breite eingerückt).
        val inset = stroke / 2f
        val outline = resolvedShape.createOutline(
            Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
            layoutDirection,
            this,
        )
        // Der Rahmen liegt außerhalb der Skalierungs-Ebene des Inhalts und wird daher mitskaliert.
        scale(scaleAnim.value) {
            translate(inset, inset) {
                drawOutline(outline, color = color.copy(alpha = alpha), style = Stroke(width = stroke))
            }
        }
    }
}
