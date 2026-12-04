package com.c0replayer.desktop.app

import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.database.repository.SourceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hintergrund-Abgleich, solange die App läuft (Desktop-Gegenstück zu WorkManager): kurz nach dem Start alle
 * Quellen, deren letzter Abgleich älter als [maxAgeMs] ist, danach regelmäßig.
 */
class DesktopSync(
    private val scope: CoroutineScope,
    private val sources: SourceRepository,
    private val sync: SourceSyncRepository,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val maxAgeMs: Long = 12 * HOUR_MS,
    /** „Nur im WLAN“: liefert `true`, wenn der geplante Abgleich auf getakteten Verbindungen entfallen soll. */
    private val wifiOnly: suspend () -> Boolean = { false },
    private val isMetered: () -> Boolean = ::isMeteredConnection,
) {
    private var job: Job? = null

    fun start() {
        if (job != null) return
        job = scope.launch {
            delay(START_DELAY_MS)
            while (isActive) {
                if (!(wifiOnly() && withContext(Dispatchers.IO) { isMetered() })) syncStale()
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    suspend fun syncStale() {
        sources.enabledSources()
            .filter { (it.lastSyncedAt ?: 0L) < nowMs() - maxAgeMs }
            .forEach { runCatching { sync.sync(it.id) } }
    }

    fun syncNow(sourceId: Long) {
        scope.launch { runCatching { sync.sync(sourceId) } }
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val START_DELAY_MS = 5_000L
        const val CHECK_INTERVAL_MS = HOUR_MS
    }
}
