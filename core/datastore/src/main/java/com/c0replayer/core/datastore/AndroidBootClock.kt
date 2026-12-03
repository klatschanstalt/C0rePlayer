package com.c0replayer.core.datastore

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/** Android-Implementierung ueber [SystemClock.elapsedRealtime] und [Settings.Global.BOOT_COUNT] (ab API 24). */
class AndroidBootClock(private val context: Context) : BootClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, BootClock.UNKNOWN_BOOT_COUNT)
    }.getOrDefault(BootClock.UNKNOWN_BOOT_COUNT)
}
