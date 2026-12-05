package com.c0replayer.core.player.recording

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.google.common.truth.Truth.assertThat
import java.nio.ByteBuffer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RtspRecordingTest {
    private class Written(val track: Int, val timeUs: Long, val key: Boolean, val size: Int)

    private class FakeSink : SampleSink {
        val formats = ArrayList<Format>()
        val written = ArrayList<Written>()
        var closed = false
        override fun addTrack(format: Format): Int { formats += format; return formats.lastIndex }
        override fun write(track: Int, data: ByteBuffer, timeUs: Long, keyFrame: Boolean) {
            written += Written(track, timeUs, keyFrame, data.remaining())
        }
        override fun close() { closed = true }
    }

    private val video = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build()
    private val audio = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build()

    private fun bytes(n: Int = 4) = ByteBuffer.wrap(ByteArray(n))

    @Test
    fun routeSendsRtspToRtspRecorder() {
        assertThat(RecorderRoute.forMime(MimeTypes.APPLICATION_RTSP)).isEqualTo(RecorderKind.RTSP)
        assertThat(RecorderRoute.forMime(MimeTypes.APPLICATION_M3U8)).isEqualTo(RecorderKind.HLS)
        assertThat(RecorderRoute.forMime(MimeTypes.APPLICATION_MPD)).isEqualTo(RecorderKind.DASH)
        assertThat(RecorderRoute.forMime(null)).isEqualTo(RecorderKind.RAW_COPY)
    }

    @Test
    fun formatSupportCoversMuxableCodecsOnly() {
        assertThat(RtspRecordingFormats.isSupported(C.TRACK_TYPE_VIDEO, video)).isTrue()
        assertThat(RtspRecordingFormats.isSupported(C.TRACK_TYPE_AUDIO, audio)).isTrue()
        assertThat(RtspRecordingFormats.isSupported(C.TRACK_TYPE_AUDIO, video)).isFalse()
        val mjpeg = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_MJPEG).build()
        assertThat(RtspRecordingFormats.isSupported(C.TRACK_TYPE_VIDEO, mjpeg)).isFalse()
        val g711 = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_ALAW).build()
        assertThat(RtspRecordingFormats.isSupported(C.TRACK_TYPE_AUDIO, g711)).isFalse()
    }

    @Test
    fun rendererReportsHandledOnlyForSupportedFormats() {
        val writer = RecordingSampleWriter(FakeSink())
        val renderer = RtspCopyRenderer(C.TRACK_TYPE_VIDEO, writer)
        val handled = androidx.media3.exoplayer.RendererCapabilities.getFormatSupport(renderer.supportsFormat(video))
        val wrongType = androidx.media3.exoplayer.RendererCapabilities.getFormatSupport(renderer.supportsFormat(audio))
        assertThat(handled).isEqualTo(C.FORMAT_HANDLED)
        assertThat(wrongType).isEqualTo(C.FORMAT_UNSUPPORTED_TYPE)
    }

    @Test
    fun writerWaitsForAllTracksThenNormalizesToFirstVideoKeyframe() {
        val sink = FakeSink()
        val writer = RecordingSampleWriter(sink)
        writer.setExpectedTracks(2)
        writer.declare(0, video)
        writer.write(0, bytes(), 1_000_000, true)
        writer.write(0, bytes(), 1_040_000, false)
        assertThat(writer.started).isFalse()
        writer.declare(1, audio)
        assertThat(writer.started).isTrue()
        writer.write(1, bytes(), 900_000, true) // vor dem Keyframe: verworfen
        writer.write(1, bytes(), 1_010_000, true)
        assertThat(sink.formats).hasSize(2)
        assertThat(sink.written.map { it.timeUs }).containsExactly(0L, 40_000L, 10_000L).inOrder()
        assertThat(sink.written.first().key).isTrue()
    }

    @Test
    fun writerDropsVideoBeforeFirstKeyframe() {
        val sink = FakeSink()
        val writer = RecordingSampleWriter(sink)
        writer.setExpectedTracks(1)
        writer.declare(0, video)
        writer.write(0, bytes(), 100, false)
        writer.write(0, bytes(), 200, true)
        writer.write(0, bytes(), 300, false)
        assertThat(sink.written.map { it.timeUs }).containsExactly(0L, 100L).inOrder()
    }

    @Test
    fun writerStartsWithAvailableTracksAfterBufferLimit() {
        val sink = FakeSink()
        val writer = RecordingSampleWriter(sink, maxBufferUs = 2_000_000L)
        writer.setExpectedTracks(2)
        writer.declare(0, video)
        writer.write(0, bytes(), 0, true)
        writer.write(0, bytes(), 1_000_000, false)
        assertThat(writer.started).isFalse()
        writer.write(0, bytes(), 2_500_000, false)
        assertThat(writer.started).isTrue()
        assertThat(sink.formats).hasSize(1)
        assertThat(writer.writtenSamples).isEqualTo(3L)
    }

    @Test
    fun writerStartsAfterByteLimitAndClosesSink() {
        val sink = FakeSink()
        val writer = RecordingSampleWriter(sink, maxBufferBytes = 10)
        writer.declare(0, audio)
        writer.setExpectedTracks(2)
        writer.write(0, bytes(8), 0, true)
        writer.write(0, bytes(8), 20, true)
        assertThat(writer.started).isTrue()
        writer.close()
        assertThat(sink.closed).isTrue()
        writer.write(0, bytes(), 40, true)
        assertThat(sink.written).hasSize(2)
    }
}
