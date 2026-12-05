package com.c0replayer.core.player.recording

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.player.engine.SwitchableHttpDataSourceFactory
import com.c0replayer.core.player.engine.StreamMimeResolver
import com.c0replayer.core.player.engine.StreamTypeProbe
import com.c0replayer.core.player.network.SchemeRoutingDataSourceFactory
import com.c0replayer.core.player.reconnect.ReconnectBackoff
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Verschlüsselter/geschützter Stream – wird bewusst nicht aufgenommen (keine DRM-Umgehung). */
class ProtectedStreamException : IOException("Geschützter Stream")

/** Format, das nicht aufgenommen werden kann (z. B. DASH ohne fMP4, RTSP mit nicht kopierbarem Codec). */
class UnsupportedRecordingException(message: String) : IOException(message)

/**
 * Schreibt einen ungeschützten Live-Stream in eine Datei:
 * - **HLS:** Playlist zyklisch laden, neue Segmente in Reihenfolge anhängen (bei fMP4 zuerst das
 *   Init-Segment); Start am Live-Rand. Verschlüsselte Playlists (`#EXT-X-KEY`) → [ProtectedStreamException].
 * - **DASH (fMP4):** MPD laden (Live: periodisch neu), beste Video-/Audio-Repräsentation, Segmente anhängen, Spuren
 *   per [Fmp4Merger] in eine MP4-Datei vereinen ([DashRecorder]). `ContentProtection` → [ProtectedStreamException].
 * - **RTSP:** unsichtbarer zweiter ExoPlayer kopiert die kodierten Samples ohne Dekodierung in fragmentiertes MP4
 *   ([RtspRecorder]; H.264/H.265/AV1, AAC/AC-3/E-AC-3/Opus).
 * - **MPEG-TS über HTTP/UDP/RTP:** Bytes unverändert kopieren (RTP wird entpackt), bei Abbruch mit Backoff
 *   neu verbinden.
 * Endet am Zeitpunkt `endAtMs`, bei Abbruch der Coroutine (Stopp durch Nutzer) oder am Ende einer VOD-Playlist.
 */
@UnstableApi
@Singleton
class StreamRecorder @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val probe: StreamTypeProbe,
    @ApplicationContext private val context: Context,
    @Dispatcher(C0reDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * @param onContainer meldet den erkannten Container (für die Dateiendung), sobald er feststeht.
     * @param onBytes meldet die bisher geschriebene Gesamtgröße.
     */
    suspend fun record(
        request: RecordingRequest,
        output: OutputStream,
        now: () -> Long = System::currentTimeMillis,
        onContainer: (RecordedContainer) -> Unit = {},
        onBytes: (Long) -> Unit = {},
    ) = withContext(ioDispatcher) {
        val mime = StreamMimeResolver.resolve(request.url, null, isLive = true)
            ?: probe.probe(request.url, request.userAgent, request.referrer)
        when (RecorderRoute.forMime(mime)) {
            RecorderKind.HLS -> recordHls(request, output, now, onContainer, onBytes)
            RecorderKind.DASH -> DashRecorder(okHttpClient).record(request, output, now, onContainer, onBytes)
            RecorderKind.RTSP -> RtspRecorder(context).record(request, output, now, onContainer, onBytes)
            RecorderKind.RAW_COPY -> {
                onContainer(RecordedContainer.TS)
                copyRaw(request, output, now, onBytes)
            }
        }
    }

    private suspend fun copyRaw(request: RecordingRequest, output: OutputStream, now: () -> Long, onBytes: (Long) -> Unit) {
        val factory = SchemeRoutingDataSourceFactory(
            SwitchableHttpDataSourceFactory(okHttpClient, request.userAgent, request.referrer),
        )
        val buffer = ByteArray(BUFFER_SIZE)
        val backoff = ReconnectBackoff()
        var total = 0L
        var failures = 0
        while (currentCoroutineContext().isActive && now() < request.endAtMs) {
            val source = factory.createDataSource()
            try {
                source.open(DataSpec(request.url.toUri()))
                failures = 0
                while (currentCoroutineContext().isActive && now() < request.endAtMs) {
                    val read = source.read(buffer, 0, buffer.size)
                    if (read == C.RESULT_END_OF_INPUT) break
                    output.write(buffer, 0, read)
                    total += read
                    onBytes(total)
                }
                if (currentCoroutineContext().isActive && now() < request.endAtMs) {
                    // Stream vom Server beendet: wie ein Abbruch behandeln und neu verbinden.
                    throw IOException("Stream beendet")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (++failures > MAX_RECONNECTS) throw e
                delay(backoff.delayFor(failures))
            } finally {
                runCatching { source.close() }
            }
        }
        output.flush()
    }

    private suspend fun recordHls(
        request: RecordingRequest,
        output: OutputStream,
        now: () -> Long,
        onContainer: (RecordedContainer) -> Unit,
        onBytes: (Long) -> Unit,
    ) {
        var playlistUrl = request.url
        var playlist = fetchPlaylist(playlistUrl, request)
        if (playlist is HlsPlaylist.Master) {
            if (playlist.protected) throw ProtectedStreamException()
            val variant = playlist.variants.maxByOrNull { it.bandwidth } ?: throw UnsupportedRecordingException("Keine Variante")
            playlistUrl = variant.uri
            playlist = fetchPlaylist(playlistUrl, request)
        }
        var lastSequence = -1L
        var initWritten = false
        var total = 0L
        var failures = 0
        val backoff = ReconnectBackoff()
        while (currentCoroutineContext().isActive && now() < request.endAtMs) {
            val media = playlist as? HlsPlaylist.Media ?: throw UnsupportedRecordingException("Keine Media-Playlist")
            if (media.protected) throw ProtectedStreamException()
            if (!initWritten) {
                val init = media.initSegmentUri
                onContainer(if (init != null || media.segments.firstOrNull()?.uri.isFragmentedMp4()) RecordedContainer.MP4 else RecordedContainer.TS)
                if (init != null) total += download(init, request, output)
                initWritten = true
            }
            // Playlist neu gestartet (Sequenz springt zurück): wieder am Live-Rand ansetzen.
            if (lastSequence >= 0 && (media.segments.lastOrNull()?.sequence ?: lastSequence) < lastSequence - SEQUENCE_RESET_GAP) {
                lastSequence = -1
            }
            val pending = when {
                lastSequence >= 0 -> media.segments.filter { it.sequence > lastSequence }
                media.endList -> media.segments
                else -> media.segments.takeLast(LIVE_EDGE_SEGMENTS)
            }
            for (segment in pending) {
                if (!currentCoroutineContext().isActive || now() >= request.endAtMs) break
                total += download(segment.uri, request, output)
                lastSequence = segment.sequence
                onBytes(total)
            }
            if (media.endList && (pending.isEmpty() || lastSequence == media.segments.last().sequence)) break
            delay((media.targetDurationSec * 500).toLong().coerceIn(MIN_REFRESH_MS, MAX_REFRESH_MS))
            playlist = try {
                fetchPlaylist(playlistUrl, request).also { failures = 0 }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (++failures > MAX_RECONNECTS) throw e
                delay(backoff.delayFor(failures))
                media
            }
        }
        output.flush()
    }

    private fun fetchPlaylist(url: String, request: RecordingRequest): HlsPlaylist {
        okHttpClient.newCall(httpRequest(url, request)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = response.body.source()
            // Lädt bis zum Ende oder bis knapp über die Grenze – schützt vor endlosen/fehlerhaften Antworten.
            source.request(MAX_PLAYLIST_BYTES + 1)
            if (source.buffer.size > MAX_PLAYLIST_BYTES) throw IOException("Playlist zu groß")
            val text = source.buffer.readUtf8()
            return HlsPlaylistParser.parse(text, response.request.url.toString()) ?: throw UnsupportedRecordingException("Keine HLS-Playlist")
        }
    }

    /**
     * Lädt ein Segment vollständig in den Speicher und schreibt es erst dann – so hinterlässt ein
     * Wiederholversuch keine halben Segmente in der Datei. HLS-Segmente sind wenige MB groß.
     */
    private fun download(url: String, request: RecordingRequest, output: OutputStream): Long {
        var lastError: IOException? = null
        repeat(SEGMENT_RETRIES + 1) {
            try {
                val bytes = okHttpClient.newCall(httpRequest(url, request)).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    response.body.bytes()
                }
                output.write(bytes)
                return bytes.size.toLong()
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Segment nicht ladbar")
    }

    private fun httpRequest(url: String, request: RecordingRequest): Request = Request.Builder().url(url)
        .apply {
            UserAgents.first(request.userAgent)?.let { header("User-Agent", it) }
            request.referrer?.let { header("Referer", it) }
        }
        .build()

    private fun String?.isFragmentedMp4(): Boolean {
        val path = this?.substringBefore('?')?.lowercase() ?: return false
        return path.endsWith(".m4s") || path.endsWith(".mp4") || path.endsWith(".cmfv")
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        const val MAX_RECONNECTS = 6
        const val SEGMENT_RETRIES = 2
        const val LIVE_EDGE_SEGMENTS = 2
        const val SEQUENCE_RESET_GAP = 10
        const val MIN_REFRESH_MS = 1_000L
        const val MAX_REFRESH_MS = 10_000L
        const val MAX_PLAYLIST_BYTES = 4L * 1024 * 1024
    }
}
