package com.c0replayer.core.data.sync

/** Fortschritt eines Quellen-Abgleichs für die Oberfläche. */
sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Running(val sourceId: Long, val sourceName: String, val phase: SyncPhase, val processed: Int = 0) : SyncStatus
    data class Finished(val sourceId: Long, val report: SyncReport) : SyncStatus
    data class Failed(val sourceId: Long, val message: String) : SyncStatus
}

enum class SyncPhase { CONNECTING, CHANNELS, MOVIES, SERIES, EPG, CLEANUP }

data class SyncReport(
    val channels: Int = 0,
    val movies: Int = 0,
    val series: Int = 0,
    val programs: Int = 0,
    val categories: Int = 0,
    val warnings: List<String> = emptyList(),
    val skipped: Int = 0,
    val failed: Int = 0,
    val duplicates: Int = 0,
)
