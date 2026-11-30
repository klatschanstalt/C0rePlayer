package com.c0replayer.feature.playerui.gesture

/** Zoom-Zustand der Videofläche: Skalierung und Verschiebung (Pixel) relativ zur Mitte. */
data class ZoomState(val scale: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {
    val isZoomed: Boolean get() = scale > ZoomMath.MIN_SCALE + 0.001f

    companion object {
        val Identity = ZoomState()
    }
}

/** Reine Mathematik für Pinch-Zoom (1x bis 3x) mit Verschieben bei Zoom > 1. */
object ZoomMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 3f

    fun clampScale(scale: Float): Float = if (scale.isNaN()) MIN_SCALE else scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /** Größte erlaubte Verschiebung je Richtung, damit keine schwarzen Ränder entstehen. */
    fun maxOffset(scale: Float, extent: Float): Float = ((clampScale(scale) - 1f) * extent / 2f).coerceAtLeast(0f)

    /** Wendet eine Pinch-/Pan-Änderung an und klemmt Skalierung sowie Verschiebung. */
    fun apply(state: ZoomState, zoomChange: Float, panX: Float, panY: Float, width: Float, height: Float): ZoomState {
        val factor = if (zoomChange.isNaN() || zoomChange <= 0f) 1f else zoomChange
        val scale = clampScale(state.scale * factor)
        val maxX = maxOffset(scale, width)
        val maxY = maxOffset(scale, height)
        return ZoomState(
            scale = scale,
            offsetX = (state.offsetX + panX).coerceIn(-maxX, maxX) + 0f, // + 0f normalisiert -0f
            offsetY = (state.offsetY + panY).coerceIn(-maxY, maxY) + 0f,
        )
    }
}
