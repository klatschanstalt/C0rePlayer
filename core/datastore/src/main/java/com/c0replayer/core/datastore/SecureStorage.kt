package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import com.c0replayer.core.model.SourceCredentials
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Zugriff auf Zugangsdaten und optionale, vom Benutzer selbst eingetragene API-Keys. */
@Singleton
class SecureStorage @Inject constructor(
    private val store: DataStore<SecureData>,
) {
    suspend fun credentials(sourceId: Long): SourceCredentials? = store.data.first().credentials[sourceId]

    suspend fun setCredentials(sourceId: Long, credentials: SourceCredentials?) {
        store.updateData { data ->
            val map = data.credentials.toMutableMap()
            if (credentials == null) map.remove(sourceId) else map[sourceId] = credentials
            data.copy(credentials = map)
        }
    }

    val openSubtitlesApiKey: Flow<String?> = store.data.map { it.openSubtitlesApiKey }.distinctUntilChanged()

    suspend fun setOpenSubtitles(apiKey: String?, username: String? = null, password: String? = null) {
        store.updateData {
            it.copy(
                openSubtitlesApiKey = apiKey?.trim()?.takeIf(String::isNotEmpty),
                openSubtitlesUsername = username?.trim()?.takeIf(String::isNotEmpty),
                openSubtitlesPassword = password?.takeIf(String::isNotEmpty),
            )
        }
    }

    suspend fun openSubtitlesLogin(): Pair<String, String>? {
        val data = store.data.first()
        val user = data.openSubtitlesUsername ?: return null
        val pass = data.openSubtitlesPassword ?: return null
        return user to pass
    }

    val traktConfigured: Flow<Boolean> = store.data.map { !it.traktClientId.isNullOrBlank() }.distinctUntilChanged()
    val traktConnected: Flow<Boolean> = store.data.map { it.traktTokens != null }.distinctUntilChanged()

    suspend fun traktClient(): Pair<String, String>? {
        val data = store.data.first()
        val id = data.traktClientId?.takeIf(String::isNotBlank) ?: return null
        return id to data.traktClientSecret.orEmpty()
    }

    suspend fun setTraktClient(clientId: String?, clientSecret: String?) {
        store.updateData {
            it.copy(
                traktClientId = clientId?.trim()?.takeIf(String::isNotEmpty),
                traktClientSecret = clientSecret?.trim()?.takeIf(String::isNotEmpty),
                traktTokens = if (clientId.isNullOrBlank()) null else it.traktTokens,
            )
        }
    }

    suspend fun traktTokens(): TraktTokens? = store.data.first().traktTokens

    suspend fun setTraktTokens(tokens: TraktTokens?) {
        store.updateData { it.copy(traktTokens = tokens) }
    }

    /** Löscht alle Geheimnisse (z. B. "App zurücksetzen"). */
    suspend fun wipe() {
        store.updateData { SecureData() }
    }
}
