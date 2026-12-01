package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import com.c0replayer.core.designsystem.haptics.C0reHaptics
import com.c0replayer.core.designsystem.theme.LocalC0reMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Federndes Eindrücken beim Drücken. [interactionSource] muss dieselbe Quelle sein, die das
 * `clickable`/`selectable` desselben Elements nutzt. Optional leichtes haptisches Feedback beim Drücken.
 * Bei reduzierter Bewegung keine Skalierung.
 *
 * Umgesetzt als `Modifier.Node` (Skalierung in der Layout-Ebene, keine Recomposition beim Drücken).
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float? = null,
    haptics: C0reHaptics? = null,
): Modifier = this then PressScaleElement(interactionSource, pressedScale, haptics)

internal data class PressScaleElement(
    val interactionSource: InteractionSource,
    val pressedScale: Float?,
    val haptics: C0reHaptics?,
) : ModifierNodeElement<PressScaleNode>() {
    override fun create() = PressScaleNode(interactionSource, pressedScale, haptics)

    override fun update(node: PressScaleNode) {
        node.update(interactionSource, pressedScale, haptics)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressScale"
        properties["interactionSource"] = interactionSource
        properties["pressedScale"] = pressedScale
        properties["haptics"] = haptics
    }
}

internal class PressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float?,
    private var haptics: C0reHaptics?,
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {

    private val scale = Animatable(1f)
    private var collectJob: Job? = null
    private var pressed = false

    override fun onAttach() {
        startCollecting()
    }

    fun update(interactionSource: InteractionSource, pressedScale: Float?, haptics: C0reHaptics?) {
        this.pressedScale = pressedScale
        this.haptics = haptics
        if (this.interactionSource != interactionSource) {
            this.interactionSource = interactionSource
            pressed = false
            coroutineScope.launch { scale.snapTo(1f) }
            startCollecting()
        }
    }

    private fun startCollecting() {
        collectJob?.cancel()
        collectJob = coroutineScope.launch {
            val presses = mutableListOf<PressInteraction.Press>()
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses.add(interaction)
                    is PressInteraction.Release -> presses.remove(interaction.press)
                    is PressInteraction.Cancel -> presses.remove(interaction.press)
                }
                val now = presses.isNotEmpty()
                if (now != pressed) {
                    pressed = now
                    onPressedChanged(now)
                }
            }
        }
    }

    private fun onPressedChanged(isPressed: Boolean) {
        if (isPressed) haptics?.tick()
        val motion = currentValueOf(LocalC0reMotion)
        val target = if (isPressed && !motion.reducedMotion) pressedScale ?: motion.pressedScale else 1f
        coroutineScope.launch {
            if (motion.reducedMotion) {
                scale.snapTo(target)
            } else {
                scale.animateTo(target, motion.spatial())
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale.value
                scaleY = scale.value
            }
        }
    }
}
