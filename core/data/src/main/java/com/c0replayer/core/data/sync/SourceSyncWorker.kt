package com.c0replayer.core.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.c0replayer.core.model.WidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/**
 * Hintergrund-Abgleich: aktualisiert alle aktivierten Quellen inkl. EPG (oder gezielt eine Quelle) und
 * räumt alte EPG-Daten auf. Bei Fehlern wird bis zu [MAX_ATTEMPTS] Mal mit exponentiellem Backoff
 * erneut versucht (Backoff-Kriterien setzt [SyncScheduler]).
 *
 * Lange Abgleiche (große Playlists/EPG) laufen als Foreground-Worker mit Benachrichtigung, damit das System
 * sie nicht nach wenigen Minuten beendet. Darf der Dienst nicht gestartet werden (z. B.
 * `ForegroundServiceStartNotAllowedException` ab Android 12 im Hintergrund), läuft der Abgleich normal weiter.
 */
@HiltWorker
class SourceSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: SourceSyncRepository,
    private val widgetUpdater: WidgetUpdater,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        promoteToForeground()
        val sourceId = inputData.getLong(KEY_SOURCE_ID, 0)
        val ok = try {
            if (sourceId > 0) {
                repository.sync(sourceId).also { repository.cleanupEpg() }
            } else {
                repository.syncAll()
            }
        } finally {
            // Sender/Favoriten können sich auch bei Teilfehlern geändert haben; Widget ohne laufende UI aktualisieren.
            refreshWidget()
        }
        return when {
            ok -> Result.success()
            runAttemptCount + 1 < MAX_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = SyncNotifications.foregroundInfo(applicationContext)

    private suspend fun refreshWidget() {
        try {
            widgetUpdater.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Widget-Aktualisierung darf das Ergebnis des Abgleichs nie beeinflussen.
        }
    }

    private suspend fun promoteToForeground() {
        try {
            setForeground(getForegroundInfo())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Kein Foreground erlaubt oder Benachrichtigung nicht möglich: Abgleich trotzdem durchführen.
        }
    }

    companion object {
        const val KEY_SOURCE_ID = "sourceId"
        const val MAX_ATTEMPTS = 3

        fun inputFor(sourceId: Long) = workDataOf(KEY_SOURCE_ID to sourceId)
    }
}
