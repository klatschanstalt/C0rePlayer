package com.c0replayer.feature.playerui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.c0replayer.core.player.display.DisplayModeInfo
import com.c0replayer.core.player.display.FrameRateMatcher
import com.c0replayer.feature.playerui.gesture.findActivity

/**
 * Echter Display-Moduswechsel passend zur Bildrate (Einstellung „Bildwiederholrate: immer“, v. a. Android TV).
 * Setzt `preferredDisplayModeId` des Fensters, solange der Player sichtbar ist, und gibt ihn beim Verlassen
 * wieder frei. Die Auflösung bleibt unverändert; nur die Bildwiederholrate wird angepasst.
 */
@Composable
fun DisplayModeMatcher(frameRate: Float, enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, frameRate, enabled) {
        val window = view.context.findActivity()?.window
        val display = view.display
        if (window != null && display != null && enabled && frameRate > 0f) {
            val current = display.mode
            val modes = display.supportedModes.map { DisplayModeInfo(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
            val target = FrameRateMatcher.pick(
                modes = modes,
                current = DisplayModeInfo(current.modeId, current.physicalWidth, current.physicalHeight, current.refreshRate),
                videoFps = frameRate,
            )
            if (target != null) {
                window.attributes = window.attributes.apply { preferredDisplayModeId = target }
            }
        }
        onDispose {
            if (window != null && window.attributes.preferredDisplayModeId != 0) {
                window.attributes = window.attributes.apply { preferredDisplayModeId = 0 }
            }
        }
    }
}
