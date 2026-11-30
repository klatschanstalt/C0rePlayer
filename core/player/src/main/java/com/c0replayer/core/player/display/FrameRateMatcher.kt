package com.c0replayer.core.player.display

import kotlin.math.abs
import kotlin.math.roundToInt

/** Plattformunabhängige Sicht auf einen `Display.Mode`. */
data class DisplayModeInfo(val id: Int, val width: Int, val height: Int, val refreshRate: Float)

/**
 * Wählt den Display-Modus, dessen Bildwiederholrate am besten zur Bildrate des Videos passt – ohne die
 * Auflösung zu ändern. Bevorzugt wird ein exaktes Vielfaches (23,976 fps → 23,976/47,952/119,88 Hz); erst
 * danach ein fast passendes (23,976 fps → 24 Hz, 0,1 % Abweichung). Unter den Treffern gewinnt das
 * kleinste Vielfache (weniger Wiederholungen je Bild). `null`, wenn der aktuelle Modus schon passt oder
 * keiner passt.
 */
object FrameRateMatcher {

    fun pick(modes: List<DisplayModeInfo>, current: DisplayModeInfo, videoFps: Float): Int? {
        if (videoFps < MIN_FPS || videoFps > MAX_FPS) return null
        val sameSize = modes.filter { it.width == current.width && it.height == current.height }
        if (sameSize.isEmpty()) return null
        val best = bestMatch(sameSize, videoFps, STRICT_TOLERANCE) ?: bestMatch(sameSize, videoFps, LOOSE_TOLERANCE) ?: return null
        if (matches(current.refreshRate, videoFps, STRICT_TOLERANCE) && multiple(current.refreshRate, videoFps) <= multiple(best.refreshRate, videoFps)) {
            return null
        }
        return best.id.takeIf { it != current.id }
    }

    private fun bestMatch(modes: List<DisplayModeInfo>, fps: Float, tolerance: Float): DisplayModeInfo? =
        modes.filter { matches(it.refreshRate, fps, tolerance) }
            .minWithOrNull(compareBy<DisplayModeInfo> { multiple(it.refreshRate, fps) }.thenBy { abs(ratioError(it.refreshRate, fps)) })

    private fun matches(refreshRate: Float, fps: Float, tolerance: Float): Boolean =
        multiple(refreshRate, fps) >= 1 && abs(ratioError(refreshRate, fps)) <= tolerance

    private fun multiple(refreshRate: Float, fps: Float): Int = (refreshRate / fps).roundToInt()

    /** Relative Abweichung von einem ganzzahligen Vielfachen. */
    private fun ratioError(refreshRate: Float, fps: Float): Float {
        val ratio = refreshRate / fps
        return (ratio - ratio.roundToInt()) / ratio.roundToInt().coerceAtLeast(1)
    }

    private const val MIN_FPS = 10f
    private const val MAX_FPS = 121f
    private const val STRICT_TOLERANCE = 0.0004f
    private const val LOOSE_TOLERANCE = 0.0015f
}
