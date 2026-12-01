package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserFlavor
import com.c0replayer.core.network.mediabrowser.MediaBrowserSession
import com.c0replayer.core.network.plex.PlexServer
import com.c0replayer.core.network.stremio.StremioUrls
import com.c0replayer.core.network.xtream.XtreamCredentials
import com.c0replayer.core.network.xtream.XtreamUrls
import javax.inject.Inject
import javax.inject.Singleton

/** Baut aus Quelle + verschlüsselten Zugangsdaten die client-spezifischen Sitzungsobjekte. */
@Singleton
class SourceSessions @Inject constructor(
    private val secureStorage: SecureStorage,
    private val mediaBrowserClient: MediaBrowserClient,
) {
    suspend fun xtream(stored: SourceConfig): XtreamCredentials? {
        val source = secureStorage.fullSource(stored)
        val password = secureStorage.credentials(source.id)?.password ?: return null
        val user = source.username ?: return null
        return XtreamCredentials(XtreamUrls.normalizeBaseUrl(source.url), user, password)
    }

    suspend fun plex(stored: SourceConfig): PlexServer? {
        val source = secureStorage.fullSource(stored)
        val creds = secureStorage.credentials(source.id) ?: return null
        val token = creds.accessToken ?: return null
        return PlexServer(source.url.trimEnd('/'), token, creds.userId ?: deviceId(source))
    }

    /**
     * Jellyfin/Emby: nutzt ein gespeichertes Token; fehlt es (oder ist es abgelaufen, [forceLogin]),
     * wird mit Benutzername/Passwort neu angemeldet und das Token verschlüsselt gespeichert.
     */
    suspend fun mediaBrowser(stored: SourceConfig, forceLogin: Boolean = false): AppResult<MediaBrowserSession> {
        val source = secureStorage.fullSource(stored)
        val flavor = if (source.type == SourceType.EMBY) MediaBrowserFlavor.EMBY else MediaBrowserFlavor.JELLYFIN
        val creds = secureStorage.credentials(source.id) ?: SourceCredentials()
        val token = creds.accessToken
        val userId = creds.userId
        if (!forceLogin && token != null && userId != null) {
            return AppResult.Success(MediaBrowserSession(flavor, source.url.trimEnd('/'), userId, token, deviceId(source)))
        }
        val user = source.username ?: return AppResult.Error(AppError.Validation(SyncFailureKind.CODE_CREDENTIALS_MISSING))
        val result = mediaBrowserClient.authenticateByName(flavor, source.url, user, creds.password.orEmpty(), deviceId(source))
        if (result is AppResult.Success) {
            secureStorage.setCredentials(source.id, creds.copy(accessToken = result.data.accessToken, userId = result.data.userId))
        }
        return result
    }

    fun stremioBase(source: SourceConfig): String = StremioUrls.baseUrlFromManifest(source.url)

    companion object {
        /** Stabile, nicht personenbezogene Geräte-ID pro Quelle (für Plex/Jellyfin/Emby-Sitzungen). */
        fun deviceId(source: SourceConfig): String = "c0replayer-" + StableId.of("device", source.id, source.url).toString(36)
    }
}
