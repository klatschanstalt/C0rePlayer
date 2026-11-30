package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.c0replayer.core.designsystem.haptics.C0reHaptics
import com.c0replayer.core.designsystem.theme.C0reTheme

/**
 * Federndes Eindrücken beim Drücken. [interactionSource] muss dieselbe Quelle sein, die das
 * `clickable`/`selectable` desselben Elements nutzt. Optional leichtes haptisches Feedback beim Drücken.
 * Bei reduzierter Bewegung keine Skalierung.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float? = null,
    haptics: C0reHaptics? = null,
): Modifier = composed {
    val motion = C0reTheme.motion
    val pressed by interactionSource.collectIsPressedAsState()
    if (haptics != null) {
        LaunchedEffect(pressed) { if (pressed) haptics.tick() }
    }
    val target = if (pressed && !motion.reducedMotion) pressedScale ?: motion.pressedScale else 1f
    val scale by animateFloatAsState(target, animationSpec = motion.spatial(), label = "c0rePressScale")
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
