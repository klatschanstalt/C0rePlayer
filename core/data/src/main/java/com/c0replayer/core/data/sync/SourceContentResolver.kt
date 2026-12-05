package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.database.dao.VodDao
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.ResolvedStream
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.model.SourceType
import kotlinx.coroutines.flow.first
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserMapper
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.plex.PlexMapper
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.stremio.StremioMapper
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.core.network.xtream.XtreamMapper
import java.net.URLDecoder
import javax.inject.Inject
import javax.inject.Singleton

/** Implementiert [ContentResolver] für alle Quelltypen (Episoden nachladen, Stremio-Streams auflösen). */
@Singleton
class SourceContentResolver @Inject constructor(
    private val sources: SourceRepository,
    private val vodDao: VodDao,
    private val sessions: SourceSessions,
    private val xtream: XtreamClient,
    private val plex: PlexClient,
    private val mediaBrowser: MediaBrowserClient,
    private val stremio: StremioClient,
    private val urlResolver: StreamUrlResolver,
    private val secureStorage: com.c0replayer.core.datastore.SecureStorage,
    private val preferences: com.c0replayer.core.datastore.UserPreferencesRepository,
) : ContentResolver {

    override suspend fun loadEpisodes(seriesId: Long): Boolean {
        val series = vodDao.getById(seriesId) ?: return false
        if (series.kind != ContentKind.SERIES) return false
        val source = sources.get(series.sourceId)?.let { secureStorage.fullSource(it) } ?: return false
        val episodes: List<Episode> = when (source.type) {
            SourceType.M3U -> return true
            SourceType.XTREAM -> {
                val creds = sessions.xtream(source) ?: return false
                val info = xtream.getSeriesInfo(creds, series.remoteId.toLongOrNull() ?: return false).getOrNull() ?: return false
                XtreamMapper.toEpisodes(info, source.id, creds)
            }
            SourceType.PLEX -> {
                val server = sessions.plex(source) ?: return false
                plex.getAllEpisodes(server, series.remoteId).getOrNull()?.mapNotNull {
                    PlexMapper.toEpisode(it, source.id, server, series.remoteId)
                } ?: return false
            }
            SourceType.JELLYFIN, SourceType.EMBY -> {
                val session = (sessions.mediaBrowser(source) as? AppResult.Success)?.data ?: return false
                mediaBrowser.getEpisodes(session, series.remoteId).getOrNull()?.mapNotNull {
                    MediaBrowserMapper.toEpisode(it, source.id, session, series.remoteId)
                } ?: return false
            }
            SourceType.STREMIO -> {
                val meta = stremio.getMeta(sessions.stremioBase(source), "series", series.remoteId).getOrNull() ?: return false
                StremioMapper.toEpisodes(meta, source.id, sessions.stremioBase(source))
            }
        }
        // Episoden immer der lokalen Serien-ID zuordnen (Fremdschlüssel), unabhängig vom Mapper-Schema.
        vodDao.upsertEpisodes(episodes.map { it.copy(seriesId = seriesId).asEntity() })
        return true
    }

    override suspend fun resolveUrl(url: String): String? = urlResolver.resolveOrNull(url)

    override suspend fun resolvePlayback(sourceId: Long, url: String): ResolvedStream? {
        // Credential-freie Platzhalter (c0re://source/...) werden erst hier mit den Zugangsdaten aufgelöst; die
        // Platzhalter-URL bleibt als persistentUrl für Fortschritt/Download-Index erhalten.
        val placeholder = SourceUrls.isPlaceholder(url)
        val persistent = url.takeIf { placeholder }
        val realUrl = if (placeholder) urlResolver.resolveOrNull(url) ?: return null else url
        val effectiveSourceId = if (placeholder) SourceUrls.parse(url)?.sourceId ?: sourceId else sourceId
        val defaults = preferences.preferences.first().defaultUserAgents
        val source = sources.get(effectiveSourceId)?.let { secureStorage.fullSource(it) }
            ?: return ResolvedStream(realUrl, userAgent = UserAgents.format(defaults), persistentUrl = persistent)
        if (source.type != SourceType.STREMIO || !isStremioStreamEndpoint(realUrl)) {
            // Pro-Eintrag-Header aus der M3U-Playlist haben Vorrang vor Quellen- und Standard-User-Agent.
            val entry = if (source.type == SourceType.M3U) {
                vodDao.channelHeadersByUrl(source.id, realUrl) ?: vodDao.vodHeadersByUrl(source.id, realUrl)
            } else {
                null
            }
            val agents = UserAgents.format(UserAgents.parse(entry?.userAgent).ifEmpty { UserAgents.effective(source.userAgent, defaults) })
            return ResolvedStream(realUrl, userAgent = agents, referrer = entry?.referrer, persistentUrl = persistent)
        }
        val (base, type, id) = parseStremioStreamUrl(url) ?: return null
        val streams = stremio.getStreams(base, type, id).getOrNull() ?: return null
        val playable = streams.firstOrNull { it.isDirectlyPlayable } ?: return null
        val headers = playable.behaviorHints?.requestHeaders.orEmpty()
        return ResolvedStream(
            url = playable.url!!,
            userAgent = headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
                ?: UserAgents.format(defaults),
            referrer = headers.entries.firstOrNull { it.key.equals("Referer", true) }?.value,
        )
    }

    companion object {
        fun isStremioStreamEndpoint(url: String) = "/stream/" in url && url.substringBefore('?').endsWith(".json")

        /** `https://addon/stream/series/tt123%3A1%3A2.json` → (base, "series", "tt123:1:2"). */
        fun parseStremioStreamUrl(url: String): Triple<String, String, String>? {
            val index = url.lastIndexOf("/stream/")
            if (index < 0) return null
            val base = url.substring(0, index)
            val rest = url.substring(index + "/stream/".length).substringBefore('?').removeSuffix(".json")
            val type = rest.substringBefore('/', missingDelimiterValue = "")
            val id = rest.substringAfter('/', missingDelimiterValue = "")
            if (type.isEmpty() || id.isEmpty()) return null
            return Triple(base, type, URLDecoder.decode(id, "UTF-8"))
        }
    }
}
