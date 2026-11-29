package com.c0replayer.core.common.time

import java.util.Locale
import java.util.concurrent.TimeUnit

/** Zeit- und Format-Helfer ohne Android-Abhängigkeiten (JVM-testbar). */
object TimeFormat {
    /** 3_725_000 ms → "1:02:05", 65_000 ms → "1:05". Negative Werte werden auf 0 begrenzt. */
    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    /** Signierte Millisekunden für Audio-Delay-Anzeigen: +150 ms / -2000 ms. */
    fun formatSignedMillis(ms: Long): String = when {
        ms > 0 -> "+$ms ms"
        else -> "$ms ms"
    }

    /** Fortschritt eines Programms (0f..1f) zum Zeitpunkt [nowMs]. */
    fun progress(startMs: Long, endMs: Long, nowMs: Long): Float {
        if (endMs <= startMs) return 0f
        return ((nowMs - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)
    }

    fun minutesToMillis(minutes: Int): Long = TimeUnit.MINUTES.toMillis(minutes.toLong())

    /** Rundet einen Zeitstempel auf den Beginn des [slotMinutes]-Rasters ab (EPG-Timeline). */
    fun floorToSlot(timeMs: Long, slotMinutes: Int = 30): Long {
        val slot = minutesToMillis(slotMinutes)
        return timeMs - Math.floorMod(timeMs, slot)
    }

    /** Menschlich lesbare Bytegröße: 1536 → "1.5 KB". */
    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[index])
    }
}
