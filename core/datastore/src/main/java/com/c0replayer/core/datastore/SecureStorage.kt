package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import com.c0replayer.core.datastore.crypto.PinHash
import com.c0replayer.core.model.SourceConfig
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

    /** `credentials == null` entfernt zugleich die gespeicherten Voll-URLs der Quelle (Quelle wird geloescht/ersetzt). */
    suspend fun setCredentials(sourceId: Long, credentials: SourceCredentials?) {
        store.updateData { data ->
            val map = data.credentials.toMutableMap()
            if (credentials == null) map.remove(sourceId) else map[sourceId] = credentials
            val urls = if (credentials == null && sourceId in data.sourceUrls) data.sourceUrls - sourceId else data.sourceUrls
            data.copy(credentials = map, sourceUrls = urls)
        }
    }

    /** Vollstaendige URLs der Quelle, `null` wenn Room die echten URLs haelt. */
    suspend fun sourceUrls(sourceId: Long): SourceUrlSecrets? = store.data.first().sourceUrls[sourceId]

    suspend fun setSourceUrls(sourceId: Long, urls: SourceUrlSecrets?) {
        store.updateData { data ->
            val map = data.sourceUrls.toMutableMap()
            if (urls == null || (urls.url == null && urls.epgUrl == null)) map.remove(sourceId) else map[sourceId] = urls
            data.copy(sourceUrls = map)
        }
    }

    /** Liefert [source] mit den echten (vollstaendigen) URLs; ohne gespeicherte Voll-URL unveraendert. */
    suspend fun fullSource(source: SourceConfig): SourceConfig {
        val secrets = sourceUrls(source.id) ?: return source
        return source.copy(url = secrets.url ?: source.url, epgUrl = secrets.epgUrl ?: source.epgUrl)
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

    /** PIN-Hash der Kindersicherung (nur fuer das Backup); setzt Fehlversuche und Sperre zurueck. */
    suspend fun parentalPinHash(): PinHash? = store.data.first().parentalPin

    suspend fun setParentalPinHash(hash: PinHash?) {
        store.updateData { it.copy(parentalPin = hash, failedPinAttempts = 0, pinLockedUntil = 0, pinLockStartElapsed = 0, pinLockDurationMs = 0, pinLockBootCount = BootClock.UNKNOWN_BOOT_COUNT, pinLockBootWallMs = 0) }
    }

    /** OpenSubtitles-Zugang (API-Key, Benutzername, Passwort) im Klartext - nur fuer das verschluesselte Backup. */
    suspend fun openSubtitlesConfig(): Triple<String?, String?, String?> {
        val d = store.data.first()
        return Triple(d.openSubtitlesApiKey, d.openSubtitlesUsername, d.openSubtitlesPassword)
    }

    /** Löscht alle Geheimnisse (z. B. "App zurücksetzen"). */
    suspend fun wipe() {
        store.updateData { SecureData() }
    }
}
