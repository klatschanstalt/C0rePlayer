package com.c0replayer.mobile.link

import com.c0replayer.core.model.ProgressType

/** Minimaler Auszug eines Wiedergabe-Fortschritts für die Shortcut-Auswahl. */
data class RecentItem(val type: ProgressType, val itemId: Long, val updatedAt: Long)

/** Wählt die zuletzt gesehenen Live-Kanäle für dynamische Shortcuts (reine Funktion). */
object ShortcutPlanner {
    const val MAX_DYNAMIC = 3

    /** Neueste zuerst, nur Live, ohne Duplikate; [limit] Kandidaten. */
    fun recentChannelIds(items: List<RecentItem>, limit: Int = MAX_DYNAMIC): List<Long> =
        items.asSequence()
            .filter { it.type == ProgressType.LIVE && it.itemId > 0 }
            .sortedByDescending { it.updatedAt }
            .map { it.itemId }
            .distinct()
            .take(limit.coerceAtLeast(0))
            .toList()

    /** Dynamische Shortcuts dürfen die Plattformgrenze abzüglich der statischen nicht überschreiten. */
    fun dynamicLimit(maxPerActivity: Int, staticCount: Int = STATIC_COUNT): Int =
        (maxPerActivity - staticCount).coerceIn(0, MAX_DYNAMIC)

    const val STATIC_COUNT = 2
}
