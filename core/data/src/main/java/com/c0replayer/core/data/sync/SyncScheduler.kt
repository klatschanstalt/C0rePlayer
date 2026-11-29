package com.c0replayer.core.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.c0replayer.core.datastore.SyncInterval
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Plant bzw. storniert den periodischen [SourceSyncWorker] gemäß der Benutzer-Einstellung. */
@Singleton
class SyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val workManager get() = WorkManager.getInstance(context)

    /**
     * Wendet die Einstellung an. [ExistingPeriodicWorkPolicy.UPDATE] übernimmt geänderte Intervalle bzw.
     * Constraints, ohne den laufenden Plan neu zu starten. [SyncInterval.OFF] storniert den Plan.
     */
    fun apply(interval: SyncInterval, wifiOnly: Boolean) {
        if (interval == SyncInterval.OFF) {
            workManager.cancelUniqueWork(PERIODIC_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<SourceSyncWorker>(interval.hours, TimeUnit.HOURS)
            .setConstraints(constraints(wifiOnly, batteryNotLow = true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Einmaliger Abgleich (alle Quellen bei `sourceId == 0`). */
    fun runNow(sourceId: Long = 0) {
        val request = OneTimeWorkRequestBuilder<SourceSyncWorker>()
            .setConstraints(constraints(wifiOnly = false, batteryNotLow = false))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .setInputData(SourceSyncWorker.inputFor(sourceId))
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork("$ONE_TIME_PREFIX$sourceId", ExistingWorkPolicy.KEEP, request)
    }

    companion object {
        const val PERIODIC_WORK = "c0re-source-sync"
        const val ONE_TIME_PREFIX = "c0re-source-sync-now-"
        const val TAG = "c0re-sync"
        const val BACKOFF_MINUTES = 15L

        fun constraints(wifiOnly: Boolean, batteryNotLow: Boolean): Constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(batteryNotLow)
            .build()
    }
}
