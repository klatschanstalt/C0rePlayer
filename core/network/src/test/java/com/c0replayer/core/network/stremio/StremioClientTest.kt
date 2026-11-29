package com.c0replayer.core.network.stremio

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.network.TestSupport
import com.c0replayer.core.network.TestSupport.baseUrl
import com.c0replayer.core.network.TestSupport.jsonResponse
import com.c0replayer.core.network.TestSupport.requireError
import com.c0replayer.core.network.TestSupport.requireSuccess
import com.c0replayer.core.network.TestSupport.takeRequestOrFail
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class StremioClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: StremioClient
    private lateinit var base: String

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = StremioClient(TestSupport.okHttp, TestSupport.json, TestSupport.io)
        base = server.baseUrl() + "cfg"
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `basis-url wird aus der Manifest-URL abgeleitet`() {
        assertThat(StremioUrls.baseUrlFromManifest("stremio://addon.example.invalid/abc/manifest.json"))
            .isEqualTo("https://addon.example.invalid/abc")
        assertThat(StremioUrls.baseUrlFromManifest("https://addon.example.invalid/manifest.json?x=1"))
            .isEqualTo("https://addon.example.invalid")
        assertThat(StremioUrls.baseUrlFromManifest("https://addon.example.invalid/abc/"))
            .isEqualTo("https://addon.example.invalid/abc")
        assertThat(StremioUrls.resource("https://addon.example.invalid", "stream", "series", "tt0000001:1:2"))
            .isEqualTo("https://addon.example.invalid/stream/series/tt0000001:1:2.json")
        assertThat(StremioUrls.resource("https://addon.example.invalid", "catalog", "movie", "top", mapOf("genre" to "Sci Fi", "skip" to "100")))
            .isEqualTo("https://addon.example.invalid/catalog/movie/top/genre=Sci%20Fi&skip=100.json")
    }

    @Test
    fun `manifest wird geladen inklusive gemischter resources`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"id":"org.example.addon","version":"1.0.0","name":"Test-Addon","types":["movie","series"],
                   "catalogs":[{"type":"movie","id":"top","name":"Top","extra":[{"name":"skip","isRequired":false}]},
                               {"type":"channel","id":"tv","name":"TV"}],
                   "resources":["catalog",{"name":"meta","types":["series"]},{"name":"stream","types":["movie","series"],"idPrefixes":["tt"]}]}""",
            ),
        )
        val manifest = client.getManifest("$base/manifest.json").requireSuccess()
        assertThat(manifest.name).isEqualTo("Test-Addon")
        assertThat(manifest.supportsResource("catalog")).isTrue()
        assertThat(manifest.supportsResource("meta", "series")).isTrue()
        assertThat(manifest.supportsResource("meta", "movie")).isFalse()
        assertThat(manifest.supportsResource("subtitles")).isFalse()
        assertThat(manifest.catalogs.mapNotNull { StremioMapper.toCategory(it, 5L) }.map { it.kind })
            .containsExactly(ContentKind.MOVIE)
        assertThat(server.takeRequestOrFail().path).isEqualTo("/cfg/manifest.json")
    }

    @Test
    fun `catalog wird auf VodItems gemappt`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"metas":[
                  {"id":"tt0000001","type":"movie","name":"Ein Film","poster":"https://img.example.invalid/p.jpg",
                   "releaseInfo":"2021","imdbRating":"7.4","genres":["Action"],"runtime":"2h 5min"},
                  {"id":"tt0000002","type":"series","name":"Eine Serie","releaseInfo":"2019–2022","imdbRating":8.1}
                ]}""",
            ),
        )
        val catalog = StremioCatalogDescriptor(type = "movie", id = "top", name = "Top")
        val metas = client.getCatalog(base, "movie", "top", skip = 100).requireSuccess()
        assertThat(server.takeRequestOrFail().path).isEqualTo("/cfg/catalog/movie/top/skip=100.json")

        val movie = StremioMapper.toVodItem(metas[0], 5L, base, catalog)!!
        assertThat(movie.kind).isEqualTo(ContentKind.MOVIE)
        assertThat(movie.id).isEqualTo(StableId.of(5L, "movie", "tt0000001"))
        assertThat(movie.year).isEqualTo(2021)
        assertThat(movie.rating).isEqualTo(7.4)
        assertThat(movie.durationSec).isEqualTo(2 * 3600L + 5 * 60L)
        assertThat(movie.streamUrl).isEqualTo("$base/stream/movie/tt0000001.json")
        assertThat(movie.categoryId).isEqualTo(StableId.of(5L, "cat-movie", "movie/top"))

        val series = StremioMapper.toVodItem(metas[1], 5L, base)!!
        assertThat(series.kind).isEqualTo(ContentKind.SERIES)
        assertThat(series.year).isEqualTo(2019)
        assertThat(series.streamUrl).isNull()
    }

    @Test
    fun `meta liefert Episoden und streams werden gelesen`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"meta":{"id":"tt0000002","type":"series","name":"Eine Serie","videos":[
                  {"id":"tt0000002:1:2","title":"Zweite","season":1,"episode":2},
                  {"id":"tt0000002:1:1","name":"Erste","season":"1","number":"1","thumbnail":"https://img.example.invalid/t.jpg"},
                  {"id":"trailer","title":"Trailer"}
                ]}}""",
            ),
        )
        server.enqueue(
            jsonResponse(
                """{"streams":[
                  {"url":"https://cdn.example.invalid/v.mp4","name":"HD","title":"1080p",
                   "behaviorHints":{"notWebReady":true,"bingeGroup":"g1","proxyHeaders":{"request":{"Referer":"https://ref.example.invalid"}}}},
                  {"infoHash":"abcdef","fileIdx":"0","name":"Torrent"}
                ]}""",
            ),
        )
        val meta = client.getMeta(base, "series", "tt0000002").requireSuccess()
        val episodes = StremioMapper.toEpisodes(meta, 5L, base)
        assertThat(episodes.map { it.remoteId }).containsExactly("tt0000002:1:1", "tt0000002:1:2").inOrder()
        assertThat(episodes[0].title).isEqualTo("Erste")
        assertThat(episodes[0].seriesId).isEqualTo(StableId.of(5L, "series", "tt0000002"))
        assertThat(episodes[0].streamUrl).isEqualTo("$base/stream/series/tt0000002:1:1.json")
        assertThat(server.takeRequestOrFail().path).isEqualTo("/cfg/meta/series/tt0000002.json")

        val streams = client.getStreams(base, "series", "tt0000002:1:1").requireSuccess()
        assertThat(streams).hasSize(2)
        assertThat(streams[0].isDirectlyPlayable).isTrue()
        assertThat(streams[0].behaviorHints?.notWebReady).isTrue()
        assertThat(streams[0].behaviorHints?.requestHeaders).containsExactly("Referer", "https://ref.example.invalid")
        assertThat(streams[1].isDirectlyPlayable).isFalse()
        assertThat(streams[1].fileIdx).isEqualTo(0)
        assertThat(server.takeRequestOrFail().path).isEqualTo("/cfg/stream/series/tt0000002:1:1.json")
    }

    @Test
    fun `fehlendes meta ergibt NotFound`() = runBlocking {
        server.enqueue(jsonResponse("""{"meta":null}"""))
        assertThat(client.getMeta(base, "movie", "tt1").requireError()).isInstanceOf(AppError.NotFound::class.java)
    }
}
