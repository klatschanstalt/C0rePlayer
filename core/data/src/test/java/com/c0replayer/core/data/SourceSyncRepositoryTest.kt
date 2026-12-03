package com.c0replayer.core.data

import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.sync.EpgImporter
import com.c0replayer.core.data.sync.HttpStreams
import com.c0replayer.core.data.sync.PlaylistImporter
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.data.sync.SyncArea
import com.c0replayer.core.data.sync.SyncFailureKind
import com.c0replayer.core.data.sync.SyncWarning
import com.c0replayer.core.data.sync.SyncWarningCode
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.core.parsers.m3u.M3uParser
import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * End-to-End-Tests der Sync-Pipeline: MockWebServer liefert Playlist, XMLTV und Xtream-API,
 * geschrieben wird in eine echte In-Memory-Room-Datenbank (inkl. FTS-Triggern).
 */
@RunWith(RobolectricTestRunner::class)
class SourceSyncRepositoryTest {
    private val server = MockWebServer()
    private lateinit var db: C0reDatabase
    private var now = 1_735_740_000_000L // 2025-01-01 14:00 UTC
    private var playlistChannels = 3
    private var xtreamAuth = 1
    private var xtreamStatus = 200

    /** Ersetzt die Antwort fuer `/list.m3u` (HTML-Fehlerseite, Abbruch, leere Playlist ...). */
    private var m3uOverride: (() -> MockResponse)? = null

    /** Überschreibt einzelne Xtream-Aktionen (z. B. Fehler oder `{}` für `get_vod_streams`). */
    private val xtreamOverrides = mutableMapOf<String, () -> MockResponse>()

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl!!.encodedPath
                return when {
                    path == "/list.m3u" -> m3uOverride?.invoke() ?: MockResponse().setBody(playlist())
                    path == "/epg.xml" || path == "/xmltv.php" -> MockResponse().setBody(xmltv())
                    path == "/player_api.php" -> xtream(request.requestUrl!!.queryParameter("action"))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    private fun playlist() = buildString {
        appendLine("""#EXTM3U url-tvg="${server.url("/epg.xml")}"""")
        for (i in 0 until playlistChannels) {
            appendLine("""#EXTINF:-1 tvg-id="ch$i" group-title="Gruppe",Sender $i""")
            appendLine("https://stream.example.invalid/live/$i.ts")
        }
        appendLine("""#EXTINF:-1 group-title="Filme",Ein Film""")
        appendLine("https://stream.example.invalid/movie/u/p/1.mkv")
    }

    private fun xmltv() = """
        <?xml version="1.0" encoding="UTF-8"?>
        <tv>
          <programme start="20250101140000 +0000" stop="20250101160000 +0000" channel="ch0"><title>FC A vs. FC B</title><category>Fußball</category></programme>
          <programme start="20250101160000 +0000" stop="20250101170000 +0000" channel="ch1"><title>Nachrichten</title></programme>
          <programme start="20250101160000 +0000" stop="20250101170000 +0000" channel="fremd"><title>Ignoriert</title></programme>
        </tv>
    """.trimIndent()

    private fun xtream(action: String?): MockResponse {
        if (xtreamStatus != 200) return MockResponse().setResponseCode(xtreamStatus)
        action?.let { xtreamOverrides[it] }?.let { return it() }
        val body = when (action) {
            null -> """{"user_info":{"auth":$xtreamAuth,"status":"Active"},"server_info":{"url":"example.invalid"}}"""
            "get_live_categories" -> """[{"category_id":"1","category_name":"Sport"}]"""
            "get_live_streams" -> """[
                {"stream_id":101,"name":"Sport 1","category_id":"1","epg_channel_id":"ch0","tv_archive":1,"tv_archive_duration":"3"},
                {"stream_id":"102","name":"News","category_id":"1","epg_channel_id":"ch1","tv_archive":0}
            ]"""
            "get_vod_categories" -> """[{"category_id":"10","category_name":"Action"}]"""
            "get_vod_streams" -> """[{"stream_id":501,"name":"Matrix","category_id":"10","container_extension":"mkv","tmdb":"603"}]"""
            "get_series_categories" -> """[{"category_id":"20","category_name":"Drama"}]"""
            "get_series" -> """[{"series_id":900,"name":"Eine Serie","category_id":"20","tmdb_id":"1399"}]"""
            else -> "[]"
        }
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }

    private fun TestScope.repository(): Triple<SourceSyncRepository, SourceRepository, SecureStorage> {
        val context = RuntimeEnvironment.getApplication()
        val okHttp = OkHttpClient()
        val json = C0reNetworkJson.default
        val io = Dispatchers.IO
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val prefs = UserPreferencesRepository(DataTestSupport.preferencesStore(backgroundScope))
        val mediaBrowser = MediaBrowserClient(okHttp, json, io)
        val sources = SourceRepository(db.sourceDao())
        val repo = SourceSyncRepository(
            localContent = com.c0replayer.core.data.sync.AndroidLocalContentOpener(context),
            database = db,
            sources = sources,
            preferences = prefs,
            secureStorage = secure,
            sessions = SourceSessions(secure, mediaBrowser),
            http = HttpStreams(okHttp),
            playlistImporter = PlaylistImporter(db, M3uParser()),
            epgImporter = EpgImporter(db, XmltvParser(), SportEventClassifier()),
            xtream = XtreamClient(okHttp, json, io),
            plex = PlexClient(okHttp, json, io),
            mediaBrowser = mediaBrowser,
            stremio = StremioClient(okHttp, json, io),
            clock = Clock { now },
        )
        return Triple(repo, sources, secure)
    }

    @Test
    fun m3uSync_importsChannelsVodAndFilteredEpg() = runTest {
        val (repo, sources, _) = repository()
        val id = sources.add(SourceConfig(name = "Playlist", type = SourceType.M3U, url = server.url("/list.m3u").toString()))

        assertThat(repo.sync(id)).isTrue()

        val status = repo.status.value as SyncStatus.Finished
        assertThat(status.report.channels).isEqualTo(3)
        assertThat(status.report.movies).isEqualTo(1)
        assertThat(status.report.programs).isEqualTo(2) // "fremd" gehört zu keinem Sender
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
        assertThat(db.epgDao().observeSportEvents(now, now + 3_600_000).first()).hasSize(1)
        assertThat(db.searchDao().searchPrograms("nachricht*", now)).hasSize(1)
        assertThat(sources.get(id)!!.lastSyncedAt).isEqualTo(now)
    }

    @Test
    fun resync_removesStaleEntriesButKeepsFavorites() = runTest {
        val (repo, sources, _) = repository()
        val id = sources.add(SourceConfig(name = "Playlist", type = SourceType.M3U, url = server.url("/list.m3u").toString()))
        repo.sync(id)
        val first = db.channelDao().observeVisible().first().first { it.name == "Sender 0" }
        db.favoriteDao().toggle(1, first.id)

        playlistChannels = 1
        now += 60_000
        assertThat(repo.sync(id)).isTrue()

        assertThat(db.channelDao().countBySource(id)).isEqualTo(1)
        assertThat(db.favoriteDao().observeIds(1).first()).containsExactly(first.id)
        // EPG der entfernten Sender ist ebenfalls weg (neuer syncToken).
        assertThat(db.epgDao().getInWindow(listOf("ch1"), 0, Long.MAX_VALUE)).isEmpty()
    }

    @Test
    fun xtreamSync_importsLiveVodSeriesWithCatchupAndTmdbIds() = runTest {
        val (repo, sources, secure) = repository()
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        secure.setCredentials(id, SourceCredentials(password = "pass"))

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.channels).isEqualTo(2)
        assertThat(report.movies).isEqualTo(1)
        assertThat(report.series).isEqualTo(1)
        assertThat(report.programs).isEqualTo(2)

        val sport = db.channelDao().observeVisible().first().first { it.name == "Sport 1" }
        assertThat(sport.catchupType).isEqualTo(CatchupType.XTREAM)
        assertThat(sport.catchupDays).isEqualTo(3)
        assertThat(sport.streamUrl).isEqualTo("c0re://source/$id/live/101.ts")

        val movie = db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first().single()
        assertThat(movie.tmdbId).isEqualTo(603L)
        val series = db.vodDao().observeRecentlyAdded(ContentKind.SERIES).first().single()
        assertThat(series.tmdbId).isEqualTo(1399L)

        // CP-01: nach dem Sync stehen keine Zugangsdaten mehr in Room (Sender, Filme, Serien)
        val stored = db.channelDao().observeVisible().first().map { it.streamUrl } + listOfNotNull(movie.streamUrl, series.streamUrl)
        assertThat(stored).isNotEmpty()
        stored.forEach { url ->
            assertThat(url).startsWith("c0re://source/$id/")
            assertThat(url).doesNotContain("pass")
        }
        assertThat(db.categoryDao().observeByKind(ContentKind.LIVE).first().map { it.name }).containsExactly("Sport")
    }

    @Test
    fun xtreamSync_countsUnusableElementsAsFailed() = runTest {
        xtreamOverrides["get_live_streams"] = {
            jsonBody("""[{"stream_id":101,"name":"Sport 1","category_id":"1","epg_channel_id":"ch0"},{"name":"Ohne Id"},"kein Objekt"]""")
        }
        val (repo, sources, secure) = repository()
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        secure.setCredentials(id, SourceCredentials(password = "pass"))

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.channels).isEqualTo(1)
        assertThat(report.failed).isEqualTo(2)
        assertThat(report.skipped).isEqualTo(0)
        assertThat(report.warnings.any { it.code == SyncWarningCode.SKIPPED_ENTRIES && it.area == SyncArea.LIVE }).isTrue()
    }

    @Test
    fun xtreamSync_failsWithReadableStatusOnBadCredentials() = runTest {
        val (repo, sources, secure) = repository()
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        secure.setCredentials(id, SourceCredentials(password = "falsch"))
        xtreamAuth = 0

        assertThat(repo.sync(id)).isFalse()
        val failed = repo.status.value as SyncStatus.Failed
        assertThat(failed.sourceId).isEqualTo(id)
        assertThat(failed.kind).isEqualTo(SyncFailureKind.UNAUTHORIZED)
        assertThat(failed.detail.orEmpty()).doesNotContain("falsch") // Passwort darf nie in Fehlermeldungen landen
        assertThat(db.channelDao().countBySource(id)).isEqualTo(0)
    }

    @Test
    fun syncAll_skipsDisabledSources() = runTest {
        val (repo, sources, _) = repository()
        val active = sources.add(SourceConfig(name = "Aktiv", type = SourceType.M3U, url = server.url("/list.m3u").toString()))
        val disabled = sources.add(SourceConfig(name = "Aus", type = SourceType.M3U, url = server.url("/list.m3u").toString(), enabled = false))

        assertThat(repo.syncAll()).isTrue()
        assertThat(db.channelDao().countBySource(active)).isEqualTo(3)
        assertThat(db.channelDao().countBySource(disabled)).isEqualTo(0)
    }

    private suspend fun TestScope.syncedXtreamSource(): Pair<SourceSyncRepository, Long> {
        val (repo, sources, secure) = repository()
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        secure.setCredentials(id, SourceCredentials(password = "pass"))
        assertThat(repo.sync(id)).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(2)
        now += 60_000
        return repo to id
    }

    private fun jsonBody(body: String) = MockResponse().setBody(body).setHeader("Content-Type", "application/json")

    @Test
    fun xtreamResync_vodFailureAndObjectInsteadOfArray_keepExistingLiveVodAndSeries() = runTest {
        val (repo, id) = syncedXtreamSource()
        xtreamOverrides["get_vod_streams"] = { MockResponse().setResponseCode(500) }
        xtreamOverrides["get_series"] = { jsonBody("{}") } // kein Array = Fehler, nicht „leer“

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.warnings.any { it.code == SyncWarningCode.AREA_FAILED && it.area == SyncArea.MOVIES }).isTrue()
        assertThat(report.warnings.any { it.code == SyncWarningCode.AREA_FAILED && it.area == SyncArea.SERIES }).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(2)
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first().map { it.title }).containsExactly("Matrix")
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.SERIES).first().map { it.title }).containsExactly("Eine Serie")
        assertThat(db.categoryDao().observeByKind(ContentKind.MOVIE).first().map { it.name }).containsExactly("Action")
        assertThat(db.categoryDao().observeByKind(ContentKind.SERIES).first().map { it.name }).containsExactly("Drama")
    }

    @Test
    fun xtreamResync_vodCategoryFailure_keepsExistingMovies() = runTest {
        val (repo, id) = syncedXtreamSource()
        xtreamOverrides["get_vod_categories"] = { MockResponse().setResponseCode(503) }
        xtreamOverrides["get_vod_streams"] = { jsonBody("[]") }

        assertThat(repo.sync(id)).isTrue()
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first()).hasSize(1)
        assertThat(db.categoryDao().observeByKind(ContentKind.MOVIE).first()).hasSize(1)
    }

    @Test
    fun xtreamResync_liveObjectInsteadOfArray_keepsChannelsAndSucceedsWithWarning() = runTest {
        val (repo, id) = syncedXtreamSource()
        xtreamOverrides["get_live_streams"] = { jsonBody("{}") }

        assertThat(repo.sync(id)).isTrue()
        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.warnings.any { it.code == SyncWarningCode.AREA_FAILED && it.area == SyncArea.LIVE }).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(2)
        assertThat(db.categoryDao().observeByKind(ContentKind.LIVE).first().map { it.name }).containsExactly("Sport")
    }

    @Test
    fun xtreamResync_emptyArrayForPopulatedSource_keepsMoviesWithWarning() = runTest {
        val (repo, id) = syncedXtreamSource()
        xtreamOverrides["get_vod_streams"] = { jsonBody("[]") }

        assertThat(repo.sync(id)).isTrue()
        // CP-04: 0 Eintraege bei bisher bestueckter Quelle leeren die Bibliothek nicht.
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first()).hasSize(1)
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.SERIES).first()).hasSize(1)
        assertThat(db.channelDao().countBySource(id)).isEqualTo(2)
        assertThat((repo.status.value as SyncStatus.Finished).report.warnings).contains(SyncWarning(SyncWarningCode.EMPTY_RESPONSE_KEPT))
    }

    @Test
    fun xtreamSync_skipsDefectiveElementAndReportsCount() = runTest {
        xtreamOverrides["get_vod_streams"] = {
            jsonBody(
                """[{"stream_id":501,"name":"Matrix","category_id":"10","container_extension":"mkv"},
                    42, "kaputt", null,
                    {"stream_id":502,"name":"Matrix 2","category_id":"10","container_extension":"mkv"}]""",
            )
        }
        val (repo, sources, secure) = repository()
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        secure.setCredentials(id, SourceCredentials(password = "pass"))

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.movies).isEqualTo(2)
        assertThat(report.warnings).contains(SyncWarning(SyncWarningCode.SKIPPED_ENTRIES, area = SyncArea.MOVIES, count = 3))
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first().map { it.title }).containsExactly("Matrix", "Matrix 2")
    }

    // ------------------------------------------------------------ CP-04 / CP-01 (M3U)

    private suspend fun syncedM3uSource(repo: SourceSyncRepository, sources: SourceRepository): Long {
        val id = sources.add(SourceConfig(name = "Playlist", type = SourceType.M3U, url = server.url("/list.m3u").toString()))
        assertThat(repo.sync(id)).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
        return id
    }

    @Test
    fun m3uResync_httpOkHtmlErrorPage_keepsLibraryAndFails() = runTest {
        val (repo, sources, _) = repository()
        val id = syncedM3uSource(repo, sources)
        m3uOverride = { MockResponse().setBody("<!DOCTYPE html><html><body>Fehler</body></html>").setHeader("Content-Type", "text/html") }

        assertThat(repo.sync(id)).isFalse()

        assertThat((repo.status.value as SyncStatus.Failed).kind).isEqualTo(SyncFailureKind.NOT_A_PLAYLIST)
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
        assertThat(db.vodDao().countBySource(id)).isEqualTo(1)
    }

    @Test
    fun m3uResync_streamAbortedMidway_rollsBackPartialImport() = runTest {
        val (repo, sources, _) = repository()
        val id = syncedM3uSource(repo, sources)
        val big = buildString {
            appendLine("#EXTM3U")
            for (i in 0 until 6_000) {
                appendLine("#EXTINF:-1,Neu $i")
                appendLine("https://stream.example.invalid/neu/$i.ts")
            }
        }
        m3uOverride = { MockResponse().setBody(big).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY) }

        assertThat(repo.sync(id)).isFalse()

        // Weder Teilbestand der neuen Playlist noch Verlust des alten Bestands.
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
        assertThat(db.channelDao().observeVisible().first().map { it.name }).doesNotContain("Neu 0")
    }

    @Test
    fun m3uResync_emptyPlaylistForPopulatedSource_keepsLibrary() = runTest {
        val (repo, sources, _) = repository()
        val id = syncedM3uSource(repo, sources)
        m3uOverride = { MockResponse().setBody("#EXTM3U\n") }

        assertThat(repo.sync(id)).isFalse()

        assertThat((repo.status.value as SyncStatus.Failed).kind).isEqualTo(SyncFailureKind.EMPTY_PLAYLIST_KEPT)
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
    }

    @Test
    fun m3uSync_validEmptyPlaylistForNewSource_succeeds() = runTest {
        val (repo, sources, _) = repository()
        m3uOverride = { MockResponse().setBody("#EXTM3U\n") }
        val id = sources.add(SourceConfig(name = "Leer", type = SourceType.M3U, url = server.url("/list.m3u").toString()))

        assertThat(repo.sync(id)).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(0)
    }

    @Test
    fun m3uSync_missingHeaderWithValidEntries_importsWithWarning() = runTest {
        val (repo, sources, _) = repository()
        m3uOverride = { MockResponse().setBody("#EXTINF:-1,Ohne Kopf\nhttps://stream.example.invalid/live/9.ts\n") }
        val id = sources.add(SourceConfig(name = "Kopflos", type = SourceType.M3U, url = server.url("/list.m3u").toString()))

        assertThat(repo.sync(id)).isTrue()

        assertThat(db.channelDao().countBySource(id)).isEqualTo(1)
        assertThat((repo.status.value as SyncStatus.Finished).report.warnings).contains(SyncWarning(SyncWarningCode.PLAYLIST_NO_HEADER))
    }

    @Test
    fun m3uSync_success_replacesLibraryAndStripsEmbeddedCredentials() = runTest {
        val (repo, sources, secure) = repository()
        val id = syncedM3uSource(repo, sources)
        playlistChannels = 1
        now += 60_000
        assertThat(repo.sync(id)).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(1)

        val movie = db.vodDao().getPage(ContentKind.MOVIE, 10, 0).single()
        assertThat(movie.streamUrl).startsWith("c0re://source/$id/m3u/https/")
        assertThat(movie.streamUrl).doesNotContain("/u/p/")
        assertThat(movie.remoteId).doesNotContain("/u/p/")
        val creds = secure.credentials(id)!!
        assertThat(creds.userId).isEqualTo("u")
        assertThat(creds.password).isEqualTo("p")
    }
}
