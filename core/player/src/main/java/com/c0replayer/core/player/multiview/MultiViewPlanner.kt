package com.c0replayer.core.player.multiview

import android.media.MediaCodecList
import androidx.media3.common.MimeTypes

enum class DecoderPreference { HARDWARE, SOFTWARE }

/** Konfiguration eines Multi-View-Slots (Decoder-Art + Qualitätsbegrenzung). */
data class SlotPlan(
    val slot: Int,
    val decoder: DecoderPreference,
    val maxVideoHeight: Int,
    val maxVideoBitrate: Int,
) {
    val isUnlimited: Boolean get() = maxVideoHeight == Int.MAX_VALUE && maxVideoBitrate == Int.MAX_VALUE
}

/** Abstraktion über [MediaCodecList], damit die Slot-Planung ohne Gerät testbar ist. */
interface DecoderInventory {
    /** Wie viele Hardware-Decoder-Instanzen für [mime] gleichzeitig möglich sind (konservativ). */
    fun hardwareInstances(mime: String): Int
    fun hasSoftwareDecoder(mime: String): Boolean
}

class MediaCodecDecoderInventory : DecoderInventory {
    private val infosCache = com.c0replayer.core.common.OnceCache {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filterNot { it.isEncoder }
    }
    private val infos get() = infosCache.get()

    /** Lädt die (langsame) Codec-Liste vorab; für den Aufruf auf einem Hintergrund-Dispatcher gedacht. */
    fun warmUp() {
        runCatching { infosCache.get() }
    }

    companion object {
        /** Prozessweit geteilte Instanz, damit die Codec-Liste nur einmal ermittelt wird. */
        val shared: MediaCodecDecoderInventory by lazy { MediaCodecDecoderInventory() }
    }

    override fun hardwareInstances(mime: String): Int = infos
        .filter { info -> info.isHardwareAccelerated && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
        .sumOf { info -> runCatching { info.getCapabilitiesForType(mime).maxSupportedInstances }.getOrDefault(1) }

    override fun hasSoftwareDecoder(mime: String): Boolean = infos.any { info ->
        info.isSoftwareOnly && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
    }
}

/**
 * Hardware-Decoder-Schutz für bis zu 4 parallele Streams.
 *
 * Slot 0 erhält immer Hardware-Decoding ohne Begrenzung. Slots 1–3 bekommen Hardware-Decoder nur, solange
 * genügend Instanzen frei sind (die gemeldete Anzahl wird auf [MAX_TRUSTED_HW_INSTANCES] gedeckelt, da viele
 * SoCs zu optimistische Werte melden) – und dann mit reduzierter Auflösung/Bitrate. Andernfalls wird auf
 * Software-Decoding mit niedriger Auflösung ausgewichen. Ist beides nicht möglich, liefert [plan] `null`.
 */
class MultiViewPlanner(private val inventory: DecoderInventory) {

    fun plan(slot: Int, hardwareSlotsInUse: Int, totalSlots: Int, mime: String = MimeTypes.VIDEO_H264): SlotPlan? {
        require(slot in 0 until MAX_SLOTS) { "Slot $slot außerhalb von 0..${MAX_SLOTS - 1}" }
        if (slot == 0) return SlotPlan(0, DecoderPreference.HARDWARE, Int.MAX_VALUE, Int.MAX_VALUE)

        val hwCapacity = inventory.hardwareInstances(mime).coerceAtMost(MAX_TRUSTED_HW_INSTANCES)
        val crowded = totalSlots > 2
        return when {
            hardwareSlotsInUse < hwCapacity -> SlotPlan(
                slot,
                DecoderPreference.HARDWARE,
                maxVideoHeight = if (crowded) 540 else 720,
                maxVideoBitrate = if (crowded) 2_500_000 else 4_000_000,
            )
            inventory.hasSoftwareDecoder(mime) -> SlotPlan(
                slot,
                DecoderPreference.SOFTWARE,
                maxVideoHeight = if (crowded) 360 else 480,
                maxVideoBitrate = if (crowded) 1_000_000 else 1_500_000,
            )
            else -> null
        }
    }

    companion object {
        const val MAX_SLOTS = 4
        const val MAX_TRUSTED_HW_INSTANCES = 3
    }
}
