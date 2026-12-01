package com.c0replayer.core.player.download

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.DefaultDownloadIndex
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.offline.Downloader
import androidx.media3.exoplayer.offline.DownloaderFactory
import androidx.media3.exoplayer.scheduler.Requirements
import com.c0replayer.core.common.dispatchers.ApplicationScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.database.dao.DownloadDao
import com.c0replayer.core.database.entity.DownloadEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONException
import org.json.JSONObject

/** Was heruntergeladen werden soll (VOD-Film, Episode oder Catch-up-Aufnahme). */
data class DownloadTarget(
    val contentKey: String,
    val title: String,
    val url: String,
    val posterUrl: String? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
)

/**
 * Inhalt von [DownloadRequest.data]: Titel plus HTTP-Header des Downloads. Media3 persistiert die
 * Request-Daten im DownloadIndex, daher stehen User-Agent/Referrer auch nach einem App-Neustart beim
 * Fortsetzen des Downloads zur Verfügung.
 */
data class DownloadRequestData(
    val title: String,
    val userAgent: String? = null,
    val referrer: String? = null,
) {
    fun encode(): ByteArray = JSONObject()
        .put(KEY_VERSION, 1)
        .put(KEY_TITLE, title)
        .apply {
            userAgent?.let { put(KEY_USER_AGENT, it) }
            referrer?.let { put(KEY_REFERRER, it) }
        }
        .toString()
        .encodeToByteArray()

    companion object {
        private const val KEY_VERSION = "v"
        private const val KEY_TITLE = "title"
        private const val KEY_USER_AGENT = "userAgent"
        private const val KEY_REFERRER = "referrer"

        /** Liest neue (JSON) wie alte Requests (nur UTF-8-Titel, ohne Header) robust ein. */
        fun decode(bytes: ByteArray): DownloadRequestData {
            val text = bytes.decodeToString()
            val json = parseJsonOrNull(text)?.takeIf { it.has(KEY_VERSION) }
                ?: return DownloadRequestData(title = text)
            return DownloadRequestData(
                title = json.optString(KEY_TITLE, ""),
                userAgent = json.optStringOrNull(KEY_USER_AGENT),
                referrer = json.optStringOrNull(KEY_REFERRER),
            )
        }

        private fun parseJsonOrNull(text: String): JSONObject? =
            if (!text.trimStart().startsWith("{")) {
                null
            } else {
                try {
                    JSONObject(text)
                } catch (e: JSONException) {
                    null
                }
            }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) getString(key).takeIf { it.isNotBlank() } else null
    }
}

/**
 * Offline-Downloads über den Media3 [DownloadManager] in einen eigenen, nie automatisch geleerten Cache.
 * Der Zustand wird zusätzlich in Room gespiegelt, damit die UI Titel/Poster ohne Media3-Index anzeigen kann.
 */
@UnstableApi
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val downloadDao: DownloadDao,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
    private val contentResolver: ContentResolver,
) {
    private val legacyChecked = AtomicBoolean(false)
    private val databaseProvider by lazy { StandaloneDatabaseProvider(context) }

    val cache: Cache by lazy {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "offline")
        SimpleCache(dir, NoOpCacheEvictor(), databaseProvider)
    }

    /**
     * Entspricht dem Media3-Komfortkonstruktor (gleicher DownloadIndex → bestehende Downloads bleiben
     * erhalten), aber mit [HeaderAwareDownloaderFactory], damit jeder Download seine eigenen HTTP-Header nutzt.
     */
    val downloadManager: DownloadManager by lazy {
        DownloadManager(
            context,
            DefaultDownloadIndex(databaseProvider),
            HeaderAwareDownloaderFactory(Executors.newFixedThreadPool(2)),
        ).apply {
            maxParallelDownloads = 2
            requirements = Requirements(Requirements.NETWORK)
            addListener(StateMirror())
        }.also { sanitizeLegacyDownloads() }
    }

    val downloads: Flow<List<OfflineDownload>> = downloadDao.observeAll().map { list -> list.map { it.asModel() } }

    /** Liest bereits heruntergeladene Daten aus dem Cache, ohne beim Streaming neue Daten hineinzuschreiben. */
    fun cacheReadingFactory(upstream: DataSource.Factory): DataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(resolving(upstream))
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /**
     * Setzt vor dem Öffnen der Upstream-Quelle Zugangsdaten in credential-freie Platzhalter-URIs (`c0re://...`) ein.
     * Cache-Schlüssel und Download-Index behalten so die Platzhalter-URI (Audit CP-01); normale URIs bleiben unberührt.
     */
    private fun resolving(upstream: DataSource.Factory): DataSource.Factory =
        ResolvingDataSource.Factory(upstream, PlaceholderResolver(contentResolver))

    private class PlaceholderResolver(private val contentResolver: ContentResolver) : ResolvingDataSource.Resolver {
        override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
            if (dataSpec.uri.scheme != SourceUrls.SCHEME) return dataSpec
            val placeholder = dataSpec.uri.toString()
            // Läuft auf dem Lade-Thread (nie auf Main) – kurzes, blockierendes Auflösen aus dem SecureStorage.
            val real = runBlocking(Dispatchers.IO) { contentResolver.resolveUrl(placeholder) }
                ?: throw IOException("Zugangsdaten der Quelle nicht verfügbar")
            return dataSpec.buildUpon().setUri(real.toUri()).setKey(dataSpec.key ?: placeholder).build()
        }
    }

    fun enqueue(target: DownloadTarget, serviceClass: Class<out DownloadService> = C0reDownloadService::class.java) {
        val id = target.contentKey
        val request = DownloadRequest.Builder(id, target.url.toUri())
            .setMimeType(mimeTypeFor(target.url))
            .apply { if (SourceUrls.isPlaceholder(target.url)) setCustomCacheKey(target.url) }
            .setData(DownloadRequestData(target.title, target.userAgent, target.referrer).encode())
            .build()
        scope.launch {
            downloadDao.upsert(
                DownloadEntity(
                    id = id, contentKey = target.contentKey, title = target.title, posterUrl = target.posterUrl,
                    uri = target.url, state = DownloadState.QUEUED, bytesDownloaded = 0, totalBytes = -1,
                    createdAt = clock.nowMs(),
                ),
            )
        }
        DownloadService.sendAddDownload(context, serviceClass, request, /* foreground = */ false)
    }

    fun remove(id: String, serviceClass: Class<out DownloadService> = C0reDownloadService::class.java) {
        DownloadService.sendRemoveDownload(context, serviceClass, id, false)
        scope.launch { downloadDao.delete(id) }
    }

    fun pauseAll() = DownloadService.sendPauseDownloads(context, C0reDownloadService::class.java, false)
    fun resumeAll() = DownloadService.sendResumeDownloads(context, C0reDownloadService::class.java, false)

    /**
     * Einmalig nach dem Update auf v6: Downloads, die noch mit einer Token-URL im Media3-Index stehen (Room-Zeile
     * ist bereits auf den Platzhalter migriert), werden mit der Platzhalter-URI neu eingereiht – der Inhalt wird
     * dabei erneut geladen, weil sich der Cache-Schlüssel ändert. Einträge ohne Platzhalter (z. B. M3U) bleiben.
     */
    fun sanitizeLegacyDownloads() {
        if (!legacyChecked.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                val legacy = mutableListOf<DownloadRequest>()
                DefaultDownloadIndex(databaseProvider).getDownloads().use { cursor ->
                    while (cursor.moveToNext()) {
                        val request = cursor.download.request
                        if (request.uri.scheme != SourceUrls.SCHEME) legacy += request
                    }
                }
                for (old in legacy) {
                    val placeholder = downloadDao.get(old.id)?.uri?.takeIf { SourceUrls.isPlaceholder(it) } ?: continue
                    val request = DownloadRequest.Builder(old.id, placeholder.toUri())
                        .setMimeType(old.mimeType)
                        .setStreamKeys(old.streamKeys)
                        .setCustomCacheKey(placeholder)
                        .setData(old.data)
                        .build()
                    // Gleiche ID: Media3 ersetzt die Request (neue URI) und lädt unter dem neuen Cache-Schlüssel neu.
                    DownloadService.sendAddDownload(context, C0reDownloadService::class.java, request, false)
                    // Alte Cache-Einträge (Schlüssel = Token-URL) freigeben, damit der Token auch aus dem Cache-Index verschwindet.
                    runCatching { cache.removeResource(old.customCacheKey ?: old.uri.toString()) }
                }
            } catch (e: Exception) {
                legacyChecked.set(false) // beim nächsten Zugriff erneut versuchen (z. B. Dienststart im Hintergrund verboten)
            }
        }
    }

    /** Liefert die URL eines fertigen Downloads; die Wiedergabe liest dann über [cacheReadingFactory] offline. */
    suspend fun completedUriFor(contentKey: String): String? = downloadDao.findByContent(contentKey)?.uri

    /**
     * Baut pro [DownloadRequest] einen Downloader, dessen HTTP-DataSource die im Request gespeicherten
     * Header (User-Agent, Referer) verwendet – auch für HLS/DASH-Segmente mit anderen URLs.
     */
    private inner class HeaderAwareDownloaderFactory(private val executor: Executor) : DownloaderFactory {
        override fun createDownloader(request: DownloadRequest): Downloader {
            val headers = DownloadRequestData.decode(request.data)
            val upstream = OkHttpDataSource.Factory(okHttpClient).apply {
                headers.userAgent?.let(::setUserAgent)
                headers.referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
            }
            val cacheFactory = CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(resolving(upstream))
            return DefaultDownloaderFactory(cacheFactory, executor).createDownloader(request)
        }
    }

    private inner class StateMirror : DownloadManager.Listener {
        override fun onDownloadChanged(downloadManager: DownloadManager, download: Download, finalException: Exception?) {
            val id = download.request.id
            val state = mapState(download.state)
            val bytes = download.bytesDownloaded
            val total = download.contentLength
            scope.launch { downloadDao.updateProgress(id, state, bytes, total) }
        }

        override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
            val id = download.request.id
            scope.launch { downloadDao.delete(id) }
        }
    }

    /** Fortschritt läuft nur bei Statuswechseln über den Listener – daher periodisch nachziehen. */
    fun refreshProgress() {
        downloadManager.currentDownloads.forEach { download ->
            val id = download.request.id
            val state = mapState(download.state)
            val bytes = download.bytesDownloaded
            val total = download.contentLength
            scope.launch { downloadDao.updateProgress(id, state, bytes, total) }
        }
    }

    companion object {
        fun mapState(state: Int): DownloadState = when (state) {
            Download.STATE_QUEUED, Download.STATE_RESTARTING -> DownloadState.QUEUED
            Download.STATE_DOWNLOADING -> DownloadState.DOWNLOADING
            Download.STATE_STOPPED -> DownloadState.PAUSED
            Download.STATE_COMPLETED -> DownloadState.COMPLETED
            Download.STATE_FAILED -> DownloadState.FAILED
            Download.STATE_REMOVING -> DownloadState.REMOVING
            else -> DownloadState.QUEUED
        }

        fun mimeTypeFor(url: String): String? {
            val path = url.substringBefore('?').lowercase()
            return when {
                path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
                path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
                else -> null // progressiv (mp4/mkv/ts): Media3 erkennt den Container selbst
            }
        }
    }
}
