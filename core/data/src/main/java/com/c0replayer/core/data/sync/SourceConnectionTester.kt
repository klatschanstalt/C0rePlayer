package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserFlavor
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.plex.PlexServer
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.xtream.XtreamClient
import javax.inject.Inject

/** Prüft Zugangsdaten einer Quelle, ohne etwas zu speichern. Liefert eine lesbare Erfolgsmeldung. */
class SourceConnectionTester @Inject constructor(
    private val xtream: XtreamClient,
    private val plex: PlexClient,
    private val mediaBrowser: MediaBrowserClient,
    private val stremio: StremioClient,
) {
    suspend fun test(type: SourceType, url: String, username: String, secret: String): AppResult<String> = when (type) {
        SourceType.M3U -> AppResult.Success("Adresse übernommen – der Inhalt wird beim Synchronisieren geprüft.")
        SourceType.XTREAM -> when (val r = xtream.authenticate(url, username, secret)) {
            is AppResult.Success -> AppResult.Success("Verbunden" + (r.data.userInfo.status?.let { " · Status: $it" } ?: ""))
            is AppResult.Error -> r
        }
        SourceType.PLEX -> when (val r = plex.getLibrarySections(PlexServer(url.trimEnd('/'), secret, "c0replayer-test"))) {
            is AppResult.Success -> AppResult.Success("${r.data.size} Bibliotheken gefunden")
            is AppResult.Error -> r
        }
        SourceType.JELLYFIN, SourceType.EMBY -> when (
            val r = mediaBrowser.authenticateByName(
                if (type == SourceType.EMBY) MediaBrowserFlavor.EMBY else MediaBrowserFlavor.JELLYFIN,
                url, username, secret, "c0replayer-test",
            )
        ) {
            is AppResult.Success -> AppResult.Success("Anmeldung erfolgreich")
            is AppResult.Error -> r
        }
        SourceType.STREMIO -> when (val r = stremio.getManifest(url)) {
            is AppResult.Success -> AppResult.Success("Addon: ${r.data.name ?: "unbenannt"} (${r.data.catalogs.size} Kataloge)")
            is AppResult.Error -> r
        }
    }
}
