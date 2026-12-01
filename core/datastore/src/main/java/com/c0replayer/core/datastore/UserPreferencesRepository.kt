package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import com.c0replayer.core.model.PlayerSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val store: DataStore<UserPreferences>,
) {
    val preferences: Flow<UserPreferences> = store.data
    val playerSettings: Flow<PlayerSettings> = store.data.map { it.player }.distinctUntilChanged()

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        store.updateData(transform)
    }

    suspend fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) {
        store.updateData { it.copy(player = transform(it.player)) }
    }

    val activeProfileId: Flow<Long> = store.data.map { it.activeProfileId }.distinctUntilChanged()

    /** Aktive Quelle; null = alle Quellen. */
    val activeSourceId: Flow<Long?> = store.data.map { p -> p.activeSourceId.takeIf { it > 0L } }.distinctUntilChanged()

    suspend fun setActiveSourceId(id: Long?) {
        store.updateData { it.copy(activeSourceId = id?.takeIf { v -> v > 0L } ?: 0L) }
    }

    suspend fun setActiveProfile(id: Long) {
        store.updateData { it.copy(activeProfileId = id) }
    }

    suspend fun setAudioDelay(delayMs: Int) = updatePlayer { it.withAudioDelay(delayMs) }

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        store.updateData { prefs ->
            val list = (listOf(trimmed) + prefs.lastSearchQueries.filterNot { it.equals(trimmed, ignoreCase = true) }).take(10)
            prefs.copy(lastSearchQueries = list)
        }
    }

    suspend fun clearSearchHistory() = store.updateData { it.copy(lastSearchQueries = emptyList()) }
}
