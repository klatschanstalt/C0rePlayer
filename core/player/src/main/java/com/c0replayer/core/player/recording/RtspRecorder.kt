package com.c0replayer.core.player.recording

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.BaseRenderer
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.muxer.FragmentedMp4Muxer
import androidx.media3.muxer.BufferInfo
import com.c0replayer.core.model.UserAgents
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Renderer, der kodierte Samples nicht dekodiert, sondern unverändert an einen [RecordingSampleWriter] gibt.
 * Belegt keinen Hardware-Decoder (wichtig für den Multi-View-Schutz).
 */
@UnstableApi
internal class RtspCopyRenderer(
    private val type: Int,
    private val writer: RecordingSampleWriter,
) : BaseRenderer(type) {
    private val buffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
    private var ended = false

    override fun getName(): String = if (type == C.TRACK_TYPE_VIDEO) "RtspCopyVideo" else "RtspCopyAudio"

    override fun supportsFormat(format: Format): Int {
        if (MimeTypes.getTrackType(format.sampleMimeType) != type) {
            return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE)
        }
        return if (RtspRecordingFormats.isSupported(type, format)) {
            RendererCapabilities.create(C.FORMAT_HANDLED)
        } else {
            RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE)
        }
    }

    override fun onStreamChanged(
        formats: Array<Format>,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        formats.firstOrNull()?.let { writer.declare(index, it) }
    }

    override fun onPositionReset(positionUs: Long, joining: Boolean, sampleStreamIsResuming: Boolean) {
        ended = false
    }

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        if (ended) return
        repeat(MAX_SAMPLES_PER_RENDER) {
            buffer.clear()
            when (readSource(formatHolder, buffer, 0)) {
                C.RESULT_FORMAT_READ -> formatHolder.format?.let { writer.declare(index, it) }
                C.RESULT_BUFFER_READ -> {
                    if (buffer.isEndOfStream) {
                        ended = true
                        return
                    }
                    buffer.flip()
                    val data = buffer.data ?: return
                    try {
                        writer.write(index, data, buffer.timeUs, buffer.isKeyFrame)
                    } catch (e: Exception) {
                        throw createRendererException(e, null, PlaybackException.ERROR_CODE_UNSPECIFIED)
                    }
                }
                else -> return
            }
        }
    }

    override fun isReady(): Boolean = true

    override fun isEnded(): Boolean = ended

    private companion object {
        const val MAX_SAMPLES_PER_RENDER = 256
    }
}

/** Liefert nur Kopier-Renderer (Video, Audio); Text/Metadaten werden ignoriert. */
@UnstableApi
internal class RtspCopyRenderersFactory(private val writer: RecordingSampleWriter) : RenderersFactory {
    override fun createRenderers(
        eventHandler: Handler,
        videoRendererEventListener: VideoRendererEventListener,
        audioRendererEventListener: AudioRendererEventListener,
        textRendererOutput: TextOutput,
        metadataRendererOutput: MetadataOutput,
    ): Array<Renderer> = arrayOf<Renderer>(
        RtspCopyRenderer(C.TRACK_TYPE_VIDEO, writer),
        RtspCopyRenderer(C.TRACK_TYPE_AUDIO, writer),
    )
}

/** Schreibt Samples per Media3-[FragmentedMp4Muxer] (lesbar auch bei Abbruch). */
@UnstableApi
internal class MuxerSampleSink(output: OutputStream) : SampleSink {
    private val muxer: FragmentedMp4Muxer by lazy { FragmentedMp4Muxer.Builder(output).build() }
    private val tracks = ArrayList<Int>()

    override fun addTrack(format: Format): Int {
        tracks += muxer.addTrack(format)
        return tracks.lastIndex
    }

    override fun write(track: Int, data: ByteBuffer, timeUs: Long, keyFrame: Boolean) {
        val flags = if (keyFrame) C.BUFFER_FLAG_KEY_FRAME else 0
        muxer.writeSampleData(tracks[track], data, BufferInfo(timeUs, data.remaining(), flags))
    }

    override fun close() {
        muxer.close()
    }
}

private class CountingOutputStream(out: OutputStream, private val onBytes: (Long) -> Unit) : FilterOutputStream(out) {
    private var total = 0L

    override fun write(b: Int) {
        out.write(b)
        report(1)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        report(len)
    }

    /** Schließt den Zieldatenstrom nicht – das übernimmt der Aufrufer. */
    override fun close() {
        out.flush()
    }

    private fun report(n: Int) {
        total += n
        onBytes(total)
    }
}

/**
 * Nimmt ungeschützte RTSP-Streams ohne Neukodierung auf: ein unsichtbarer zweiter ExoPlayer (eigener Looper) liest
 * über [RtspMediaSource] und reicht die kodierten Samples via [RtspCopyRenderer] an einen fragmentierten MP4-Muxer.
 * Unterstützt H.264/H.265/AV1 und AAC/AC-3/E-AC-3/Opus; andere Codecs → [UnsupportedRecordingException].
 * Bei Verbindungsproblemen vor dem ersten Sample wird einmal mit RTP über TCP wiederholt.
 */
@UnstableApi
class RtspRecorder(private val context: Context) {

    private class Session(
        val handler: Handler,
        val writer: RecordingSampleWriter,
    ) {
        @Volatile var player: ExoPlayer? = null
        val failure = AtomicReference<Throwable?>(null)
        val ended = AtomicBoolean(false)
    }

    suspend fun record(
        request: RecordingRequest,
        output: OutputStream,
        now: () -> Long,
        onContainer: (RecordedContainer) -> Unit,
        onBytes: (Long) -> Unit,
    ) {
        onContainer(RecordedContainer.MP4)
        val thread = HandlerThread("rtsp-record").also { it.start() }
        val handler = Handler(thread.looper)
        val writer = RecordingSampleWriter(MuxerSampleSink(CountingOutputStream(output, onBytes)))
        val session = Session(handler, writer)
        val startedAt = now()
        try {
            startPlayer(session, request, thread.looper, forceTcp = false)
            var retriedWithTcp = false
            while (currentCoroutineContext().isActive && now() < request.endAtMs) {
                val failure = session.failure.get()
                if (failure != null) {
                    if (!retriedWithTcp && !writer.started && failure !is UnsupportedRecordingException) {
                        retriedWithTcp = true
                        session.failure.set(null)
                        releasePlayer(session)
                        startPlayer(session, request, thread.looper, forceTcp = true)
                    } else {
                        throw failure as? IOException ?: IOException(failure.message ?: "RTSP-Fehler", failure)
                    }
                }
                if (session.ended.get()) break
                if (!writer.started && now() - startedAt > START_TIMEOUT_MS) {
                    throw IOException("Keine RTSP-Daten empfangen")
                }
                delay(POLL_MS)
            }
        } finally {
            withContext(NonCancellable) {
                releasePlayer(session)
                runCatching { writer.close() }
                thread.quitSafely()
            }
        }
        if (!writer.started) throw IOException("Keine RTSP-Daten empfangen")
    }

    private fun startPlayer(session: Session, request: RecordingRequest, looper: Looper, forceTcp: Boolean) {
        val done = CountDownLatch(1)
        session.handler.post {
            try {
                val source = RtspMediaSource.Factory()
                    .setForceUseRtpTcp(forceTcp)
                    .apply { UserAgents.first(request.userAgent)?.let { setUserAgent(it) } }
                    .createMediaSource(MediaItem.fromUri(request.url))
                val player = ExoPlayer.Builder(context, RtspCopyRenderersFactory(session.writer))
                    .setLooper(looper)
                    .build()
                player.addListener(listener(session))
                player.setMediaSource(source)
                player.prepare()
                player.playWhenReady = true
                session.player = player
            } catch (t: Throwable) {
                session.failure.set(t)
            } finally {
                done.countDown()
            }
        }
        done.await(HANDLER_WAIT_S, TimeUnit.SECONDS)
    }

    private fun listener(session: Session) = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) session.ended.set(true)
        }

        override fun onPlayerError(error: PlaybackException) {
            session.failure.compareAndSet(null, error)
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (tracks.isEmpty) return
            val selected = tracks.groups.count {
                it.isSelected && (it.type == C.TRACK_TYPE_VIDEO || it.type == C.TRACK_TYPE_AUDIO)
            }
            if (selected == 0) {
                session.failure.compareAndSet(
                    null,
                    UnsupportedRecordingException("Codec dieses RTSP-Streams ist nicht aufnehmbar (unterstützt: H.264/H.265/AV1, AAC/AC-3/E-AC-3/Opus)"),
                )
            } else {
                session.writer.setExpectedTracks(selected)
            }
        }
    }

    private fun releasePlayer(session: Session) {
        val done = CountDownLatch(1)
        val posted = session.handler.post {
            try {
                session.player?.release()
            } catch (_: Throwable) {
            } finally {
                session.player = null
                done.countDown()
            }
        }
        if (posted) done.await(HANDLER_WAIT_S, TimeUnit.SECONDS)
    }

    private companion object {
        const val POLL_MS = 250L
        const val START_TIMEOUT_MS = 30_000L
        const val HANDLER_WAIT_S = 10L
    }
}
