package com.c0replayer.core.player.stats

import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener

/**
 * Sammelt Formate, Decoder, verworfene Frames und Bandbreitenschätzung des Haupt-Players. Callbacks laufen
 * auf dem Player-Thread (Main); [snapshot] wird vom selben Thread aus aufgerufen.
 *
 * @param onVideoFormat meldet jedes neue Video-Format (z. B. für die Bildwiederholraten-Anpassung).
 */
@UnstableApi
class StatsCollector(private val onVideoFormat: (Format) -> Unit = {}) : AnalyticsListener {
    private var videoFormat: Format? = null
    private var audioFormat: Format? = null
    private var videoDecoder: String? = null
    private var audioDecoder: String? = null
    private var droppedFrames = 0
    private var bandwidthBps = 0L

    /** Zurücksetzen beim Wechsel des Inhalts (neues MediaItem, Failover). */
    fun reset() {
        videoFormat = null
        audioFormat = null
        videoDecoder = null
        audioDecoder = null
        droppedFrames = 0
        bandwidthBps = 0
    }

    fun snapshot(bufferedMs: Long, capabilities: DeviceCapabilities?): PlaybackStats {
        val video = videoFormat
        val audio = audioFormat
        return PlaybackStats(
            videoMime = video?.sampleMimeType,
            videoCodecs = video?.codecs,
            width = video?.width?.coerceAtLeast(0) ?: 0,
            height = video?.height?.coerceAtLeast(0) ?: 0,
            frameRate = video?.frameRate?.coerceAtLeast(0f) ?: 0f,
            videoBitrate = video?.bitrate?.coerceAtLeast(0) ?: 0,
            videoHdr = HdrClassifier.classify(video?.sampleMimeType, video?.codecs, video?.colorInfo?.colorTransfer),
            videoDecoder = videoDecoder,
            audioMime = audio?.sampleMimeType,
            audioChannels = audio?.channelCount?.coerceAtLeast(0) ?: 0,
            audioSampleRate = audio?.sampleRate?.coerceAtLeast(0) ?: 0,
            audioBitrate = audio?.bitrate?.coerceAtLeast(0) ?: 0,
            audioDecoder = audioDecoder,
            droppedFrames = droppedFrames,
            bufferedMs = bufferedMs,
            bandwidthBps = bandwidthBps,
            displayHdr = capabilities?.displayHdr.orEmpty(),
            dolbyVisionDecoder = capabilities?.dolbyVisionDecoder == true,
        )
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        videoFormat = format
        onVideoFormat(format)
    }

    override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        audioFormat = format
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        videoDecoder = decoderName
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        audioDecoder = decoderName
    }

    override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
        this.droppedFrames += droppedFrames
    }

    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        totalLoadTimeMs: Int,
        totalBytesLoaded: Long,
        bitrateEstimate: Long,
    ) {
        bandwidthBps = bitrateEstimate
    }
}
