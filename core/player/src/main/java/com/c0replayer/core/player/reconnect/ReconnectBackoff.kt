package com.c0replayer.core.player.reconnect

import kotlin.math.min

/** Exponential Backoff: 500 ms, 1 s, 2 s, 4 s ... bis max. 16 s, optional mit Jitter gegen Thundering Herd. */
data class ReconnectBackoff(
    val baseDelayMs: Long = 500,
    val maxDelayMs: Long = 16_000,
    val jitterFraction: Double = 0.0,
) {
    fun delayFor(attempt: Int, random: () -> Double = Math::random): Long {
        val exponent = (attempt - 1).coerceIn(0, 20)
        val raw = min(maxDelayMs, baseDelayMs shl exponent)
        if (jitterFraction <= 0.0) return raw
        val jitter = (raw * jitterFraction * random()).toLong()
        return min(maxDelayMs, raw + jitter)
    }
}
