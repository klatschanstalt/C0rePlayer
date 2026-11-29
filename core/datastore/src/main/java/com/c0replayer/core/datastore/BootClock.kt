package com.c0replayer.core.datastore

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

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

/** Android-Implementierung ueber [SystemClock.elapsedRealtime] und [Settings.Global.BOOT_COUNT] (ab API 24). */
class AndroidBootClock(private val context: Context) : BootClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, BootClock.UNKNOWN_BOOT_COUNT)
    }.getOrDefault(BootClock.UNKNOWN_BOOT_COUNT)
}
