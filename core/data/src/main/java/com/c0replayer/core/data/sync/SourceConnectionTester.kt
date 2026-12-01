package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserFlavor
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.plex.PlexServer
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.xtream.XtreamClient
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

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
    private val http: HttpStreams,
) {
    suspend fun test(type: SourceType, url: String, username: String, secret: String): AppResult<ConnectionTestInfo> = when (type) {
        SourceType.M3U -> testM3u(url)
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

    /**
     * Lädt nur die ersten Bytes der Playlist (Abbruch danach) und prüft Statuscode, Content-Type und Kopf.
     * Lokale Dateien (`file://`, `content://`) lassen sich hier nicht öffnen und werden nur als Adresse akzeptiert.
     */
    private suspend fun testM3u(url: String): AppResult<ConnectionTestInfo> {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return AppResult.Success(ConnectionTestInfo.AddressAccepted)
        }
        return try {
            withContext(Dispatchers.IO) {
                val request = try {
                    Request.Builder().url(url).header("Range", "bytes=0-${PlaylistPlausibility.HEAD_BYTES - 1}").build()
                } catch (_: IllegalArgumentException) {
                    return@withContext AppResult.Error(AppError.Validation(PlaylistPlausibility.INVALID_ADDRESS_CODE))
                }
                http.newCall(request).use { response ->
                    if (!response.isSuccessful) return@use AppResult.Error(HttpStreams.toAppError(HttpStreams.HttpStatusException(response.code)))
                    val body = response.body ?: return@use AppResult.Error(AppError.Validation(PlaylistPlausibility.NOT_A_PLAYLIST_CODE))
                    val buf = ByteArray(PlaylistPlausibility.HEAD_BYTES)
                    var n = 0
                    body.byteStream().use { stream ->
                        while (n < buf.size) {
                            val r = stream.read(buf, n, buf.size - n)
                            if (r < 0) break
                            n += r
                        }
                    }
                    val gzip = n >= 2 && buf[0] == 0x1f.toByte() && buf[1] == 0x8b.toByte()
                    val text = String(buf, 0, n, Charsets.ISO_8859_1)
                    val known = gzip || text.contains("#EXTM3U", true) || text.contains("#EXTINF", true)
                    if (!known || PlaylistPlausibility.looksLikeNonPlaylist(buf, n, response.header("Content-Type"))) {
                        AppResult.Error(AppError.Validation(PlaylistPlausibility.NOT_A_PLAYLIST_CODE))
                    } else {
                        AppResult.Success(ConnectionTestInfo.AddressAccepted)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error(HttpStreams.toAppError(e))
        }
    }
}
