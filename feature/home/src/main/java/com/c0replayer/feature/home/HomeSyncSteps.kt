package com.c0replayer.feature.home

import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.ChecklistState

/** Leitet die Checkliste des Sync-Sheets (5 Schritte) aus dem [SyncStatus] ab; reine Funktion. */
internal object HomeSyncSteps {
    const val STEP_COUNT = 5

    /** Index des laufenden Schritts je Phase (Kategorien laufen mit dem Abruf der Inhalte mit). */
    fun stepIndex(phase: SyncPhase): Int = when (phase) {
        SyncPhase.CONNECTING -> 0
        SyncPhase.CHANNELS, SyncPhase.MOVIES, SyncPhase.SERIES -> 2
        SyncPhase.EPG -> 3
        SyncPhase.CLEANUP -> 4
    }

    /**
     * @param lastIndex zuletzt gelaufener Schritt (für den Fehlerfall, in dem der Status den Schritt nicht mehr nennt).
     */
    fun states(status: SyncStatus, sourceId: Long, lastIndex: Int): List<ChecklistState> = when {
        status is SyncStatus.Running && status.sourceId == sourceId -> {
            val running = stepIndex(status.phase)
            List(STEP_COUNT) { i ->
                when {
                    i < running -> ChecklistState.Done
                    i == running -> ChecklistState.Running
                    else -> ChecklistState.Pending
                }
            }
        }
        status is SyncStatus.Finished && status.sourceId == sourceId -> List(STEP_COUNT) { ChecklistState.Done }
        status is SyncStatus.Failed && status.sourceId == sourceId -> List(STEP_COUNT) { i ->
            val failedAt = lastIndex.coerceIn(0, STEP_COUNT - 1)
            when {
                i < failedAt -> ChecklistState.Done
                i == failedAt -> ChecklistState.Failed
                else -> ChecklistState.Pending
            }
        }
        else -> List(STEP_COUNT) { i -> if (i == 0) ChecklistState.Running else ChecklistState.Pending }
    }
}
