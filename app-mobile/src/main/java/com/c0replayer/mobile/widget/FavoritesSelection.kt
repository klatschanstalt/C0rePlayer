package com.c0replayer.mobile.widget

import com.c0replayer.core.model.Channel
import com.c0replayer.mobile.link.DeepLinkPolicy

/** Auswahl der Widget-Einträge (reine Funktion): sichtbare Favoriten außerhalb gesperrter Kategorien, max. 6. */
object FavoritesSelection {
    const val MAX_ITEMS = 6

    fun select(favorites: List<Channel>, lockedIds: Set<Long>, limit: Int = MAX_ITEMS): List<Channel> =
        favorites.asSequence()
            .filter { it.isFavorite && !it.isHidden }
            .filter { DeepLinkPolicy.isChannelListable(it.categoryId, lockedIds) }
            .take(limit.coerceAtLeast(0))
            .toList()
}
