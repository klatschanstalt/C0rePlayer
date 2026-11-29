package com.c0replayer.feature.settings.sync

import android.content.Context
import android.net.Uri
import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.entity.asImport
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.database.util.BatchWriter
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserItemType
import com.c0replayer.core.network.mediabrowser.MediaBrowserMapper
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.plex.PlexMapper
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.stremio.StremioMapper
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.core.network.xtream.XtreamMapper
import com.c0replayer.core.network.xtream.XtreamUrls
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Gleicht Quellen mit der lokalen Datenbank ab. Jeder Lauf bekommt ein `syncToken`; Einträge, die beim Lauf
 * nicht mehr gesehen wurden, werden danach entfernt. Benutzer-Anpassungen (Favoriten, Kategorie-Namen,
 * Sperren) bleiben dank partieller Upserts erhalten. Alles läuft streamend in 1.000er-Batches.
 */
@Singleton
class SourceSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: C0reDatabase,
    private val sources: SourceRepository,
    private val preferences: UserPreferencesRepository,
    private val sessions: SourceSessions,
    private val http: HttpStreams,
    private val playlistImporter: PlaylistImporter,
    private val epgImporter: EpgImporter,
    private val xtream: XtreamClient,
    private val plex: PlexClient,
    private val mediaBrowser: MediaBrowserClient,
    private val stremio: StremioClient,
    private val clock: Clock,
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    suspend fun syncAll(): Boolean {
        var ok = true
        for (source in sources.enabledSources()) ok = sync(source.id) && ok
        cleanupEpg()
        return ok
    }

    suspend fun sync(sourceId: Long): Boolean = mutex.withLock {
        val source = sources.get(sourceId) ?: return false
        val token = clock.nowMs()
        return try {
            val report = withContext(Dispatchers.IO) {
                when (source.type) {
                    SourceType.M3U -> syncM3u(source, token)
                    SourceType.XTREAM -> syncXtream(source, token)
                    SourceType.PLEX -> syncPlex(source, token)
                    SourceType.JELLYFIN, SourceType.EMBY -> syncMediaBrowser(source, token)
                    SourceType.STREMIO -> syncStremio(source, token)
                }
            }
            sources.markSynced(source.id, clock.nowMs())
            _status.value = SyncStatus.Finished(source.id, report)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _status.value = SyncStatus.Failed(source.id, describe(e))
            false
        }
    }

    fun resetStatus() {
        _status.value = SyncStatus.Idle
    }

    private fun running(source: SourceConfig, phase: SyncPhase, processed: Int = 0) {
        _status.value = SyncStatus.Running(source.id, source.name, phase, processed)
    }

    // ---------------------------------------------------------------- M3U

    private suspend fun syncM3u(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CHANNELS)
        val result = http.open(source.url, source.userAgent, ::openLocal) { input ->
            playlistImporter.import(source.id, input, token, clock.nowMs()) { running(source, SyncPhase.CHANNELS, it) }
        }
        removeStale(source.id, token, ContentKind.entries)
        val epgUrl = source.epgUrl?.takeIf { it.isNotBlank() } ?: result.epgUrls.firstOrNull()
        val warnings = mutableListOf<String>()
        val programs = epgUrl?.let { importEpg(source, it, token, warnings) } ?: 0
        return SyncReport(result.channels, result.movies, result.series, programs, result.categories, warnings)
    }

    // ---------------------------------------------------------------- Xtream

    private suspend fun syncXtream(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        val creds = sessions.xtream(source) ?: throw SyncException("Zugangsdaten fehlen")
        xtream.authenticate(creds).orThrow()
        val warnings = mutableListOf<String>()

        running(source, SyncPhase.CHANNELS)
        val liveCats = xtream.getLiveCategories(creds).orThrow()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.LIVE, i) }
        upsertCategories(liveCats, token)
        val channelWriter = BatchWriter<ChannelImport>(database) { database.channelDao().upsertImports(it) }
        var order = 0
        xtream.streamLiveStreams(creds) { dto ->
            XtreamMapper.toChannel(dto, source.id, creds, order++)?.let { channelWriter.add(it.asImport(token)) }
            if (order % 5_000 == 0) running(source, SyncPhase.CHANNELS, order)
        }.orThrow()
        channelWriter.flush()

        running(source, SyncPhase.MOVIES)
        val vodCats = xtream.getVodCategories(creds).getOrNull().orEmpty()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.MOVIE, i) }
        upsertCategories(vodCats, token)
        val vodWriter = vodWriter()
        xtream.streamVodStreams(creds) { dto -> XtreamMapper.toMovie(dto, source.id, creds)?.let { vodWriter.add(it.asEntity(token)) } }
            .onFailureWarn("Filme", warnings)
        vodWriter.flush()
        val movies = vodWriter.written

        running(source, SyncPhase.SERIES)
        val seriesCats = xtream.getSeriesCategories(creds).getOrNull().orEmpty()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.SERIES, i) }
        upsertCategories(seriesCats, token)
        val seriesWriter = vodWriter()
        xtream.streamSeries(creds) { dto -> XtreamMapper.toSeries(dto, source.id)?.let { seriesWriter.add(it.asEntity(token)) } }
            .onFailureWarn("Serien", warnings)
        seriesWriter.flush()

        removeStale(source.id, token, ContentKind.entries)
        val epgUrl = source.epgUrl?.takeIf { it.isNotBlank() } ?: XtreamUrls.xmltv(creds.baseUrl, creds.username, creds.password)
        val programs = importEpg(source, epgUrl, token, warnings)
        return SyncReport(channelWriter.written, movies, seriesWriter.written, programs, liveCats.size + vodCats.size + seriesCats.size, warnings)
    }

    // ---------------------------------------------------------------- Plex

    private suspend fun syncPlex(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        val server = sessions.plex(source) ?: throw SyncException("Plex-Token fehlt")
        val sections = plex.getLibrarySections(server).orThrow()
        val categories = sections.mapIndexedNotNull { i, s -> PlexMapper.toCategory(s, source.id, i) }
        upsertCategories(categories, token)
        val writer = vodWriter()
        var movies = 0
        var series = 0
        for (section in sections) {
            val key = section.key ?: continue
            val kind = PlexMapper.kindOf(section.type) ?: continue
            running(source, if (kind == ContentKind.MOVIE) SyncPhase.MOVIES else SyncPhase.SERIES, writer.written)
            var start = 0
            while (true) {
                val page = plex.getSectionItems(server, key, start, PAGE_SIZE).orThrow()
                page.items.forEach { meta ->
                    PlexMapper.toVodItem(meta, source.id, server, key)?.let {
                        if (it.kind == ContentKind.MOVIE) movies++ else series++
                        writer.add(it.asEntity(token))
                    }
                }
                start += page.items.size
                if (page.items.isEmpty() || start >= (page.totalSize ?: start)) break
            }
        }
        writer.flush()
        removeStale(source.id, token, listOf(ContentKind.MOVIE, ContentKind.SERIES))
        return SyncReport(movies = movies, series = series, categories = categories.size)
    }

    // ---------------------------------------------------------------- Jellyfin / Emby

    private suspend fun syncMediaBrowser(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        var session = sessions.mediaBrowser(source).orThrow()
        val viewsResult = mediaBrowser.getViews(session)
        val views = if (viewsResult is AppResult.Error && viewsResult.error is AppError.Unauthorized) {
            session = sessions.mediaBrowser(source, forceLogin = true).orThrow()
            mediaBrowser.getViews(session).orThrow()
        } else {
            viewsResult.orThrow()
        }
        val categories = views.mapIndexedNotNull { i, v -> MediaBrowserMapper.toCategory(v, source.id, i) }
        upsertCategories(categories, token)

        val writer = vodWriter()
        var movies = 0
        var series = 0
        for (view in views) {
            val viewId = view.id ?: continue
            running(source, SyncPhase.MOVIES, writer.written)
            var start = 0
            while (true) {
                val page = mediaBrowser.getItems(session, viewId, setOf(MediaBrowserItemType.MOVIE, MediaBrowserItemType.SERIES), start, PAGE_SIZE).orThrow()
                page.items.forEach { item ->
                    MediaBrowserMapper.toVodItem(item, source.id, session, viewId)?.let {
                        if (it.kind == ContentKind.MOVIE) movies++ else series++
                        writer.add(it.asEntity(token))
                    }
                }
                start += page.items.size
                if (!page.hasMore || page.items.isEmpty()) break
            }
        }
        writer.flush()

        running(source, SyncPhase.CHANNELS)
        val channelWriter = BatchWriter<ChannelImport>(database) { database.channelDao().upsertImports(it) }
        var start = 0
        var order = 0
        while (true) {
            val page = mediaBrowser.getLiveTvChannels(session, start).getOrNull() ?: break
            page.items.forEach { item -> MediaBrowserMapper.toChannel(item, source.id, session, order++)?.let { channelWriter.add(it.asImport(token)) } }
            start += page.items.size
            if (!page.hasMore || page.items.isEmpty()) break
        }
        channelWriter.flush()
        removeStale(source.id, token, ContentKind.entries)

        val warnings = mutableListOf<String>()
        val programs = source.epgUrl?.takeIf { it.isNotBlank() }?.let { importEpg(source, it, token, warnings) } ?: 0
        return SyncReport(channelWriter.written, movies, series, programs, categories.size, warnings)
    }

    // ---------------------------------------------------------------- Stremio

    private suspend fun syncStremio(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        val manifest = stremio.getManifest(source.url).orThrow()
        val base = sessions.stremioBase(source)
        val catalogs = manifest.catalogs.filter { StremioMapper.kindOf(it.type) != null && it.id != null }
        val categories = catalogs.mapIndexedNotNull { i, c -> StremioMapper.toCategory(c, source.id, i) }
        upsertCategories(categories, token)

        val writer = vodWriter()
        var movies = 0
        var series = 0
        val warnings = mutableListOf<String>()
        for (catalog in catalogs) {
            // Pflicht-Extras (z. B. "search") lassen sich nicht ohne Eingabe abrufen.
            if (catalog.extra.any { it.isRequired == true }) continue
            running(source, SyncPhase.MOVIES, writer.written)
            var skip = 0
            for (page in 0 until MAX_STREMIO_PAGES) {
                val metas = stremio.getCatalog(base, catalog.type!!, catalog.id!!, skip).getOrNull()
                if (metas.isNullOrEmpty()) break
                metas.forEach { meta ->
                    StremioMapper.toVodItem(meta, source.id, base, catalog)?.let {
                        if (it.kind == ContentKind.MOVIE) movies++ else series++
                        writer.add(it.asEntity(token))
                    }
                }
                skip += metas.size
            }
        }
        writer.flush()
        if (movies + series == 0) warnings += "Das Addon liefert keine abrufbaren Kataloge."
        removeStale(source.id, token, listOf(ContentKind.MOVIE, ContentKind.SERIES))
        return SyncReport(movies = movies, series = series, categories = categories.size, warnings = warnings)
    }

    // ---------------------------------------------------------------- Gemeinsam

    private suspend fun importEpg(source: SourceConfig, url: String, token: Long, warnings: MutableList<String>): Int {
        running(source, SyncPhase.EPG)
        val known = database.channelDao().epgIdsForSource(source.id).toSet()
        if (known.isEmpty()) return 0
        val offset = source.epgOffsetMinutes + preferences.playerSettings.first().epgGlobalOffsetMinutes
        return try {
            val count = http.open(url, source.userAgent, ::openLocal) { input ->
                epgImporter.import(source.id, input, known, token, offset) { running(source, SyncPhase.EPG, it) }
            }
            database.epgDao().deleteStale(source.id, token)
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            warnings += "EPG konnte nicht geladen werden: ${describe(e)}"
            0
        }
    }

    suspend fun cleanupEpg() {
        val days = preferences.preferences.first().epgDaysToKeep.coerceIn(1, 14)
        database.epgDao().deleteEndedBefore(clock.nowMs() - days * DAY_MS)
    }

    private suspend fun upsertCategories(categories: List<Category>, token: Long) {
        categories.chunked(BatchWriter.DEFAULT_BATCH_SIZE).forEach { chunk ->
            database.categoryDao().upsertImports(chunk.map { it.asImport(token) })
        }
    }

    private suspend fun removeStale(sourceId: Long, token: Long, kinds: List<ContentKind>) {
        if (ContentKind.LIVE in kinds) database.channelDao().deleteStale(sourceId, token)
        kinds.forEach { kind ->
            database.categoryDao().deleteStale(sourceId, kind, token)
            if (kind != ContentKind.LIVE) database.vodDao().deleteStale(sourceId, kind, token)
        }
    }

    private fun vodWriter() = BatchWriter<VodItemEntity>(database) { database.vodDao().upsertAll(it) }

    private fun openLocal(url: String) = runCatching { context.contentResolver.openInputStream(Uri.parse(url)) }.getOrNull()

    private fun <T> AppResult<T>.orThrow(): T = when (this) {
        is AppResult.Success -> data
        is AppResult.Error -> throw SyncException(error.message)
    }

    private fun AppResult<*>.onFailureWarn(what: String, warnings: MutableList<String>) {
        if (this is AppResult.Error) warnings += "$what: ${error.message}"
    }

    private fun describe(e: Throwable): String = when (e) {
        is SyncException -> e.message.orEmpty()
        else -> HttpStreams.toAppError(e).message
    }

    class SyncException(message: String) : Exception(message)

    private companion object {
        const val PAGE_SIZE = 200
        const val MAX_STREMIO_PAGES = 10
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
