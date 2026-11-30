package com.c0replayer.core.player.stats

import androidx.media3.common.util.UnstableApi
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import androidx.media3.common.MimeTypes
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** HDR-Fähigkeiten des Hauptdisplays und ob ein Dolby-Vision-Decoder vorhanden ist. */
data class DeviceCapabilities(val displayHdr: Set<HdrFormat>, val dolbyVisionDecoder: Boolean)

/**
 * Fragt Display- und Decoder-Fähigkeiten einmalig ab (MediaCodecList ist langsam → IO-Dispatcher) und
 * hält das Ergebnis. Ein externer Monitor (z. B. TV-Box an anderem Fernseher) wird beim nächsten
 * App-Start neu erkannt.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Singleton
class DeviceCapabilitiesProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(C0reDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    @Volatile
    private var cached: DeviceCapabilities? = null

    suspend fun get(): DeviceCapabilities = cached ?: withContext(ioDispatcher) {
        DeviceCapabilities(displayHdr = displayHdrFormats(), dolbyVisionDecoder = hasDolbyVisionDecoder())
    }.also { cached = it }

    private fun displayHdrFormats(): Set<HdrFormat> {
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY) ?: return emptySet()
        val types = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            display.mode.supportedHdrTypes
        } else {
            @Suppress("DEPRECATION")
            display.hdrCapabilities?.supportedHdrTypes
        }
        return hdrFormatsFor(types ?: IntArray(0))
    }

    private fun hasDolbyVisionDecoder(): Boolean = try {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            !info.isEncoder && info.supportedTypes.any { it.equals(MimeTypes.VIDEO_DOLBY_VISION, ignoreCase = true) }
        }
    } catch (_: RuntimeException) {
        false
    }

    companion object {
        /** Wandelt `Display.HdrCapabilities.HDR_TYPE_*` in [HdrFormat] um; unbekannte Typen werden ignoriert. */
        fun hdrFormatsFor(types: IntArray): Set<HdrFormat> = types.asList().mapNotNull { type ->
            when (type) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> HdrFormat.DOLBY_VISION
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> HdrFormat.HDR10
                Display.HdrCapabilities.HDR_TYPE_HLG -> HdrFormat.HLG
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> HdrFormat.HDR10_PLUS
                else -> null
            }
        }.toSet()
    }
}
