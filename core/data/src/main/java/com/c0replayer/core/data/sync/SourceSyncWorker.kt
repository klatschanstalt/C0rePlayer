package com.c0replayer.core.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Hintergrund-Abgleich: aktualisiert alle aktivierten Quellen inkl. EPG (oder gezielt eine Quelle) und
 * räumt alte EPG-Daten auf. Bei Fehlern wird bis zu [MAX_ATTEMPTS] Mal mit exponentiellem Backoff
 * erneut versucht (Backoff-Kriterien setzt [SyncScheduler]).
 */
@HiltWorker
class SourceSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: SourceSyncRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sourceId = inputData.getLong(KEY_SOURCE_ID, 0)
        val ok = if (sourceId > 0) {
            repository.sync(sourceId).also { repository.cleanupEpg() }
        } else {
            repository.syncAll()
        }
        return when {
            ok -> Result.success()
            runAttemptCount + 1 < MAX_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        const val KEY_SOURCE_ID = "sourceId"
        const val MAX_ATTEMPTS = 3

        fun inputFor(sourceId: Long) = workDataOf(KEY_SOURCE_ID to sourceId)
    }
}
