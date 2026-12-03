package com.c0replayer.core.datastore

/**
 * Desktop-Zeitquelle für die PIN-Sperre: [System.nanoTime] ist monoton und unabhängig von der Systemuhr
 * (Windows: QueryPerformanceCounter, Linux: CLOCK_MONOTONIC, beide seit dem Systemstart). Die Zahl der
 * Neustarts ist nicht ermittelbar; die Sperre erkennt Neustarts dann am Rücksprung der Zeit.
 */
object DesktopBootClock : BootClock {
    override fun elapsedRealtimeMs(): Long = System.nanoTime() / 1_000_000
    override fun bootCount(): Int = BootClock.UNKNOWN_BOOT_COUNT
}
