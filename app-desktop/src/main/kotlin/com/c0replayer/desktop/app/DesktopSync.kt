package com.c0replayer.desktop.app

import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SyncInterval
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
    /** Aktuelles Intervall der Einstellung „Hintergrund-Abgleich“ (wie `SyncScheduler` auf Android); wird bei jedem Takt neu gelesen. */
    private val interval: suspend () -> SyncInterval = { SyncInterval.H12 },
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
                val current = runCatching { interval() }.getOrDefault(SyncInterval.H12)
                if (SyncPolicy.maxAgeMs(current) != null && !(wifiOnly() && withContext(Dispatchers.IO) { isMetered() })) syncStale(current)
                delay(SyncPolicy.CHECK_INTERVAL_MS)
            }
        }
    }

    /** Gleicht alle aktivierten Quellen ab, deren letzter Abgleich älter als das Intervall ist; bei „Aus“ nichts. */
    suspend fun syncStale(current: SyncInterval = SyncInterval.H12) {
        val maxAge = SyncPolicy.maxAgeMs(current) ?: return
        sources.enabledSources()
            .filter { SyncPolicy.isDue(it.lastSyncedAt, nowMs(), maxAge) }
            .forEach { runCatching { sync.sync(it.id) } }
    }

    fun syncNow(sourceId: Long) {
        scope.launch { runCatching { sync.sync(sourceId) } }
    }

    private companion object {
        const val START_DELAY_MS = 5_000L
    }
}

/** Reine Zeitplan-Regeln des Hintergrund-Abgleichs (JVM-testbar). */
object SyncPolicy {
    private const val HOUR_MS = 3_600_000L

    /** Prüftakt der Schleife; kurz genug, damit Intervall-Änderungen zeitnah wirken. */
    const val CHECK_INTERVAL_MS = 15 * 60_000L

    /** Höchstalter der Quelldaten für das Intervall; `null` = Hintergrund-Abgleich aus. */
    fun maxAgeMs(interval: SyncInterval): Long? = if (interval == SyncInterval.OFF) null else interval.hours * HOUR_MS

    fun isDue(lastSyncedAt: Long?, nowMs: Long, maxAgeMs: Long): Boolean = (lastSyncedAt ?: 0L) < nowMs - maxAgeMs
}
