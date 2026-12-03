package com.c0replayer.core.data

import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.EpgImporter
import com.c0replayer.core.data.sync.FileLocalContentOpener
import com.c0replayer.core.data.sync.HttpStreams
import com.c0replayer.core.data.sync.PlaylistImporter
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.DesktopDataStores
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.m3u.M3uParser
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * End-to-End auf der Desktop-JVM: dieselbe Sync-Pipeline wie auf Android (Quellcode aus :core:data) schreibt
 * M3U-/Xtream-Inhalte und XMLTV in die Desktop-Datenbank (gebündeltes SQLite, FTS5).
 */
class DesktopSyncTest {
    private val server = MockWebServer()
    private val now = 1_735_740_000_000L // 2025-01-01 14:00 UTC
    private lateinit var db: C0reDatabase
    private lateinit var dir: File

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory()
        dir = Files.createTempDirectory("c0re-sync").toFile()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                return when (url.encodedPath) {
                    "/list.m3u" -> MockResponse().setBody(playlist())
                    "/epg.xml", "/xmltv.php" -> MockResponse().setBody(XMLTV)
                    "/player_api.php" -> xtream(url.queryParameter("action"))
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
        dir.deleteRecursively()
    }

    private fun playlist() = buildString {
        appendLine("""#EXTM3U url-tvg="${server.url("/epg.xml")}"""")
        for (i in 0 until 3) {
            appendLine("""#EXTINF:-1 tvg-id="ch$i" group-title="Gruppe",Sender $i""")
            appendLine("https://stream.example.invalid/live/$i.ts")
        }
        appendLine("""#EXTINF:-1 group-title="Filme",Ein Film""")
        appendLine("https://stream.example.invalid/movie/u/p/1.mkv")
    }

    private fun xtream(action: String?): MockResponse {
        val body = when (action) {
            null -> """{"user_info":{"auth":1,"status":"Active"},"server_info":{"url":"example.invalid"}}"""
            "get_live_categories" -> """[{"category_id":"1","category_name":"Sport"}]"""
            "get_live_streams" -> """[{"stream_id":101,"name":"Sport 1","category_id":"1","epg_channel_id":"ch0","tv_archive":1,"tv_archive_duration":"3"}]"""
            "get_vod_categories" -> """[{"category_id":"10","category_name":"Action"}]"""
            "get_vod_streams" -> """[{"stream_id":501,"name":"Matrix","category_id":"10","container_extension":"mkv"}]"""
            "get_series_categories" -> """[{"category_id":"20","category_name":"Drama"}]"""
            "get_series" -> """[{"series_id":900,"name":"Eine Serie","category_id":"20"}]"""
            else -> "[]"
        }
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }

    private fun repository(stores: DesktopDataStores): Pair<SourceSyncRepository, SourceRepository> {
        val okHttp = OkHttpClient()
        val json = C0reNetworkJson.default
        val io = Dispatchers.IO
        val secure = SecureStorage(stores.secure)
        val mediaBrowser = MediaBrowserClient(okHttp, json, io)
        val sources = SourceRepository(db.sourceDao())
        val repo = SourceSyncRepository(
            localContent = FileLocalContentOpener,
            database = db,
            sources = sources,
            preferences = UserPreferencesRepository(stores.preferences),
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
        return repo to sources
    }

    @Test
    fun m3uSync_importsChannelsVodAndEpg() = runBlocking<Unit> {
        val (repo, sources) = repository(DesktopDataStores(dir))
        val id = sources.add(SourceConfig(name = "Playlist", type = SourceType.M3U, url = server.url("/list.m3u").toString()))

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.channels).isEqualTo(3)
        assertThat(report.movies).isEqualTo(1)
        assertThat(report.programs).isEqualTo(2)
        assertThat(db.searchDao().searchPrograms("nachricht*", now)).hasSize(1)
    }

    @Test
    fun localPlaylistFile_isImported() = runBlocking<Unit> {
        val file = File(dir, "liste.m3u").apply { writeText(playlist()) }
        val (repo, sources) = repository(DesktopDataStores(dir))
        val id = sources.add(SourceConfig(name = "Datei", type = SourceType.M3U, url = file.toURI().toString()))

        assertThat(repo.sync(id)).isTrue()
        assertThat(db.channelDao().countBySource(id)).isEqualTo(3)
    }

    @Test
    fun xtreamSync_importsLiveVodAndSeries() = runBlocking<Unit> {
        val stores = DesktopDataStores(dir)
        val (repo, sources) = repository(stores)
        val id = sources.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = server.url("/").toString(), username = "user"))
        SecureStorage(stores.secure).setCredentials(id, SourceCredentials(password = "pass"))

        assertThat(repo.sync(id)).isTrue()

        val report = (repo.status.value as SyncStatus.Finished).report
        assertThat(report.channels).isEqualTo(1)
        assertThat(report.movies).isEqualTo(1)
        assertThat(report.series).isEqualTo(1)
    }

    private companion object {
        val XMLTV = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE tv SYSTEM "xmltv.dtd">
            <tv>
              <programme start="20250101140000 +0000" stop="20250101160000 +0000" channel="ch0"><title>FC A vs. FC B</title><category>Fußball</category></programme>
              <programme start="20250101160000 +0000" stop="20250101170000 +0000" channel="ch1"><title>Nachrichten</title></programme>
              <programme start="20250101160000 +0000" stop="20250101170000 +0000" channel="fremd"><title>Ignoriert</title></programme>
            </tv>
        """.trimIndent()
    }
}
