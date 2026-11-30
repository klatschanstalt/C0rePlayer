package com.c0replayer.core.player.network

import android.content.Context
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hält einen WLAN-`MulticastLock`, solange ein `udp://`/`rtp://`-Stream läuft. Ohne ihn verwerfen viele
 * Geräte Multicast-Pakete im Energiesparmodus des WLAN-Chips.
 */
@Singleton
class MulticastLockHolder @Inject constructor(@ApplicationContext context: Context) {
    private val wifi: WifiManager? = context.applicationContext.getSystemService(WifiManager::class.java)
    private var lock: WifiManager.MulticastLock? = null

    /** Passt den Lock an den Stream [url] an: anfordern bei UDP/RTP, sonst freigeben. */
    @Synchronized
    fun update(url: String?) {
        if (needsLock(url)) acquire() else release()
    }

    @Synchronized
    fun release() {
        lock?.takeIf { it.isHeld }?.release()
        lock = null
    }

    private fun acquire() {
        if (lock?.isHeld == true) return
        lock = try {
            wifi?.createMulticastLock(TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: SecurityException) {
            null // Ohne Berechtigung läuft Multicast über Ethernet/Mobilfunk trotzdem.
        }
    }

    companion object {
        private const val TAG = "C0rePlayer:multicast"

        fun needsLock(url: String?): Boolean =
            UdpStreamDataSource.handles(url?.trim()?.substringBefore("://", missingDelimiterValue = ""))
    }
}
