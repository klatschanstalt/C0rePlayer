package com.c0replayer.mobile

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.c0replayer.core.common.crash.CrashReportStore
import com.c0replayer.core.common.crash.CrashReporter
import com.c0replayer.core.common.dispatchers.ApplicationScope
import com.c0replayer.core.data.sync.SyncScheduler
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.feature.livetv.reminder.ReminderWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * WorkManager wird on-demand mit der Hilt-WorkerFactory initialisiert (Standard-Initializer ist im Manifest
 * entfernt). Beim Start wird der periodische Quellen-Abgleich gemäß Einstellung geplant (UPDATE) oder storniert.
 */
@HiltAndroidApp
class C0rePlayerApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var crashReports: CrashReportStore
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject @field:ApplicationScope lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.WARN)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Zuerst: Abstürze lokal protokollieren (kein Upload), damit sie beim nächsten Start angezeigt werden können.
        CrashReporter.install(crashReports)
        ReminderWorker.ensureChannel(this)
        appScope.launch {
            val prefs = preferences.preferences.first()
            syncScheduler.apply(prefs.backgroundSync, prefs.syncWifiOnly)
        }
    }
}
