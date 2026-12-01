package com.c0replayer.core.network.xtream

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.network.TestSupport
import com.c0replayer.core.network.TestSupport.baseUrl
import com.c0replayer.core.network.TestSupport.jsonResponse
import com.c0replayer.core.network.TestSupport.requireError
import com.c0replayer.core.network.TestSupport.requireSuccess
import com.c0replayer.core.network.TestSupport.takeRequestOrFail
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test

class XtreamClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: XtreamClient
    private lateinit var credentials: XtreamCredentials

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = XtreamClient(TestSupport.okHttp, TestSupport.json, TestSupport.io)
        credentials = XtreamCredentials(server.baseUrl(), "tester", "s3cret")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `authenticate liefert user_info und server_info`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """
                {"user_info":{"username":"tester","password":"s3cret","auth":1,"status":"Active","exp_date":"1767225600",
                  "is_trial":"0","active_cons":"0","max_connections":"2","allowed_output_formats":["m3u8","ts"]},
                 "server_info":{"url":"panel.example.invalid","port":"8080","https_port":"","server_protocol":"http",
                  "timezone":"Europe/Berlin","timestamp_now":1700000000}}
                """.trimIndent(),
            ),
        )
        val account = client.authenticate(server.baseUrl() + "player_api.php", "tester", "s3cret").requireSuccess()

        assertThat(account.userInfo.auth).isEqualTo(1)
        assertThat(account.userInfo.maxConnections).isEqualTo(2)
        assertThat(account.userInfo.isTrial).isFalse()
        assertThat(account.userInfo.expDate).isEqualTo(1767225600L)
        assertThat(account.userInfo.allowedOutputFormats).containsExactly("m3u8", "ts")
        assertThat(account.serverInfo?.httpsPort).isNull()
        assertThat(account.serverInfo?.timestampNow).isEqualTo(1700000000L)

        val request = server.takeRequestOrFail()
        assertThat(request.requestUrl?.encodedPath).isEqualTo("/player_api.php")
        assertThat(request.requestUrl?.queryParameter("username")).isEqualTo("tester")
        assertThat(request.requestUrl?.queryParameter("password")).isEqualTo("s3cret")
        assertThat(request.requestUrl?.queryParameter("action")).isNull()
        assertThat(request.getHeader("User-Agent")).isEqualTo("C0rePlayer/1.0 (Android)")
    }

    @Test
    fun `auth 0 als Zahl oder String ergibt Unauthorized`() = runBlocking {
        server.enqueue(jsonResponse("""{"user_info":{"auth":0}}"""))
        server.enqueue(jsonResponse("""{"user_info":{"auth":"0"}}"""))
        assertThat(client.authenticate(credentials).requireError()).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(client.authenticate(credentials).requireError()).isInstanceOf(AppError.Unauthorized::class.java)
    }

    @Test
    fun `leeres Array oder HTTP 401 ergibt Unauthorized ohne Passwort in Meldung`() = runBlocking {
        server.enqueue(jsonResponse("[]"))
        server.enqueue(jsonResponse("", code = 401))
        val first = client.authenticate(credentials).requireError()
        val second = client.authenticate(credentials).requireError()
        assertThat(first).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(second).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(first.message).doesNotContain("s3cret")
    }

    @Test
    fun `server 500 ergibt Http-Fehler`() = runBlocking {
        server.enqueue(jsonResponse("oops", code = 500))
        val error = client.getLiveCategories(credentials).requireError()
        assertThat((error as AppError.Http).code).isEqualTo(500)
    }

    @Test
    fun `live streams mit gemischten Zahl- und String-Typen`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """
                [
                  {"num":1,"name":"Kanal Eins","stream_type":"live","stream_id":"101","stream_icon":"","epg_channel_id":"eins.de",
                   "added":"1700000000","category_id":"5","tv_archive":1,"tv_archive_duration":"7"},
                  {"num":"2","name":"Kanal Zwei","stream_id":102,"stream_icon":null,"epg_channel_id":null,
                   "added":1700000001,"category_id":5,"tv_archive":"0","tv_archive_duration":""},
                  {"num":"","name":"Kanal Drei","stream_id":"103.0","tv_archive":"1","tv_archive_duration":3}
                ]
                """.trimIndent(),
            ),
        )
        val streams = client.getLiveStreams(credentials, categoryId = "5").requireSuccess()

        assertThat(streams).hasSize(3)
        assertThat(streams[0].streamId).isEqualTo(101L)
        assertThat(streams[0].tvArchiveDuration).isEqualTo(7)
        assertThat(streams[0].streamIcon).isNull()
        assertThat(streams[1].num).isEqualTo(2)
        assertThat(streams[1].categoryId).isEqualTo("5")
        assertThat(streams[1].tvArchive).isEqualTo(0)
        assertThat(streams[1].tvArchiveDuration).isNull()
        assertThat(streams[2].num).isNull()
        assertThat(streams[2].streamId).isEqualTo(103L)

        val request = server.takeRequestOrFail()
        assertThat(request.requestUrl?.queryParameter("action")).isEqualTo("get_live_streams")
        assertThat(request.requestUrl?.queryParameter("category_id")).isEqualTo("5")

        val sourceId = 9L
        val channel = XtreamMapper.toChannel(streams[0], sourceId, credentials)!!
        assertThat(channel.id).isEqualTo(StableId.of(sourceId, "live", 101L))
        assertThat(channel.categoryId).isEqualTo(StableId.of(sourceId, "cat-live", "5"))
        assertThat(channel.catchupType).isEqualTo(CatchupType.XTREAM)
        assertThat(channel.catchupDays).isEqualTo(7)
        assertThat(channel.epgChannelId).isEqualTo("eins.de")
        assertThat(channel.streamUrl).isEqualTo("c0re://source/9/live/101.ts")
        assertThat(channel.streamUrl).doesNotContain("s3cret")

        val noArchive = XtreamMapper.toChannel(streams[1], sourceId, credentials)!!
        assertThat(noArchive.catchupType).isEqualTo(CatchupType.NONE)
        assertThat(noArchive.catchupDays).isEqualTo(0)
    }

    @Test
    fun `20000 live streams werden streamend verarbeitet`() = runBlocking {
        val total = 20_000
        val body = Buffer()
        body.writeUtf8("﻿  [")
        for (i in 1..total) {
            if (i > 1) body.writeUtf8(",")
            val id = if (i % 2 == 0) "\"$i\"" else "$i"
            val archive = if (i % 3 == 0) "\"1\"" else "0"
            body.writeUtf8(
                """{"num":$id,"name":"Sender $i","stream_type":"live","stream_id":$id,"stream_icon":"",""" +
                    """"epg_channel_id":"ch$i","added":"1700000000","category_id":"${i % 50}","tv_archive":$archive,""" +
                    """"tv_archive_duration":"${i % 14}","custom_sid":null,"direct_source":""}""",
            )
        }
        body.writeUtf8("]")
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(body))

        var seen = 0
        var idSum = 0L
        var archived = 0
        val count = client.streamLiveStreams(credentials) { stream ->
            seen++
            idSum += stream.streamId ?: 0
            if (stream.tvArchive == 1) archived++
        }.requireSuccess()

        assertThat(count).isEqualTo(total)
        assertThat(seen).isEqualTo(total)
        assertThat(idSum).isEqualTo(total.toLong() * (total + 1) / 2)
        assertThat(archived).isEqualTo(total / 3)
    }

    @Test
    fun `leere Antwort oder Objekt statt Array ist ein Formatfehler, leeres Array ist echt leer`() = runBlocking {
        server.enqueue(jsonResponse(""))
        server.enqueue(jsonResponse("{}"))
        server.enqueue(jsonResponse("null"))
        server.enqueue(jsonResponse(" [ ] "))
        val empty = client.streamLiveStreams(credentials) {}.requireError()
        val obj = client.getVodStreams(credentials).requireError()
        val nul = client.streamSeries(credentials) {}.requireError()
        assertThat(XtreamClient.isUnexpectedFormat(empty)).isTrue()
        assertThat(XtreamClient.isUnexpectedFormat(obj)).isTrue()
        assertThat(XtreamClient.isUnexpectedFormat(nul)).isTrue()
        assertThat(obj.message).doesNotContain("s3cret")
        assertThat(client.streamLiveStreams(credentials) {}.requireSuccess()).isEqualTo(0)
        assertThat(XtreamClient.isUnexpectedFormat(AppError.Parse("andere Ursache"))).isFalse()
    }

    @Test
    fun `defekte Elemente werden uebersprungen und gezaehlt`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """[{"stream_id":1,"name":"Eins"}, 42, "kaputt", null, [1,2], {"stream_id":"2","name":"Zwei"}]""",
            ),
        )
        val names = mutableListOf<String?>()
        var skipped = 0
        val count = client.streamLiveStreams(credentials, onSkipped = { skipped = it }) { names += it.name }.requireSuccess()

        assertThat(count).isEqualTo(2)
        assertThat(skipped).isEqualTo(4)
        assertThat(names).containsExactly("Eins", "Zwei").inOrder()
    }

    @Test
    fun `ohne defekte Elemente wird onSkipped nicht aufgerufen`() = runBlocking {
        server.enqueue(jsonResponse("""[{"stream_id":1,"name":"Eins"}]"""))
        var called = false
        client.streamVodStreams(credentials, onSkipped = { called = true }) {}.requireSuccess()
        assertThat(called).isFalse()
    }

    @Test
    fun `vod und serien werden gemappt`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """[{"num":1,"name":"Ein Film (2021)","stream_id":"55","stream_icon":"http://img.example.invalid/p.jpg",
                   "rating":"7.5","added":"1600000000","category_id":"3","container_extension":"mkv"}]""",
            ),
        )
        server.enqueue(
            jsonResponse(
                """[{"num":1,"name":"Eine Serie","series_id":77,"cover":"http://img.example.invalid/c.jpg","plot":"Plot",
                   "genre":"Drama","releaseDate":"2019-03-01","last_modified":"1600000000","rating":"8",
                   "backdrop_path":["http://img.example.invalid/b.jpg"],"episode_run_time":"45","category_id":"4"}]""",
            ),
        )
        val movie = XtreamMapper.toMovie(client.getVodStreams(credentials).requireSuccess().single(), 1L, credentials)!!
        assertThat(movie.kind).isEqualTo(ContentKind.MOVIE)
        assertThat(movie.year).isEqualTo(2021)
        assertThat(movie.rating).isEqualTo(7.5)
        assertThat(movie.streamUrl).isEqualTo("c0re://source/1/movie/55.mkv")
        assertThat(movie.addedAt).isEqualTo(1_600_000_000_000L)
        assertThat(movie.categoryId).isEqualTo(StableId.of(1L, "cat-movie", "3"))

        val series = XtreamMapper.toSeries(client.getSeries(credentials).requireSuccess().single(), 1L)!!
        assertThat(series.kind).isEqualTo(ContentKind.SERIES)
        assertThat(series.id).isEqualTo(StableId.of(1L, "series", 77L))
        assertThat(series.year).isEqualTo(2019)
        assertThat(series.backdropUrl).isEqualTo("http://img.example.invalid/b.jpg")
        assertThat(series.durationSec).isEqualTo(45 * 60L)
        assertThat(series.streamUrl).isNull()
    }

    @Test
    fun `series info mit Episoden-Map und leerem info-Array`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """
                {"seasons":[{"season_number":"1","name":"Staffel 1"}],
                 "info":{"name":"Eine Serie","plot":"Plot","backdrop_path":[]},
                 "episodes":{
                   "2":[{"id":"902","episode_num":"1","title":"S2E1","container_extension":"mp4","info":[]}],
                   "1":[{"id":"802","episode_num":2,"title":"S1E2","container_extension":"mkv","season":1,
                         "info":{"duration_secs":"2700","plot":"Zwei","movie_image":"http://img.example.invalid/e.jpg"}},
                        {"id":"801","episode_num":1,"title":"S1E1","container_extension":"mkv","season":"1","info":{}}]
                 }}
                """.trimIndent(),
            ),
        )
        val info = client.getSeriesInfo(credentials, 77L).requireSuccess()
        assertThat(info.details?.name).isEqualTo("Eine Serie")
        assertThat(info.seasons.single().seasonNumber).isEqualTo(1)
        assertThat(info.episodes.map { it.id }).containsExactly("801", "802", "902").inOrder()
        assertThat(info.episodes.last().season).isEqualTo(2)

        val episodes = XtreamMapper.toEpisodes(info, 1L, credentials)
        val e2 = episodes[1]
        assertThat(e2.seriesId).isEqualTo(StableId.of(1L, "series", 77L))
        assertThat(e2.season).isEqualTo(1)
        assertThat(e2.episode).isEqualTo(2)
        assertThat(e2.durationSec).isEqualTo(2700L)
        assertThat(e2.plot).isEqualTo("Zwei")
        assertThat(e2.streamUrl).isEqualTo("c0re://source/1/series/802.mkv")

        val request = server.takeRequestOrFail()
        assertThat(request.requestUrl?.queryParameter("action")).isEqualTo("get_series_info")
        assertThat(request.requestUrl?.queryParameter("series_id")).isEqualTo("77")
    }

    @Test
    fun `kategorien werden gemappt`() = runBlocking {
        server.enqueue(jsonResponse("""[{"category_id":"5","category_name":"News","parent_id":0},{"category_id":6}]"""))
        val categories = client.getLiveCategories(credentials).requireSuccess()
        val mapped = categories.mapIndexedNotNull { i, c -> XtreamMapper.toCategory(c, 2L, ContentKind.LIVE, i) }
        assertThat(mapped).hasSize(2)
        assertThat(mapped[0].name).isEqualTo("News")
        assertThat(mapped[0].id).isEqualTo(StableId.of(2L, "cat-live", "5"))
        assertThat(mapped[1].name).isEqualTo("6")
    }
}
