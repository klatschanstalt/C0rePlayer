package com.c0replayer.core.player.download

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import com.c0replayer.core.common.dispatchers.ApplicationScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.dao.DownloadDao
import com.c0replayer.core.database.entity.DownloadEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/** Was heruntergeladen werden soll (VOD-Film, Episode oder Catch-up-Aufnahme). */
data class DownloadTarget(
    val contentKey: String,
    val title: String,
    val url: String,
    val posterUrl: String? = null,
    val userAgent: String? = null,
)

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
) {
    private val databaseProvider by lazy { StandaloneDatabaseProvider(context) }

    val cache: Cache by lazy {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "offline")
        SimpleCache(dir, NoOpCacheEvictor(), databaseProvider)
    }

    val downloadManager: DownloadManager by lazy {
        DownloadManager(
            context,
            databaseProvider,
            cache,
            OkHttpDataSource.Factory(okHttpClient),
            Executors.newFixedThreadPool(2),
        ).apply {
            maxParallelDownloads = 2
            requirements = Requirements(Requirements.NETWORK)
            addListener(StateMirror())
        }
    }

    val downloads: Flow<List<OfflineDownload>> = downloadDao.observeAll().map { list -> list.map { it.asModel() } }

    /** Liest bereits heruntergeladene Daten aus dem Cache, ohne beim Streaming neue Daten hineinzuschreiben. */
    fun cacheReadingFactory(upstream: DataSource.Factory): DataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    fun enqueue(target: DownloadTarget, serviceClass: Class<out DownloadService> = C0reDownloadService::class.java) {
        val id = target.contentKey
        val request = DownloadRequest.Builder(id, target.url.toUri())
            .setMimeType(mimeTypeFor(target.url))
            .setData(target.title.encodeToByteArray())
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

    /** Liefert die URL eines fertigen Downloads; die Wiedergabe liest dann über [cacheReadingFactory] offline. */
    suspend fun completedUriFor(contentKey: String): String? = downloadDao.findByContent(contentKey)?.uri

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
