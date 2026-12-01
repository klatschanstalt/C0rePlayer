package com.c0replayer.mobile.widget

import com.c0replayer.core.model.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Entprellt Widget-Updates aus der Datenschicht (Favoriten umsortieren, Sync schreibt viele Zeilen).
 * [action] zeichnet das Widget neu und liest dabei selbst aus der Datenbank; es ist daher keine Activity nötig.
 */
class DebouncedWidgetUpdater(
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val action: suspend () -> Unit,
) : WidgetUpdater {
    private val lock = Any()
    private var pending: Job? = null

    override fun favoritesChanged() {
        synchronized(lock) {
            pending?.cancel()
            pending = scope.launch {
                delay(debounceMs)
                runSafely()
            }
        }
    }

    override suspend fun refresh() {
        synchronized(lock) { pending?.cancel(); pending = null }
        runSafely()
    }

    private suspend fun runSafely() {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Kein Widget platziert oder Host nicht erreichbar: Datenänderung darf nie daran scheitern.
        }
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 400L
    }
}
