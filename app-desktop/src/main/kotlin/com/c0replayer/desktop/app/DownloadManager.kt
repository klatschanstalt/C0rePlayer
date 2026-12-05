package com.c0replayer.desktop.app

import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.UserAgents
import com.c0replayer.desktop.ui.PlaybackRequest
import java.io.File
import java.io.IOException
import java.util.Properties
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Ein Eintrag der Download-Liste (ohne Zugangsdaten). */
data class DownloadItem(
    val id: String,
    val contentKey: String,
    val title: String,
    val kindLabel: String,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val fileName: String,
    /** `true`, wenn der Download nie moeglich ist (HLS-Live-Stream, DRM): kein Fortsetzen. */
    val unsupported: Boolean = false,
    /** Grund des Fehlschlags bei HLS-Downloads (fuer die Anzeige), sonst `null`. */
    val failure: HlsFailure? = null,
) {
    val progress: Float get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * Datei-Downloads (mp4/mkv/ts ...) ueber OkHttp mit Pause/Fortsetzen per HTTP-Range. Persistenz in
 * `downloads/index.properties` (nur credential-freie URL; beim Fortsetzen wird neu aufgeloest).
 * HLS-VOD (m3u8) laedt [HlsDownloader] segmentweise (TS/fMP4, AES-128); Live und DRM werden abgelehnt.
 */
class DownloadManager(private val graph: AppGraph) {
    private val dir = File(graph.dataDir, "downloads").apply { mkdirs() }
    private val indexFile = File(dir, "index.properties")
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private class Meta(val sourceId: Long, val persistentUrl: String)

    private val meta = HashMap<String, Meta>()
    private val jobs = HashMap<String, Job>()
    private val lock = Any()

    init {
        load()
    }

    /** Startet einen Download; `sourceId` wird zum erneuten Aufloesen beim Fortsetzen gebraucht. */
    fun start(request: PlaybackRequest, sourceId: Long, kindLabel: String = ""): String? {
        val target = request.progress ?: return null
        synchronized(lock) {
            _items.value.firstOrNull { it.contentKey == target.contentKey && it.state != DownloadState.FAILED }
                ?.let { return it.id }
        }
        val id = UUID.randomUUID().toString()
        // HLS: Platzhalter-Endung ts; die endgueltige Endung (ts/mp4) steht erst nach dem Lesen der Playlist fest.
        val ext = if (HlsParser.isHlsUrl(target.persistentUrl)) "ts" else extensionOf(target.persistentUrl)
        val item = DownloadItem(
            id, target.contentKey, request.title, kindLabel, DownloadState.QUEUED, 0, 0,
            fileName = "${safe(request.title)}_${id.take(6)}.$ext",
)
        synchronized(lock) {
            meta[id] = Meta(sourceId, target.persistentUrl)
            _items.update { listOf(item) + it }
        }
        launch(id, request.url, request.userAgent, request.referrer)
        persist()
        return id
    }

    fun pause(id: String) {
        synchronized(lock) { jobs.remove(id) }?.cancel()
        update(id) { if (it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED) it.copy(state = DownloadState.PAUSED) else it }
        persist()
    }

    fun resume(id: String) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.COMPLETED || item.unsupported) return
        val m = synchronized(lock) { meta[id] } ?: return
        update(id) { it.copy(state = DownloadState.QUEUED, failure = null) }
        val job = graph.scope.launch(Dispatchers.IO) {
            val stream = try {
                graph.contentResolver.resolvePlayback(m.sourceId, m.persistentUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (stream == null) {
                update(id) { it.copy(state = DownloadState.FAILED) }
                persist()
            } else {
                run(id, stream.url, stream.userAgent, stream.referrer)
            }
        }
        synchronized(lock) { jobs[id] = job }
    }

    /** Bricht ab und loescht Eintrag samt Datei. */
    fun remove(id: String) {
        val item = _items.value.firstOrNull { it.id == id }
        synchronized(lock) { jobs.remove(id) }?.cancel()
        synchronized(lock) {
            meta.remove(id)
            _items.update { list -> list.filterNot { it.id == id } }
        }
        item?.let {
            File(dir, it.fileName).delete()
            File(dir, it.fileName + ".part").delete()
            // HLS: Teile (.part), Audiodatei (<stem>.audio.*), Sidecar (<stem>.hls) und Temp-Ordner.
            val stem = it.fileName.substringBeforeLast('.')
            dir.listFiles()?.filter { f -> f.name.startsWith("$stem.") }?.forEach { f -> f.deleteRecursively() }
        }
        persist()
    }

    /** Fertige lokale Datei zu einem Inhalt (oder `null`). */
    fun localFileFor(contentKey: String): File? =
        _items.value.firstOrNull { it.contentKey == contentKey && it.state == DownloadState.COMPLETED }
            ?.let { File(dir, it.fileName) }?.takeIf { it.isFile }

    fun fileOf(item: DownloadItem): File = File(dir, item.fileName)

    /** Belegter Speicher des Download-Ordners in Bytes. */
    fun usedBytes(): Long = dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    private fun launch(id: String, url: String, ua: String?, ref: String?) {
        val job = graph.scope.launch(Dispatchers.IO) { run(id, url, ua, ref) }
        synchronized(lock) { jobs[id] = job }
    }

    private suspend fun run(id: String, url: String, ua: String?, ref: String?) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        val part = File(dir, item.fileName + ".part")
        val target = File(dir, item.fileName)
        if (HlsParser.isHlsUrl(url)) {
            runHls(id, url, ua, ref)
            return
        }
        try {
            update(id) { it.copy(state = DownloadState.DOWNLOADING, failure = null) }
            var offset = if (part.isFile) part.length() else 0L
            // User-Agent-Liste: bei 401/403 wird der nächste Eintrag versucht.
            val agents = UserAgents.parse(ua).ifEmpty { listOf(null) }
            var response: okhttp3.Response? = null
            for ((index, agent) in agents.withIndex()) {
                val builder = Request.Builder().url(url)
                agent?.let { builder.header("User-Agent", it) }
                ref?.let { builder.header("Referer", it) }
                if (offset > 0) builder.header("Range", "bytes=$offset-")
                val attempt = graph.okHttp.newCall(builder.build()).execute()
                if (attempt.code in UserAgents.PLAYBACK_RETRY_CODES && index < agents.lastIndex) {
                    attempt.close()
                    continue
                }
                response = attempt
                break
            }
            checkNotNull(response).use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val type = resp.header("Content-Type").orEmpty().lowercase()
                if (HlsParser.isHlsContentType(type) || (offset == 0L && HlsParser.looksLikeHls(resp.peekBody(16).string()))) {
                    runHls(id, url, ua, ref)
                    return
                }
                if (offset > 0 && resp.code != 206) {
                    offset = 0
                    part.delete()
                }
                val body = resp.body ?: throw IOException("empty")
                val total = body.contentLength().let { if (it > 0) it + offset else 0L }
                var done = offset
                var lastUi = 0L
                java.io.FileOutputStream(part, offset > 0).use { out ->
                    val buf = ByteArray(64 * 1024)
                    val input = body.byteStream()
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (!currentCoroutineContext().isActive) throw CancellationException()
                        out.write(buf, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastUi > 300) {
                            lastUi = now
                            update(id) { it.copy(bytesDownloaded = done, totalBytes = total) }
                        }
                    }
                }
                target.delete()
                if (!part.renameTo(target)) throw IOException("rename")
                update(id) { it.copy(state = DownloadState.COMPLETED, bytesDownloaded = done, totalBytes = maxOf(total, done)) }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { /* Zustand setzt pause()/remove() */ }
            throw e
        } catch (_: Exception) {
            update(id) { it.copy(state = DownloadState.FAILED) }
        } finally {
            synchronized(lock) { jobs.remove(id) }
            persist()
        }
    }

    /** HLS-VOD-Download ueber [HlsDownloader]; Pause/Abbruch ueber Coroutine-Cancel, Fortsetzen per Sidecar. */
    private suspend fun runHls(id: String, url: String, ua: String?, ref: String?) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        val stem = File(dir, item.fileName.substringBeforeLast('.'))
        try {
            update(id) { it.copy(state = DownloadState.DOWNLOADING, failure = null) }
            var lastUi = 0L
            val result = HlsDownloader(graph.okHttp, UserAgents.parse(ua), ref).download(url, stem) { p ->
                val now = System.currentTimeMillis()
                if (now - lastUi > 300) {
                    lastUi = now
                    update(id) { it.copy(bytesDownloaded = p.bytes, totalBytes = p.estimatedTotal) }
                }
            }
            update(id) {
                it.copy(
                    state = DownloadState.COMPLETED, fileName = result.video.name,
                    bytesDownloaded = result.bytes, totalBytes = result.bytes, failure = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HlsException) {
            val never = e.failure == HlsFailure.LIVE || e.failure == HlsFailure.DRM
            update(id) { it.copy(state = DownloadState.FAILED, unsupported = never, failure = e.failure) }
        } catch (_: Exception) {
            update(id) { it.copy(state = DownloadState.FAILED, failure = HlsFailure.NETWORK) }
        } finally {
            synchronized(lock) { jobs.remove(id) }
            persist()
        }
    }

    private fun update(id: String, f: (DownloadItem) -> DownloadItem) {
        _items.update { list -> list.map { if (it.id == id) f(it) else it } }
    }

    private fun persist() {
        try {
            val p = Properties()
            synchronized(lock) {
                _items.value.forEachIndexed { i, it ->
                    val m = meta[it.id] ?: return@forEachIndexed
                    p["$i.id"] = it.id
                    p["$i.key"] = it.contentKey
                    p["$i.title"] = it.title
                    p["$i.kind"] = it.kindLabel
                    p["$i.state"] = it.state.name
                    p["$i.bytes"] = it.bytesDownloaded.toString()
                    p["$i.total"] = it.totalBytes.toString()
                    p["$i.file"] = it.fileName
                    p["$i.src"] = m.sourceId.toString()
                    p["$i.url"] = m.persistentUrl
                    p["$i.unsup"] = it.unsupported.toString()
                    it.failure?.let { f -> p["$i.failure"] = f.name }
                }
                indexFile.writer(Charsets.UTF_8).use { p.store(it, null) }
            }
        } catch (_: IOException) {
        }
    }

    private fun load() {
        if (!indexFile.isFile) return
        try {
            val p = Properties()
            indexFile.reader(Charsets.UTF_8).use { p.load(it) }
            val list = ArrayList<DownloadItem>()
            var i = 0
            while (p.getProperty("$i.id") != null) {
                val id = p.getProperty("$i.id")
                val state = runCatching { DownloadState.valueOf(p.getProperty("$i.state")) }.getOrDefault(DownloadState.PAUSED)
                val fixed = if (state == DownloadState.COMPLETED || state == DownloadState.FAILED) state else DownloadState.PAUSED
                val file = p.getProperty("$i.file").orEmpty()
                val partLen = File(dir, "$file.part").takeIf { it.isFile }?.length() ?: 0L
                list += DownloadItem(
                    id, p.getProperty("$i.key").orEmpty(), p.getProperty("$i.title").orEmpty(),
                    p.getProperty("$i.kind").orEmpty(), fixed,
                    p.getProperty("$i.bytes")?.toLongOrNull().let { saved ->
                        if (fixed == DownloadState.PAUSED) maxOf(partLen, saved ?: 0L) else saved ?: 0L
                    },
                    p.getProperty("$i.total")?.toLongOrNull() ?: 0L, file,
                    p.getProperty("$i.unsup") == "true",
                    p.getProperty("$i.failure")?.let { f -> runCatching { HlsFailure.valueOf(f) }.getOrNull() },
                )
                meta[id] = Meta(p.getProperty("$i.src")?.toLongOrNull() ?: 0L, p.getProperty("$i.url").orEmpty())
                i++
            }
            _items.value = list
        } catch (_: Exception) {
        }
    }

    private fun extensionOf(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..4 && ext.all { it.isLetterOrDigit() }) ext else "mp4"
    }

    private fun safe(s: String): String =
        s.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').take(60).ifEmpty { "download" }
}
