package com.c0replayer.core.datastore

/**
 * Manipulationssichere Zeitquelle fuer die PIN-Sperre. [elapsedRealtimeMs] laeuft monoton seit dem Boot
 * und laesst sich nicht ueber die Systemuhr verstellen; [bootCount] erkennt Neustarts.
 */
interface BootClock {
    /** Monotone Millisekunden seit dem letzten Boot (inkl. Deep Sleep). */
    fun elapsedRealtimeMs(): Long

    /** Anzahl der Geraete-Boots oder [UNKNOWN_BOOT_COUNT], falls nicht ermittelbar. */
    fun bootCount(): Int

    companion object {
        const val UNKNOWN_BOOT_COUNT = -1
    }
}
