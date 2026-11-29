package com.c0replayer.mobile

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.c0replayer.feature.livetv.reminder.ReminderWorker
import com.c0replayer.feature.settings.sync.SyncWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * WorkManager wird on-demand mit der Hilt-WorkerFactory initialisiert (Standard-Initializer ist im Manifest
 * entfernt). Beim Start wird der periodische Quellen-Abgleich eingeplant (KEEP: bestehender Plan bleibt).
 */
@HiltAndroidApp
class C0rePlayerApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.WARN)
            .build()

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.ensureChannel(this)
        SyncWorker.schedulePeriodic(this)
    }
}
