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

/** Sprachneutrales Ergebnis eines erfolgreichen Verbindungstests; die UI waehlt die lokalisierte Meldung. */
sealed interface ConnectionTestInfo {
    data object AddressAccepted : ConnectionTestInfo
    data class XtreamConnected(val status: String?) : ConnectionTestInfo
    data class PlexLibraries(val count: Int) : ConnectionTestInfo
    data object LoginSucceeded : ConnectionTestInfo
    data class StremioAddon(val name: String?, val catalogs: Int) : ConnectionTestInfo
}

/** Prüft Zugangsdaten einer Quelle, ohne etwas zu speichern. Liefert ein sprachneutrales [ConnectionTestInfo]. */
class SourceConnectionTester @Inject constructor(
    private val xtream: XtreamClient,
    private val plex: PlexClient,
    private val mediaBrowser: MediaBrowserClient,
    private val stremio: StremioClient,
) {
    suspend fun test(type: SourceType, url: String, username: String, secret: String): AppResult<ConnectionTestInfo> = when (type) {
        SourceType.M3U -> AppResult.Success(ConnectionTestInfo.AddressAccepted)
        SourceType.XTREAM -> when (val r = xtream.authenticate(url, username, secret)) {
            is AppResult.Success -> AppResult.Success(ConnectionTestInfo.XtreamConnected(r.data.userInfo.status))
            is AppResult.Error -> r
        }
        SourceType.PLEX -> when (val r = plex.getLibrarySections(PlexServer(url.trimEnd('/'), secret, "c0replayer-test"))) {
            is AppResult.Success -> AppResult.Success(ConnectionTestInfo.PlexLibraries(r.data.size))
            is AppResult.Error -> r
        }
        SourceType.JELLYFIN, SourceType.EMBY -> when (
            val r = mediaBrowser.authenticateByName(
                if (type == SourceType.EMBY) MediaBrowserFlavor.EMBY else MediaBrowserFlavor.JELLYFIN,
                url, username, secret, "c0replayer-test",
            )
        ) {
            is AppResult.Success -> AppResult.Success(ConnectionTestInfo.LoginSucceeded)
            is AppResult.Error -> r
        }
        SourceType.STREMIO -> when (val r = stremio.getManifest(url)) {
            is AppResult.Success -> AppResult.Success(ConnectionTestInfo.StremioAddon(r.data.name, r.data.catalogs.size))
            is AppResult.Error -> r
        }
    }
}
