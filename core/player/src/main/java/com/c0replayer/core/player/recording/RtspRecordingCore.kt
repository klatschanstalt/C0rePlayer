@file:OptIn(UnstableApi::class)

package com.c0replayer.core.player.recording

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/** Welcher Recorder einen erkannten Stream-MIME-Typ übernimmt (reine Weiche, JVM-testbar). */
enum class RecorderKind { HLS, DASH, RTSP, RAW_COPY }

object RecorderRoute {
    fun forMime(mime: String?): RecorderKind = when (mime) {
        MimeTypes.APPLICATION_M3U8 -> RecorderKind.HLS
        MimeTypes.APPLICATION_MPD -> RecorderKind.DASH
        MimeTypes.APPLICATION_RTSP -> RecorderKind.RTSP
        else -> RecorderKind.RAW_COPY
    }
}

/** Formate, die ohne Dekodierung in (fragmentiertes) MP4 kopiert werden können. */
object RtspRecordingFormats {
    private val video = setOf(MimeTypes.VIDEO_H264, MimeTypes.VIDEO_H265, MimeTypes.VIDEO_AV1)
    private val audio = setOf(MimeTypes.AUDIO_AAC, MimeTypes.AUDIO_AC3, MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_OPUS)

    /** `true`, wenn [format] vom Typ [trackType] ist, vom Muxer unterstützt wird und keine DRM-Daten trägt. */
    fun isSupported(trackType: Int, format: Format): Boolean {
        val mime = format.sampleMimeType ?: return false
        if (format.drmInitData != null) return false
        return when (trackType) {
            C.TRACK_TYPE_VIDEO -> mime in video
            C.TRACK_TYPE_AUDIO -> mime in audio
            else -> false
        }
    }
}

/** Ziel der kodierten Samples (in der App: Media3-`FragmentedMp4Muxer`, in Tests: Fake). */
interface SampleSink {
    /** Registriert eine Spur und liefert deren Index. Nur vor dem ersten [write] aufrufen. */
    fun addTrack(format: Format): Int

    /** [data] ist nur für die Dauer des Aufrufs gültig; [timeUs] ist auf den Aufnahmestart normalisiert. */
    fun write(track: Int, data: ByteBuffer, timeUs: Long, keyFrame: Boolean)

    fun close()
}

/**
 * Sammelt Spuren/Samples mehrerer Renderer (Thread-sicher) und startet den [SampleSink] erst, wenn alle erwarteten
 * Spuren ein Format haben – oder nach kurzer Pufferung ([maxBufferUs]/[maxBufferBytes]) mit den vorhandenen Spuren.
 * Zeitstempel werden auf den ersten Video-Keyframe (ohne Video: erstes Sample) normalisiert; davor liegende Samples
 * werden verworfen, damit Video und Audio gemeinsam und mit Keyframe beginnen.
 */
class RecordingSampleWriter(
    private val sink: SampleSink,
    private val maxBufferUs: Long = 2_000_000L,
    private val maxBufferBytes: Long = 8L * 1024 * 1024,
) {
    private class Pending(val source: Int, val data: ByteBuffer, val timeUs: Long, val keyFrame: Boolean)

    private val formats = LinkedHashMap<Int, Format>()
    private val sinkIndex = HashMap<Int, Int>()
    private val pending = ArrayList<Pending>()
    private var pendingBytes = 0L
    private var expectedTracks = Int.MAX_VALUE
    private var baseUs: Long? = null
    private var closed = false

    @get:Synchronized
    var started = false
        private set

    /** Anzahl der Samples, die tatsächlich an den Sink gegeben wurden. */
    @get:Synchronized
    var writtenSamples = 0L
        private set

    @Synchronized
    fun setExpectedTracks(count: Int) {
        expectedTracks = count
        startIfComplete()
    }

    /** Meldet das Format der Quelle [source] (z. B. Renderer-Index). Wiederholte Meldungen werden ignoriert. */
    @Synchronized
    fun declare(source: Int, format: Format) {
        if (closed || started || source in formats) return
        formats[source] = format
        startIfComplete()
    }

    @Synchronized
    fun write(source: Int, data: ByteBuffer, timeUs: Long, keyFrame: Boolean) {
        if (closed || source !in formats) return
        val copy = ByteBuffer.allocate(data.remaining()).also { it.put(data.duplicate()); it.flip() }
        val sample = Pending(source, copy, timeUs, keyFrame)
        if (started) {
            accept(sample)
            return
        }
        pending += sample
        pendingBytes += copy.remaining()
        if (timeUs - pending.first().timeUs > maxBufferUs || pendingBytes > maxBufferBytes) start()
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        pending.clear()
        if (started) sink.close()
    }

    private fun startIfComplete() {
        if (!started && !closed && formats.isNotEmpty() && formats.size >= expectedTracks) start()
    }

    private fun start() {
        started = true
        formats.forEach { (source, format) -> sinkIndex[source] = sink.addTrack(format) }
        val buffered = pending.toList()
        pending.clear()
        pendingBytes = 0
        buffered.forEach(::accept)
    }

    private fun accept(sample: Pending) {
        val index = sinkIndex[sample.source] ?: return
        val isVideo = MimeTypes.isVideo(formats[sample.source]?.sampleMimeType)
        var base = baseUs
        if (base == null) {
            val hasVideo = formats.values.any { MimeTypes.isVideo(it.sampleMimeType) }
            if (hasVideo && !(isVideo && sample.keyFrame)) return
            base = sample.timeUs
            baseUs = base
        }
        if (sample.timeUs < base) return
        sink.write(index, sample.data, sample.timeUs - base, sample.keyFrame)
        writtenSamples++
    }
}
