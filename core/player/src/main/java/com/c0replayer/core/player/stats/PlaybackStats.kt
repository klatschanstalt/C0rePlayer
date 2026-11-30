package com.c0replayer.core.player.stats

import androidx.media3.common.util.UnstableApi
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Dynamikumfang eines Videos bzw. vom Display unterstützte HDR-Formate. */
enum class HdrFormat(val label: String) {
    SDR("SDR"),
    HDR10("HDR10"),
    HDR10_PLUS("HDR10+"),
    HLG("HLG"),
    DOLBY_VISION("Dolby Vision"),
}

/** Momentaufnahme für das Statistik-Overlay („Stats for nerds“). Unbekannte Werte sind 0 bzw. `null`. */
data class PlaybackStats(
    val videoMime: String? = null,
    val videoCodecs: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val videoBitrate: Int = 0,
    val videoHdr: HdrFormat = HdrFormat.SDR,
    val videoDecoder: String? = null,
    val audioMime: String? = null,
    val audioChannels: Int = 0,
    val audioSampleRate: Int = 0,
    val audioBitrate: Int = 0,
    val audioDecoder: String? = null,
    val droppedFrames: Int = 0,
    val bufferedMs: Long = 0,
    val bandwidthBps: Long = 0,
    val displayHdr: Set<HdrFormat> = emptySet(),
    val dolbyVisionDecoder: Boolean = false,
)

/** Ermittelt das HDR-Format eines Video-Formats aus MIME-Typ, Codec-String und Transferfunktion. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
object HdrClassifier {
    fun classify(sampleMimeType: String?, codecs: String?, colorTransfer: Int?): HdrFormat {
        val codec = codecs?.substringBefore(',')?.substringBefore('.')?.lowercase()
        return when {
            sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION || codec in DOLBY_VISION_CODECS -> HdrFormat.DOLBY_VISION
            colorTransfer == C.COLOR_TRANSFER_ST2084 -> HdrFormat.HDR10
            colorTransfer == C.COLOR_TRANSFER_HLG -> HdrFormat.HLG
            else -> HdrFormat.SDR
        }
    }

    private val DOLBY_VISION_CODECS = setOf("dvhe", "dvh1", "dvav", "dva1", "dav1")
}

/** Sprachneutrale Formatierung der Messwerte (technische Anzeige, Dezimalpunkt bewusst fest). */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
object StatsFormat {
    const val UNKNOWN = "–"

    fun codec(mimeType: String?): String = when (mimeType) {
        null -> UNKNOWN
        MimeTypes.VIDEO_H264 -> "H.264"
        MimeTypes.VIDEO_H265 -> "H.265"
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.VIDEO_VP9 -> "VP9"
        MimeTypes.VIDEO_VP8 -> "VP8"
        MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
        MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
        MimeTypes.VIDEO_MP4V -> "MPEG-4"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC-3"
        MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
        MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 Atmos"
        MimeTypes.AUDIO_AC4 -> "AC-4"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_DTS -> "DTS"
        MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
        MimeTypes.AUDIO_DTS_EXPRESS -> "DTS Express"
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.AUDIO_MPEG_L2 -> "MP2"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_RAW -> "PCM"
        else -> mimeType.substringAfter('/').uppercase(Locale.ROOT)
    }

    fun bitrate(bitsPerSecond: Long): String = when {
        bitsPerSecond <= 0 -> UNKNOWN
        bitsPerSecond >= 1_000_000 -> String.format(Locale.ROOT, "%.2f Mbit/s", bitsPerSecond / 1_000_000.0)
        else -> "${(bitsPerSecond / 1000.0).roundToInt()} kbit/s"
    }

    fun resolution(width: Int, height: Int, frameRate: Float): String {
        if (width <= 0 || height <= 0) return UNKNOWN
        val size = "${width}×$height"
        return if (frameRate > 0f) "$size @ ${frameRate(frameRate)}" else size
    }

    fun frameRate(fps: Float): String =
        if (abs(fps - fps.roundToInt()) < 0.01f) "${fps.roundToInt()} fps" else String.format(Locale.ROOT, "%.3f fps", fps)

    fun channels(count: Int): String = when (count) {
        0 -> UNKNOWN
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$count ch"
    }

    fun sampleRate(hz: Int): String = when {
        hz <= 0 -> UNKNOWN
        hz % 1000 == 0 -> "${hz / 1000} kHz"
        else -> String.format(Locale.ROOT, "%.1f kHz", hz / 1000.0)
    }

    fun seconds(ms: Long): String = String.format(Locale.ROOT, "%.1f s", ms.coerceAtLeast(0) / 1000.0)

    fun hdrList(formats: Set<HdrFormat>): String =
        formats.filter { it != HdrFormat.SDR }.sortedBy { it.ordinal }.joinToString(", ") { it.label }.ifEmpty { HdrFormat.SDR.label }
}
