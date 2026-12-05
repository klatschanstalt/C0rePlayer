package com.c0replayer.desktop.app

import com.c0replayer.core.model.UserAgents
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.Properties
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Fortschritt eines HLS-Downloads (Segmente gesamt = Video + ggf. Audio). */
class HlsProgress(val segmentsDone: Int, val segmentsTotal: Int, val bytes: Long, val estimatedTotal: Long)

/** Ergebnis: Videodatei (`.ts`/`.mp4`) und optional separate Audiodatei (`<stem>.audio.<ext>`). */
class HlsResult(val video: File, val audio: File?, val bytes: Long)

/**
 * Laedt ein HLS-VOD (Master- oder Media-Playlist) ohne native Abhaengigkeit als eine Datei herunter:
 * TS-Segmente werden aneinandergehaengt (`.ts`), fMP4 (Init + Segmente) ergibt `.mp4`. Eine separate
 * Audio-Rendition wird als zweite Datei daneben abgelegt. AES-128 (identity) wird entschluesselt;
 * SAMPLE-AES/DRM wird abgelehnt (keine Umgehung). Segmente werden je maximal [parallel]-fach parallel
 * in Temp-Dateien geladen und der Reihe nach angehaengt (Speicher bleibt klein). Fortschritt wird in
 * `<stem>.hls` gesichert, sodass nach Abbruch bereits angehaengte Segmente uebersprungen werden.
 * Eine Instanz fuer einen Download gleichzeitig.
 */
class HlsDownloader(
    private val client: OkHttpClient,
    userAgents: List<String> = emptyList(),
    private val referrer: String? = null,
    private val parallel: Int = 3,
    private val maxHeight: Int? = null,
    private val retryDelayMs: Long = 500L,
    private val minFreeBytes: Long = 8L * 1024 * 1024,
) {
    private val agents: List<String?> = userAgents.ifEmpty { listOf(null) }

    @Volatile
    private var agentIdx = 0

    @Volatile
    private var spaceDir: File? = null
    private val keyCache = HashMap<String, ByteArray>()

    private class HttpStatusException(val code: Int) : IOException("HTTP $code") {
        val retryable: Boolean get() = code >= 500 || code == 408 || code == 429
    }

    private class Track(val tag: String, val playlist: HlsMediaPlaylist, val ext: String, val part: File, val target: File)

    /** @param stem Zieldatei ohne Endung (im Download-Ordner); die Endung bestimmt der Downloader. */
    suspend fun download(playlistUrl: String, stem: File, onProgress: (HlsProgress) -> Unit = {}): HlsResult =
        withContext(Dispatchers.IO) {
            val dir = stem.absoluteFile.parentFile ?: throw HlsException(HlsFailure.INVALID, "Zielordner fehlt")
            spaceDir = dir
            dir.mkdirs()
            if (diskLow()) throw HlsException(HlsFailure.DISK_FULL, "Zu wenig Speicherplatz")

            val rootText = fetchText(playlistUrl)
            if (!HlsParser.looksLikeHls(rootText)) throw HlsException(HlsFailure.INVALID, "Keine HLS-Playlist")
            val video: HlsMediaPlaylist
            var audio: HlsMediaPlaylist? = null
            if (HlsParser.isMaster(rootText)) {
                val master = HlsParser.parseMaster(rootText, playlistUrl.toHttpUrl())
                val variant = HlsParser.pickVariant(master.variants, maxHeight)
                    ?: throw HlsException(HlsFailure.INVALID, "Keine Variante in der Master-Playlist")
                video = HlsParser.parseMedia(fetchText(variant.url), variant.url.toHttpUrl())
                HlsParser.pickAudio(master, variant)?.url?.let { aUrl ->
                    audio = HlsParser.parseMedia(fetchText(aUrl), aUrl.toHttpUrl())
                }
            } else {
                video = HlsParser.parseMedia(rootText, playlistUrl.toHttpUrl())
            }
            for (p in listOfNotNull(video, audio)) {
                if (!p.endList) {
                    throw HlsException(HlsFailure.LIVE, "Live-Stream: bitte aufnehmen statt herunterladen")
                }
                if (p.segments.isEmpty()) throw HlsException(HlsFailure.INVALID, "Playlist ohne Segmente")
            }

            val vExt = if (video.isFmp4) "mp4" else "ts"
            val tracks = ArrayList<Track>()
            tracks += Track("v", video, vExt, File(dir, "${stem.name}.$vExt.part"), File(dir, "${stem.name}.$vExt"))
            audio?.let {
                val aExt = if (it.isFmp4) "mp4" else "ts"
                tracks += Track("a", it, aExt, File(dir, "${stem.name}.audio.$aExt.part"), File(dir, "${stem.name}.audio.$aExt"))
            }

            val sidecar = File(dir, "${stem.name}.hls")
            val tmpDir = File(dir, "${stem.name}.hls.tmp")
            tmpDir.deleteRecursively()
            tmpDir.mkdirs()
            val props = Properties().also { p -> if (sidecar.isFile) runCatching { sidecar.reader(Charsets.UTF_8).use { p.load(it) } } }

            val totalSegs = tracks.sumOf { it.playlist.segments.size }
            val doneSegs = java.util.concurrent.atomic.AtomicInteger(0)
            val bytes = AtomicLong(0)
            // Bereits gesicherten Fortschritt gueltiger Spuren uebernehmen.
            val starts = HashMap<String, Int>()
            for (t in tracks) {
                val n = t.playlist.segments.size
                val done = props.getProperty("done.${t.tag}")?.toIntOrNull() ?: 0
                val len = props.getProperty("len.${t.tag}")?.toLongOrNull() ?: 0L
                val valid = done in 1..n && props.getProperty("segs.${t.tag}") == n.toString() &&
                    props.getProperty("ext.${t.tag}") == t.ext && t.part.isFile && t.part.length() >= len
                if (valid) {
                    RandomAccessFile(t.part, "rw").use { it.setLength(len) }
                    starts[t.tag] = done
                    doneSegs.addAndGet(done)
                    bytes.addAndGet(len)
                } else {
                    t.part.delete()
                    starts[t.tag] = 0
                    props.setProperty("segs.${t.tag}", n.toString())
                    props.setProperty("ext.${t.tag}", t.ext)
                    props.setProperty("done.${t.tag}", "0")
                    props.setProperty("len.${t.tag}", "0")
                }
            }
            fun report() {
                val d = doneSegs.get()
                val b = bytes.get()
                val est = if (d > 0) b * totalSegs / d else 0L
                onProgress(HlsProgress(d, totalSegs, b, maxOf(est, b)))
            }
            fun save() = runCatching { sidecar.writer(Charsets.UTF_8).use { props.store(it, null) } }
            save()
            report()

            for (t in tracks) {
                runTrack(t, starts.getValue(t.tag), tmpDir) { done, len ->
                    props.setProperty("done.${t.tag}", done.toString())
                    props.setProperty("len.${t.tag}", len.toString())
                    save()
                    doneSegs.incrementAndGet()
                    bytes.set(tracks.sumOf { tr -> props.getProperty("len.${tr.tag}")?.toLongOrNull() ?: 0L })
                    report()
                }
            }

            for (t in tracks) {
                t.target.delete()
                if (!t.part.renameTo(t.target)) throw IOException("rename")
            }
            sidecar.delete()
            tmpDir.deleteRecursively()
            val total = tracks.sumOf { it.target.length() }
            onProgress(HlsProgress(totalSegs, totalSegs, total, total))
            HlsResult(tracks[0].target, tracks.getOrNull(1)?.target, total)
        }

    private suspend fun runTrack(t: Track, start: Int, tmpDir: File, committed: (done: Int, len: Long) -> Unit) {
        val segs = t.playlist.segments
        if (start >= segs.size) return
        var len = t.part.takeIf { it.isFile }?.length() ?: 0L
        var lastMap: String? = if (start > 0) segs[start - 1].map?.ident else null
        java.io.FileOutputStream(t.part, true).use { out ->
            coroutineScope {
                val sem = Semaphore(parallel.coerceAtLeast(1))
                val queue = Channel<Pair<Int, Deferred<File>>>(Channel.UNLIMITED)
                launch {
                    for (i in start until segs.size) {
                        sem.acquire()
                        val seg = segs[i]
                        queue.send(i to async { fetchSegment(seg, File(tmpDir, "${t.tag}$i.seg")) })
                    }
                    queue.close()
                }
                for ((i, deferred) in queue) {
                    val file = deferred.await()
                    val seg = segs[i]
                    seg.map?.let { m ->
                        if (m.ident != lastMap) {
                            val init = File(tmpDir, "${t.tag}$i.init")
                            val iv = m.keyIv ?: HlsParser.ivFromSequence(seg.sequence)
                            fetchTo(m.url, m.length, m.offset, m.keyUrl, iv, init)
                            len += appendTo(out, init)
                            lastMap = m.ident
                        }
                    }
                    len += appendTo(out, file)
                    sem.release()
                    committed(i + 1, len)
                }
            }
        }
    }

    private fun appendTo(out: java.io.OutputStream, file: File): Long {
        try {
            file.inputStream().use { it.copyTo(out, 64 * 1024) }
            out.flush()
        } catch (e: IOException) {
            if (diskLow()) throw HlsException(HlsFailure.DISK_FULL, "Zu wenig Speicherplatz", e)
            throw e
        }
        val n = file.length()
        file.delete()
        return n
    }

    private suspend fun fetchSegment(seg: HlsSegment, dest: File): File {
        val iv = seg.key?.let { it.iv ?: HlsParser.ivFromSequence(seg.sequence) }
        fetchTo(seg.url, seg.length, seg.offset, seg.key?.url, iv, dest)
        return dest
    }

    private suspend fun fetchTo(url: String, length: Long?, offset: Long?, keyUrl: String?, iv: ByteArray?, dest: File) {
        if (diskLow()) throw HlsException(HlsFailure.DISK_FULL, "Zu wenig Speicherplatz")
        val keyBytes = keyUrl?.let { keyBytes(it) }
        retrying {
            val range = if (length != null) "bytes=${offset ?: 0}-${(offset ?: 0) + length - 1}" else null
            open(url, range).use { resp ->
                val body = resp.body ?: throw IOException("empty")
                var input: InputStream = body.byteStream()
                var remaining = length ?: Long.MAX_VALUE
                if (range != null && resp.code == 200) skipFully(input, offset ?: 0)
                if (keyBytes != null && iv != null) {
                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                    // Verschluesselte Bytes zuerst auf die Range begrenzen, dann entschluesseln.
                    input = CipherInputStream(BoundedInputStream(input, remaining), cipher)
                    remaining = Long.MAX_VALUE
                }
                dest.delete()
                try {
                    dest.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (remaining > 0) {
                            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                            if (n < 0) break
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            out.write(buf, 0, n)
                            remaining -= n
                        }
                    }
                } catch (e: IOException) {
                    if (diskLow()) throw HlsException(HlsFailure.DISK_FULL, "Zu wenig Speicherplatz", e)
                    throw e
                }
            }
        }
    }

    private class BoundedInputStream(private val inner: InputStream, private var left: Long) : InputStream() {
        override fun read(): Int {
            if (left <= 0) return -1
            val b = inner.read()
            if (b >= 0) left--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val n = inner.read(b, off, minOf(len.toLong(), left).toInt())
            if (n > 0) left -= n
            return n
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var left = count
        val buf = ByteArray(8192)
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) throw IOException("eof")
            left -= n
        }
    }

    private suspend fun keyBytes(url: String): ByteArray {
        synchronized(keyCache) { keyCache[url] }?.let { return it }
        val bytes = retrying { open(url, null).use { it.body?.bytes() ?: throw IOException("empty") } }
        if (bytes.size != 16) throw HlsException(HlsFailure.INVALID, "Ungueltiger AES-128-Schluessel")
        synchronized(keyCache) { keyCache[url] = bytes }
        return bytes
    }

    private suspend fun fetchText(url: String): String = retrying {
        open(url, null).use { resp ->
            val body = resp.body ?: throw IOException("empty")
            if (body.contentLength() > MAX_PLAYLIST_BYTES) throw HlsException(HlsFailure.INVALID, "Playlist zu gross")
            body.string()
        }
    }

    private fun open(url: String, range: String?): Response {
        var idx = agentIdx.coerceIn(0, agents.lastIndex)
        while (true) {
            val b = Request.Builder().url(url)
            agents[idx]?.let { b.header("User-Agent", it) }
            referrer?.let { b.header("Referer", it) }
            range?.let { b.header("Range", it) }
            val resp = client.newCall(b.build()).execute()
            if (resp.code in UserAgents.PLAYBACK_RETRY_CODES && idx < agents.lastIndex) {
                resp.close()
                idx++
                continue
            }
            agentIdx = idx
            if (!resp.isSuccessful) {
                val code = resp.code
                resp.close()
                throw HttpStatusException(code)
            }
            return resp
        }
    }

    private suspend fun <T> retrying(block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HlsException) {
                throw e
            } catch (e: IOException) {
                if (diskLow()) throw HlsException(HlsFailure.DISK_FULL, "Zu wenig Speicherplatz", e)
                val retryable = e !is HttpStatusException || e.retryable
                attempt++
                if (!retryable || attempt >= MAX_ATTEMPTS) throw HlsException(HlsFailure.NETWORK, e.message ?: "Netzwerkfehler", e)
                delay(retryDelayMs shl (attempt - 1))
            }
        }
    }

    private fun diskLow(): Boolean = spaceDir?.usableSpace?.let { it in 0 until minFreeBytes } ?: false

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val MAX_PLAYLIST_BYTES = 16L * 1024 * 1024
    }
}

/** Zuordnung einer heruntergeladenen HLS-Videodatei zu ihrer separaten Audiodatei. */
object HlsSidecar {
    /** `<stem>.audio.ts|mp4` neben `<stem>.ts|mp4`; `null`, wenn keine existiert. */
    fun audioFor(video: File): File? {
        val dir = video.absoluteFile.parentFile ?: return null
        if (!video.isFile) return null
        val stem = video.name.substringBeforeLast('.', "")
        if (stem.isEmpty()) return null
        return listOf("ts", "mp4").map { File(dir, "$stem.audio.$it") }.firstOrNull { it.isFile }
    }
}
