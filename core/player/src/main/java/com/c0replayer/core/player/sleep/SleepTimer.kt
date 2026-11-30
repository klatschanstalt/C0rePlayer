package com.c0replayer.core.player.sleep

/**
 * Reine Sleep-Timer-Logik (ohne Android/Coroutines). Zeitbasis sind die ms des injizierten `Clock`.
 * Zeit-Timer: ab `endsAtMs - fadeMs` wird die Lautstaerke linear auf 0 ausgeblendet.
 */
class SleepTimer(private val fadeMs: Long = DEFAULT_FADE_MS) {
    var endsAtMs: Long? = null
        private set
    var atEndOfItem: Boolean = false
        private set

    val isActive: Boolean get() = endsAtMs != null || atEndOfItem

    fun startIn(minutes: Int, nowMs: Long) {
        atEndOfItem = false
        endsAtMs = nowMs + minutes.coerceAtLeast(1) * 60_000L
    }

    fun startAtEndOfItem() {
        endsAtMs = null
        atEndOfItem = true
    }

    fun cancel() {
        endsAtMs = null
        atEndOfItem = false
    }

    /** Restzeit des Zeit-Timers (>= 0) oder `null`. */
    fun remainingMs(nowMs: Long): Long? = endsAtMs?.let { (it - nowMs).coerceAtLeast(0) }

    fun isExpired(nowMs: Long): Boolean = endsAtMs?.let { nowMs >= it } == true

    /** 1.0 vor dem Ausblenden, linear fallend auf 0.0 bis zum Ablauf; ohne Timer 1.0. */
    fun fadeVolumeFactor(nowMs: Long): Float {
        val remaining = remainingMs(nowMs) ?: return 1f
        if (fadeMs <= 0 || remaining >= fadeMs) return if (remaining == 0L && fadeMs <= 0) 0f else 1f
        return remaining.toFloat() / fadeMs
    }

    fun isFading(nowMs: Long): Boolean = remainingMs(nowMs)?.let { it < fadeMs } == true

    companion object {
        const val DEFAULT_FADE_MS = 10_000L
    }
}
