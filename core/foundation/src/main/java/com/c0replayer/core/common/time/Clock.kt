package com.c0replayer.core.common.time

/** Injizierbare Zeitquelle, damit zeitabhängige Logik (EPG, PIN-Sperre, Reminder) testbar bleibt. */
fun interface Clock {
    fun nowMs(): Long

    companion object {
        val System: Clock = Clock { java.lang.System.currentTimeMillis() }
    }
}
