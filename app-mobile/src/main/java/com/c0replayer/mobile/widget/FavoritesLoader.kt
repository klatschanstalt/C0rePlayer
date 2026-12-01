package com.c0replayer.mobile.widget

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Lädt die Widget-Einträge direkt aus den Datenquellen (Room/DataStore), unabhängig von einer laufenden UI.
 * Reine Flow-Abhängigkeiten, damit der Kaltstart-Pfad JVM-testbar ist.
 */
class FavoritesLoader(
    private val favorites: Flow<List<Channel>>,
    private val lockedCategoryIds: Flow<Set<Long>>,
    private val activeProfile: Flow<Profile>,
) {
    suspend fun load(): List<Channel> {
        val locked = lockedCategoryIds.first()
        val profile = activeProfile.first()
        val visible = favorites.first().filterNot { ProfileFilter.isBlocked(it.categoryId, locked, profile) }
        return FavoritesSelection.select(visible, locked)
    }
}
