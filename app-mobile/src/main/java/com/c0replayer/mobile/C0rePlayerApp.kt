package com.c0replayer.mobile

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.media3.common.util.UnstableApi
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.c0replayer.core.common.crash.CrashReportStore
import com.c0replayer.core.common.crash.CrashReporter
import com.c0replayer.core.common.dispatchers.ApplicationScope
import com.c0replayer.core.data.backup.BackupManager
import com.c0replayer.core.data.sync.SyncScheduler
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.player.download.OfflineDownloadManager
import com.c0replayer.core.player.multiview.MediaCodecDecoderInventory
import com.c0replayer.feature.livetv.reminder.ReminderWorker
import dagger.hilt.android.HiltAndroidApp
import dagger.Lazy
import javax.inject.Inject
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * WorkManager wird on-demand mit der Hilt-WorkerFactory initialisiert (Standard-Initializer ist im Manifest
 * entfernt). Beim Start wird der periodische Quellen-Abgleich gemäß Einstellung geplant (UPDATE) oder storniert.
 */
@HiltAndroidApp
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class C0rePlayerApp : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var okHttpClient: Lazy<OkHttpClient>
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var crashReports: CrashReportStore
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject lateinit var backupManager: Lazy<BackupManager>
    @Inject lateinit var legacySourceUrlMigrator: Lazy<com.c0replayer.core.data.source.LegacySourceUrlMigrator>
    @Inject lateinit var contentResolver: Lazy<ContentResolver>
    @Inject lateinit var offlineDownloads: Lazy<OfflineDownloadManager>
    @Inject @field:ApplicationScope lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.WARN)
            .build()

    /** Ein globaler ImageLoader: gemeinsamer OkHttpClient, 20 % Heap als Memory-Cache, begrenzter Disk-Cache. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient.get() }))
            add(SvgDecoder.Factory())
            // Platzhalter-Bild-URLs (Plex-Token etc.) erst beim Laden auflösen; Cache-Schlüssel = Platzhalter.
            add(SourceImageInterceptor { contentResolver.get() })
        }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache").toOkioPath())
                .maxSizeBytes(128L * 1024 * 1024)
                .build()
        }
        .crossfade(150)
        .build()

    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().penaltyLog().build(),
            )
        }
        // Zuerst: Abstürze lokal protokollieren (kein Upload), damit sie beim nächsten Start angezeigt werden können.
        CrashReporter.install(crashReports)
        ReminderWorker.ensureChannel(this)
        // Teure Codec-Abfrage (MediaCodecList) einmalig im Hintergrund vorwärmen.
        appScope.launch(Dispatchers.Default) { MediaCodecDecoderInventory.shared.warmUp() }
        appScope.launch {
            // Unterbrochener Backup-Restore: Ausgangsbestand aus dem lokalen Snapshot wiederherstellen.
            runCatching { backupManager.get().recoverIfInterrupted() }
            // Audit CP-01: Klartext-URLs mit Zugangsdaten aus Room ins SecureStorage verlagern (idempotent).
            runCatching { legacySourceUrlMigrator.get().run() }
        }
        appScope.launch {
            // Nach dem Update auf Schema v6: alte Token-URLs aus dem Media3-Download-Index entfernen.
            runCatching { offlineDownloads.get().sanitizeLegacyDownloads() }
        }
        appScope.launch {
            val prefs = preferences.preferences.first()
            syncScheduler.apply(prefs.backgroundSync, prefs.syncWifiOnly)
        }
    }
}
