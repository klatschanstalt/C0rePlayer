package com.c0replayer.core.player.quality

/** Klemmung der Wiedergabegeschwindigkeit (reine Funktion, JVM-testbar). */
object PlaybackSpeed {
    const val MIN = 0.25f
    const val MAX = 3f

    /** Live: immer 1x; sonst auf [MIN]..[MAX] geklemmt (NaN -> 1x). */
    fun clamp(speed: Float, isLive: Boolean): Float = when {
        isLive || speed.isNaN() -> 1f
        else -> speed.coerceIn(MIN, MAX)
    }
}
