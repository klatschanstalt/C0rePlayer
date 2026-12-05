package com.c0replayer.core.player.recording

import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.manifest.AdaptationSet
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.dash.manifest.Representation
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.player.reconnect.ReconnectBackoff
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request

/** Entscheidung, ob ein MPD-Text ungeschützt aufgenommen werden darf (rein textbasiert, ohne Media3). */
object DashProtection {
    /** `true`, wenn das MPD irgendein `ContentProtection`-Element enthält – dann wird nie aufgenommen. */
    fun isProtected(mpdText: String): Boolean = Regex("<\\s*(\\w+:)?ContentProtection\\b").containsMatchIn(mpdText)
}

/**
 * Nimmt ungeschützte DASH-Streams (fMP4, SegmentTemplate/SegmentTimeline/SegmentList) auf, ohne zu dekodieren:
 * MPD laden (Live: periodisch neu), je Spur die Repräsentation mit der höchsten Bitrate wählen, Init-Segment und
 * Segmente anhängen. Getrennte Video-/Audio-Spuren werden über [Fmp4Merger] in **eine** fMP4-Datei vereint.
 * Geschützte MPDs ([DashProtection]) → [ProtectedStreamException]. Nicht-fMP4-Container (WebM, TS) und
 * mehrperiodige Video-on-Demand-MPDs → [UnsupportedRecordingException].
 */
@UnstableApi
class DashRecorder(private val okHttpClient: OkHttpClient) {

    private class Track(val isVideo: Boolean, var representationId: String) {
        var nextSegment = -1L
    }

    private class Loaded(val manifest: DashManifest, val skewMs: Long)

    suspend fun record(
        request: RecordingRequest,
        output: OutputStream,
        now: () -> Long,
        onContainer: (RecordedContainer) -> Unit,
        onBytes: (Long) -> Unit,
    ) {
        onContainer(RecordedContainer.MP4)
        var loaded = load(request)
        val selection = select(loaded.manifest)
        val tracks = listOfNotNull(
            selection.video?.let { Track(true, it.format.id.orEmpty()) },
            selection.audio?.let { Track(false, it.format.id.orEmpty()) },
        )
        if (tracks.isEmpty()) throw UnsupportedRecordingException("Keine aufnehmbare Spur (nur fMP4 wird unterstützt)")

        // Init-Segmente: einzelne Spur unverändert, zwei Spuren zusammengeführt.
        val inits = tracks.map { track -> track to fetchInit(representationOf(loaded.manifest, track), request) }
        var total = 0L
        var audioTrackId: Int? = null
        if (inits.size == 2) {
            val video = inits.first { it.first.isVideo }.second ?: throw UnsupportedRecordingException("Kein Init-Segment")
            val audio = inits.first { !it.first.isVideo }.second ?: throw UnsupportedRecordingException("Kein Init-Segment")
            val merged = Fmp4Merger.mergeInit(video, audio)
            audioTrackId = merged.audioTrackId
            output.write(merged.bytes)
            total += merged.bytes.size
        } else {
            val init = inits[0].second
            if (init != null) {
                output.write(init)
                total += init.size
            }
        }
        onBytes(total)

        val backoff = ReconnectBackoff()
        var failures = 0
        while (currentCoroutineContext().isActive && now() < request.endAtMs) {
            val manifest = loaded.manifest
            val nowUs = (now() + loaded.skewMs) * 1000
            var wrote = false
            var allDone = true
            for (track in tracks) {
                val rep = representationOf(manifest, track)
                val index = rep.getIndex() ?: throw UnsupportedRecordingException("Segmentindex fehlt (nur Segment-Streams)")
                val periodUs = periodDurationUs(manifest)
                val first = index.getFirstAvailableSegmentNum(periodUs, nowUs)
                val count = index.getAvailableSegmentCount(periodUs, nowUs)
                if (count == 0L) {
                    if (manifest.dynamic) allDone = false
                    continue
                }
                val last = if (count < 0) first + LIVE_EDGE_SEGMENTS - 1 else first + count - 1
                if (track.nextSegment < 0) {
                    track.nextSegment = if (manifest.dynamic) maxOf(first, last - LIVE_EDGE_SEGMENTS + 1) else first
                }
                if (track.nextSegment < first) track.nextSegment = first // zu weit zurückgefallen
                while (track.nextSegment <= last && currentCoroutineContext().isActive && now() < request.endAtMs) {
                    val uri = index.getSegmentUrl(track.nextSegment)
                    val bytes = fetch(uri.resolveUriString(baseUrl(rep)), uri.start, uri.length, request)
                    val data = Fmp4Merger.fragment(bytes, if (track.isVideo) null else audioTrackId)
                    output.write(data)
                    total += data.size
                    onBytes(total)
                    track.nextSegment++
                    wrote = true
                }
                if (track.nextSegment <= last || manifest.dynamic) allDone = false
            }
            if (!manifest.dynamic && allDone) break
            if (!wrote) delay(IDLE_POLL_MS)
            if (manifest.dynamic) {
                delay(refreshMs(manifest))
                loaded = try {
                    load(request).also { failures = 0 }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ProtectedStreamException) {
                    throw e
                } catch (e: IOException) {
                    if (++failures > MAX_RECONNECTS) throw e
                    delay(backoff.delayFor(failures))
                    loaded
                }
                if (!loaded.manifest.dynamic) continue
            }
        }
        output.flush()
    }

    private fun load(request: RecordingRequest): Loaded {
        okHttpClient.newCall(httpRequest(request.url, request)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = response.body.source()
            source.request(MAX_MPD_BYTES + 1)
            if (source.buffer.size > MAX_MPD_BYTES) throw IOException("MPD zu groß")
            val bytes = source.buffer.readByteArray()
            if (DashProtection.isProtected(String(bytes, Charsets.UTF_8))) throw ProtectedStreamException()
            val serverDate = response.headers.getDate("Date")?.time
            val skew = serverDate?.let { it - System.currentTimeMillis() }?.takeIf { kotlin.math.abs(it) < MAX_SKEW_MS } ?: 0L
            val manifest = try {
                DashManifestParser().parse(response.request.url.toString().toUri(), ByteArrayInputStream(bytes))
            } catch (e: Exception) {
                throw UnsupportedRecordingException("MPD nicht lesbar")
            }
            return Loaded(manifest, skew)
        }
    }

    private class Selection(val video: Representation?, val audio: Representation?)

    private fun select(manifest: DashManifest): Selection {
        if (manifest.periodCount < 1) throw UnsupportedRecordingException("MPD ohne Periode")
        if (!manifest.dynamic && manifest.periodCount > 1) throw UnsupportedRecordingException("Mehrere Perioden nicht aufnehmbar")
        val sets = periodOf(manifest).adaptationSets
        fun best(type: Int): Representation? = sets.filter { it.type == type }
            .flatMap { it.representations }
            .filter { isFragmentedMp4(it) && it.format.drmInitData == null }
            .maxByOrNull { it.format.bitrate }
        return Selection(best(C.TRACK_TYPE_VIDEO), best(C.TRACK_TYPE_AUDIO))
    }

    private fun isFragmentedMp4(rep: Representation): Boolean {
        val mime = rep.format.containerMimeType?.lowercase().orEmpty()
        return mime == "video/mp4" || mime == "audio/mp4"
    }

    private fun periodOf(manifest: DashManifest) = manifest.getPeriod(if (manifest.dynamic) manifest.periodCount - 1 else 0)

    private fun periodDurationUs(manifest: DashManifest): Long =
        manifest.getPeriodDurationUs(if (manifest.dynamic) manifest.periodCount - 1 else 0)

    private fun representationOf(manifest: DashManifest, track: Track): Representation {
        val sets: List<AdaptationSet> = periodOf(manifest).adaptationSets
        val type = if (track.isVideo) C.TRACK_TYPE_VIDEO else C.TRACK_TYPE_AUDIO
        return sets.filter { it.type == type }.flatMap { it.representations }
            .firstOrNull { it.format.id == track.representationId }
            ?: throw IOException("Repräsentation ${track.representationId} nicht mehr im MPD")
    }

    private fun baseUrl(rep: Representation): String = rep.baseUrls[0].url

    private fun fetchInit(rep: Representation, request: RecordingRequest): ByteArray? {
        val init = rep.getInitializationUri() ?: return null
        return fetch(init.resolveUriString(baseUrl(rep)), init.start, init.length, request)
    }

    private fun refreshMs(manifest: DashManifest): Long {
        val period = manifest.minUpdatePeriodMs.takeIf { it != C.TIME_UNSET && it > 0 } ?: DEFAULT_REFRESH_MS
        return period.coerceIn(MIN_REFRESH_MS, MAX_REFRESH_MS)
    }

    /** Lädt eine (ggf. per Range begrenzte) Ressource vollständig; wiederholt bei Fehlern, damit keine halben Segmente entstehen. */
    private fun fetch(url: String, start: Long, length: Long, request: RecordingRequest): ByteArray {
        var lastError: IOException? = null
        repeat(SEGMENT_RETRIES + 1) {
            try {
                val builder = httpRequestBuilder(url, request)
                if (length != C.LENGTH_UNSET.toLong() && length > 0) builder.header("Range", "bytes=$start-${start + length - 1}")
                else if (start > 0) builder.header("Range", "bytes=$start-")
                return okHttpClient.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    response.body.bytes()
                }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Segment nicht ladbar")
    }

    private fun httpRequest(url: String, request: RecordingRequest): Request = httpRequestBuilder(url, request).build()

    private fun httpRequestBuilder(url: String, request: RecordingRequest): Request.Builder = Request.Builder().url(url).apply {
        UserAgents.first(request.userAgent)?.let { header("User-Agent", it) }
        request.referrer?.let { header("Referer", it) }
    }

    private companion object {
        const val LIVE_EDGE_SEGMENTS = 2L
        const val MAX_RECONNECTS = 6
        const val SEGMENT_RETRIES = 2
        const val MIN_REFRESH_MS = 1_000L
        const val MAX_REFRESH_MS = 10_000L
        const val DEFAULT_REFRESH_MS = 5_000L
        const val IDLE_POLL_MS = 500L
        const val MAX_MPD_BYTES = 4L * 1024 * 1024
        const val MAX_SKEW_MS = 10L * 60 * 1000
    }
}
