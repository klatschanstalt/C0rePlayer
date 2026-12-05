package com.c0replayer.core.data.sync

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
import com.c0replayer.core.database.util.inWriteTransaction
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.model.UserAgents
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
import com.c0replayer.core.parsers.xmltv.XmltvParseStats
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
class SourceSyncRepository @Inject constructor(
    private val localContent: LocalContentOpener,
    private val database: C0reDatabase,
    private val sources: SourceRepository,
    private val preferences: UserPreferencesRepository,
    private val secureStorage: SecureStorage,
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
        val source = sources.get(sourceId)?.let { secureStorage.fullSource(it) } ?: return false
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
            _status.value = SyncFailureKind.of(e).let { (kind, detail) -> SyncStatus.Failed(source.id, kind, detail) }
            false
        }
    }

    fun resetStatus() {
        _status.value = SyncStatus.Idle
    }

    /** Eigene User-Agent-Liste der Quelle, sonst der globale Standard (leer = Client-Standard). */
    private suspend fun syncUserAgent(source: SourceConfig): String? =
        UserAgents.format(UserAgents.effective(source.userAgent, preferences.preferences.first().defaultUserAgents))

    private fun running(source: SourceConfig, phase: SyncPhase, processed: Int = 0) {
        _status.value = SyncStatus.Running(source.id, source.name, phase, processed)
    }

    // ---------------------------------------------------------------- M3U

    private suspend fun syncM3u(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CHANNELS)
        // Atomare Aktivierung: Import und Aufräumen laufen in EINER Transaktion. Bis zum Commit sieht die UI (WAL)
        // den alten Bestand; Abbruch (IOException), HTML-Antwort oder leere Playlist rollen alles zurück.
        val userAgent = syncUserAgent(source)
        val result = database.inWriteTransaction {
            val imported = http.open(source.url, userAgent, ::openLocal) { input ->
                playlistImporter.import(source.id, input, token, clock.nowMs()) { running(source, SyncPhase.CHANNELS, it) }
            }
            removeStale(source.id, token, ContentKind.entries)
            imported
        }
        result.credentials?.let { found ->
            val existing = secureStorage.credentials(source.id)
            secureStorage.setCredentials(
                source.id,
                (existing ?: SourceCredentials()).copy(userId = found.username, password = found.password),
            )
        }
        val epgUrl = source.epgUrl?.takeIf { it.isNotBlank() } ?: result.epgUrls.firstOrNull()
        val warnings = mutableListOf<SyncWarning>()
        if (!result.headerPresent) warnings += SyncWarning(SyncWarningCode.PLAYLIST_NO_HEADER)
        if (result.unsanitized > 0) warnings += SyncWarning(SyncWarningCode.UNSANITIZED_ENTRIES, count = result.unsanitized)
        val epgStats = XmltvParseStats()
        val programs = epgUrl?.let { importEpg(source, it, token, warnings, epgStats) } ?: 0
        return SyncReport(result.channels, result.movies, result.series, programs, result.categories, warnings, skipped = result.skipped, failed = result.failed + epgStats.failed, duplicates = result.duplicates)
    }

    // ---------------------------------------------------------------- Xtream

    private suspend fun syncXtream(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        val creds = sessions.xtream(source) ?: throw SyncException(SyncFailureKind.CREDENTIALS_MISSING)
        xtream.authenticate(creds).orThrow()
        val warnings = mutableListOf<SyncWarning>()
        // Nur Inhaltsarten, die in diesem Lauf vollständig geladen wurden, dürfen veraltete Einträge verlieren.
        val completed = mutableSetOf<ContentKind>()

        running(source, SyncPhase.CHANNELS)
        val liveCats = xtream.getLiveCategories(creds).orThrow()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.LIVE, i) }
        upsertCategories(liveCats, token)
        val channelWriter = BatchWriter<ChannelImport>(database) { database.channelDao().upsertImports(it) }
        var order = 0
        var liveSkipped = 0
        var liveUnmapped = 0
        val liveResult = xtream.streamLiveStreams(creds, onSkipped = { liveSkipped = it }) { dto ->
            val mapped = XtreamMapper.toChannel(dto, source.id, creds, order++)
            if (mapped == null) liveUnmapped++ else channelWriter.add(mapped.asImport(token))
            if (order % 5_000 == 0) running(source, SyncPhase.CHANNELS, order)
        }
        // Ein „kein Array“ (z. B. `{}`) ist kein harter Abbruch, aber auch kein Beleg für eine leere Senderliste.
        if (liveResult is AppResult.Error && !XtreamClient.isUnexpectedFormat(liveResult.error)) liveResult.orThrow()
        channelWriter.flush()
        liveResult.onFailureWarn(SyncArea.LIVE, warnings)
        liveSkipped += liveUnmapped
        warnSkipped(SyncArea.LIVE, liveSkipped, warnings)
        if (liveResult.isCompleteImport(liveSkipped)) completed += ContentKind.LIVE

        running(source, SyncPhase.MOVIES)
        val vodCatsResult = xtream.getVodCategories(creds)
        val vodCats = vodCatsResult.getOrNull().orEmpty()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.MOVIE, i) }
        upsertCategories(vodCats, token)
        val vodWriter = vodWriter()
        var vodSkipped = 0
        var vodUnmapped = 0
        val vodResult = xtream.streamVodStreams(creds, onSkipped = { vodSkipped = it }) { dto ->
            val mapped = XtreamMapper.toMovie(dto, source.id, creds)
            if (mapped == null) vodUnmapped++ else vodWriter.add(mapped.asEntity(token))
        }
        vodSkipped += vodUnmapped
        vodResult.onFailureWarn(SyncArea.MOVIES, warnings)
        vodWriter.flush()
        warnSkipped(SyncArea.MOVIES, vodSkipped, warnings)
        if (vodCatsResult.isSuccess && vodResult.isCompleteImport(vodSkipped)) completed += ContentKind.MOVIE
        val movies = vodWriter.written

        running(source, SyncPhase.SERIES)
        val seriesCatsResult = xtream.getSeriesCategories(creds)
        val seriesCats = seriesCatsResult.getOrNull().orEmpty()
            .mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, source.id, ContentKind.SERIES, i) }
        upsertCategories(seriesCats, token)
        val seriesWriter = vodWriter()
        var seriesSkipped = 0
        var seriesUnmapped = 0
        val seriesResult = xtream.streamSeries(creds, onSkipped = { seriesSkipped = it }) { dto ->
            val mapped = XtreamMapper.toSeries(dto, source.id)
            if (mapped == null) seriesUnmapped++ else seriesWriter.add(mapped.asEntity(token))
        }
        seriesSkipped += seriesUnmapped
        seriesResult.onFailureWarn(SyncArea.SERIES, warnings)
        seriesWriter.flush()
        warnSkipped(SyncArea.SERIES, seriesSkipped, warnings)
        if (seriesCatsResult.isSuccess && seriesResult.isCompleteImport(seriesSkipped)) completed += ContentKind.SERIES

        val xtreamCounts = mapOf(ContentKind.LIVE to channelWriter.written, ContentKind.MOVIE to movies, ContentKind.SERIES to seriesWriter.written)
        removeStale(source.id, token, keepIfEmpty(source.id, completed, { xtreamCounts.getValue(it) }, warnings))
        val epgUrl = source.epgUrl?.takeIf { it.isNotBlank() } ?: XtreamUrls.xmltv(creds.baseUrl, creds.username, creds.password)
        val epgStats = XmltvParseStats()
        val programs = importEpg(source, epgUrl, token, warnings, epgStats)
        // Xtream-Elemente mit fehlendem/fehlerhaftem Pflichtfeld sind "fehlerhaft" (nicht absichtlich uebersprungen).
        return SyncReport(channelWriter.written, movies, seriesWriter.written, programs, liveCats.size + vodCats.size + seriesCats.size, warnings, failed = liveSkipped + vodSkipped + seriesSkipped + epgStats.failed)
    }

    /**
     * Ein Import gilt nur als vollständig, wenn der Abruf erfolgreich war und nicht ausschließlich aus defekten
     * Elementen bestand (sonst würde ein geändertes Server-Format den gesamten Bestand löschen).
     */
    private fun AppResult<Int>.isCompleteImport(skipped: Int): Boolean {
        val count = getOrNull() ?: return false
        return !(count == 0 && skipped > 0)
    }

    private fun warnSkipped(area: SyncArea, skipped: Int, warnings: MutableList<SyncWarning>) {
        if (skipped > 0) warnings += SyncWarning(SyncWarningCode.SKIPPED_ENTRIES, area = area, count = skipped)
    }

    // ---------------------------------------------------------------- Plex

    private suspend fun syncPlex(source: SourceConfig, token: Long): SyncReport {
        running(source, SyncPhase.CONNECTING)
        val server = sessions.plex(source) ?: throw SyncException(SyncFailureKind.PLEX_TOKEN_MISSING)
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
        val plexWarnings = mutableListOf<SyncWarning>()
        removeStale(source.id, token, keepIfEmpty(source.id, listOf(ContentKind.MOVIE, ContentKind.SERIES), { if (it == ContentKind.MOVIE) movies else series }, plexWarnings))
        return SyncReport(movies = movies, series = series, categories = categories.size, warnings = plexWarnings)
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
        // Live-TV ist optional (nicht jeder Server hat es). Schlägt eine Seite fehl, bleibt der Sender-Bestand
        // unangetastet, statt als „veraltet“ gelöscht zu werden.
        var liveComplete = true
        while (true) {
            val page = mediaBrowser.getLiveTvChannels(session, start).getOrNull()
            if (page == null) {
                liveComplete = false
                break
            }
            page.items.forEach { item -> MediaBrowserMapper.toChannel(item, source.id, session, order++)?.let { channelWriter.add(it.asImport(token)) } }
            start += page.items.size
            if (!page.hasMore || page.items.isEmpty()) break
        }
        channelWriter.flush()
        val warnings = mutableListOf<SyncWarning>()
        val mbKinds = if (liveComplete) ContentKind.entries else listOf(ContentKind.MOVIE, ContentKind.SERIES)
        removeStale(source.id, token, keepIfEmpty(source.id, mbKinds, { when (it) { ContentKind.LIVE -> channelWriter.written; ContentKind.MOVIE -> movies; ContentKind.SERIES -> series } }, warnings))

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
        val warnings = mutableListOf<SyncWarning>()
        // Inhaltsarten, bei denen mindestens ein Katalogabruf fehlgeschlagen ist, behalten ihren Bestand.
        val failedKinds = mutableSetOf<ContentKind>()
        for (catalog in catalogs) {
            // Pflicht-Extras (z. B. "search") lassen sich nicht ohne Eingabe abrufen.
            if (catalog.extra.any { it.isRequired == true }) continue
            running(source, SyncPhase.MOVIES, writer.written)
            var skip = 0
            for (page in 0 until MAX_STREMIO_PAGES) {
                val result = stremio.getCatalog(base, catalog.type!!, catalog.id!!, skip)
                if (result is AppResult.Error) {
                    StremioMapper.kindOf(catalog.type)?.let { failedKinds += it }
                    break
                }
                val metas = result.getOrNull()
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
        if (movies + series == 0) warnings += SyncWarning(SyncWarningCode.ADDON_NO_CATALOGS)
        if (failedKinds.isNotEmpty()) warnings += SyncWarning(SyncWarningCode.ADDON_CATALOGS_PARTIAL)
        removeStale(source.id, token, keepIfEmpty(source.id, listOf(ContentKind.MOVIE, ContentKind.SERIES) - failedKinds, { if (it == ContentKind.MOVIE) movies else series }, warnings))
        return SyncReport(movies = movies, series = series, categories = categories.size, warnings = warnings)
    }

    // ---------------------------------------------------------------- Gemeinsam

    private suspend fun importEpg(source: SourceConfig, url: String, token: Long, warnings: MutableList<SyncWarning>, stats: XmltvParseStats? = null): Int {
        running(source, SyncPhase.EPG)
        val known = database.channelDao().epgIdsForSource(source.id).toSet()
        if (known.isEmpty()) return 0
        val offset = source.epgOffsetMinutes + preferences.playerSettings.first().epgGlobalOffsetMinutes
        return try {
            val count = http.open(url, syncUserAgent(source), ::openLocal) { input ->
                epgImporter.import(source.id, input, known, token, offset, stats) { running(source, SyncPhase.EPG, it) }
            }
            database.epgDao().deleteStale(source.id, token)
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            warnings += SyncFailureKind.of(e).let { (kind, detail) -> SyncWarning(SyncWarningCode.EPG_FAILED, failure = kind, detail = detail) }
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

    /**
     * Inhaltsarten mit 0 importierten Einträgen, für die die Quelle bisher Bestand hat, werden NICHT aufgeräumt
     * (leere/fehlerhafte Antwort darf die Bibliothek nicht leeren).
     */
    private suspend fun keepIfEmpty(
        sourceId: Long,
        kinds: Collection<ContentKind>,
        imported: (ContentKind) -> Int,
        warnings: MutableList<SyncWarning>,
    ): List<ContentKind> = kinds.filter { kind ->
        if (imported(kind) > 0) return@filter true
        val existing = if (kind == ContentKind.LIVE) database.channelDao().countBySource(sourceId)
        else database.vodDao().countBySourceAndKind(sourceId, kind)
        if (existing > 0) warnings += SyncWarning(SyncWarningCode.EMPTY_RESPONSE_KEPT)
        existing == 0
    }

    private suspend fun removeStale(sourceId: Long, token: Long, kinds: Collection<ContentKind>) {
        if (ContentKind.LIVE in kinds) database.channelDao().deleteStale(sourceId, token)
        kinds.forEach { kind ->
            database.categoryDao().deleteStale(sourceId, kind, token)
            if (kind != ContentKind.LIVE) database.vodDao().deleteStale(sourceId, kind, token)
        }
    }

    private fun vodWriter() = BatchWriter<VodItemEntity>(database) { database.vodDao().upsertAll(it) }

    private fun openLocal(url: String) = localContent.open(url)

    private fun <T> AppResult<T>.orThrow(): T = when (this) {
        is AppResult.Success -> data
        is AppResult.Error -> SyncFailureKind.of(error).let { (kind, detail) -> throw SyncException(kind, detail) }
    }

    private fun AppResult<*>.onFailureWarn(area: SyncArea, warnings: MutableList<SyncWarning>) {
        if (this is AppResult.Error) {
            val (kind, detail) = SyncFailureKind.of(error)
            warnings += SyncWarning(SyncWarningCode.AREA_FAILED, area = area, failure = kind, detail = detail)
        }
    }

    class SyncException(val kind: SyncFailureKind, val detail: String? = null) : Exception(kind.name)

    private companion object {
        const val PAGE_SIZE = 200
        const val MAX_STREMIO_PAGES = 10
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
