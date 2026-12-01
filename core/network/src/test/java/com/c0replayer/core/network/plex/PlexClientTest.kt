package com.c0replayer.core.network.plex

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

class PlexClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: PlexClient
    private lateinit var plex: PlexServer

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = PlexClient(TestSupport.okHttp, TestSupport.json, TestSupport.io)
        plex = PlexServer(server.baseUrl(), token = "plex-test-token", clientIdentifier = "device-123")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `sections werden geladen und Header gesetzt`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"MediaContainer":{"size":3,"Directory":[
                    {"key":"1","title":"Filme","type":"movie"},
                    {"key":"2","title":"Serien","type":"show"},
                    {"key":"3","title":"Musik","type":"artist"}]}}""",
            ),
        )
        val sections = client.getLibrarySections(plex).requireSuccess()
        assertThat(sections.map { it.title }).containsExactly("Filme", "Serien", "Musik").inOrder()

        val categories = sections.mapNotNull { PlexMapper.toCategory(it, 4L) }
        assertThat(categories.map { it.kind }).containsExactly(ContentKind.MOVIE, ContentKind.SERIES).inOrder()

        val request = server.takeRequestOrFail()
        assertThat(request.path).isEqualTo("/library/sections")
        assertThat(request.getHeader("Accept")).isEqualTo("application/json")
        assertThat(request.getHeader("X-Plex-Token")).isEqualTo("plex-test-token")
        assertThat(request.getHeader("X-Plex-Client-Identifier")).isEqualTo("device-123")
        assertThat(request.getHeader("X-Plex-Product")).isEqualTo("C0rePlayer")
    }

    @Test
    fun `section items werden auf VodItems gemappt`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"MediaContainer":{"size":2,"totalSize":250,"Metadata":[
                  {"ratingKey":"100","type":"movie","title":"Ein Film","summary":"Handlung","year":2020,
                   "thumb":"/library/metadata/100/thumb/1","art":"/library/metadata/100/art/1","duration":5400000,
                   "rating":7.9,"addedAt":1600000000,"Genre":[{"tag":"Action"},{"tag":"Drama"}],
                   "Media":[{"container":"mkv","Part":[{"id":555,"key":"/library/parts/555/1600000000/file.mkv","container":"mkv"}]}]},
                  {"ratingKey":"200","type":"show","title":"Eine Serie","year":"2018","thumb":"/library/metadata/200/thumb/2","leafCount":20}
                ]}}""",
            ),
        )
        val page = client.getSectionItems(plex, "1", start = 0, size = 2).requireSuccess()
        assertThat(page.totalSize).isEqualTo(250)

        val movie = PlexMapper.toVodItem(page.items[0], 4L, plex, sectionKey = "1")!!
        assertThat(movie.kind).isEqualTo(ContentKind.MOVIE)
        assertThat(movie.id).isEqualTo(StableId.of(4L, "movie", "100"))
        assertThat(movie.categoryId).isEqualTo(StableId.of(4L, "cat-movie", "1"))
        assertThat(movie.durationSec).isEqualTo(5400L)
        assertThat(movie.genre).isEqualTo("Action, Drama")
        assertThat(movie.addedAt).isEqualTo(1_600_000_000_000L)
        assertThat(movie.containerExtension).isEqualTo("mkv")
        assertThat(movie.streamUrl).isEqualTo("c0re://source/4/path/library/parts/555/1600000000/file.mkv")
        assertThat(movie.posterUrl).isEqualTo("c0re://source/4/path/library/metadata/100/thumb/1")
        assertThat(movie.posterUrl).doesNotContain("plex-test-token")

        val show = PlexMapper.toVodItem(page.items[1], 4L, plex)!!
        assertThat(show.kind).isEqualTo(ContentKind.SERIES)
        assertThat(show.year).isEqualTo(2018)
        assertThat(show.streamUrl).isNull()

        val request = server.takeRequestOrFail()
        assertThat(request.requestUrl?.encodedPath).isEqualTo("/library/sections/1/all")
        assertThat(request.requestUrl?.queryParameter("X-Plex-Container-Start")).isEqualTo("0")
        assertThat(request.requestUrl?.queryParameter("X-Plex-Container-Size")).isEqualTo("2")
    }

    @Test
    fun `children liefern Episoden`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"MediaContainer":{"Metadata":[
                  {"ratingKey":"301","type":"episode","title":"Pilot","index":1,"parentIndex":1,"grandparentRatingKey":"200",
                   "duration":1800000,"Media":[{"Part":[{"id":9,"key":"/library/parts/9/1/file.mp4"}]}]},
                  {"ratingKey":"302","type":"episode","title":"Ohne Datei","index":2,"parentIndex":1}
                ]}}""",
            ),
        )
        val children = client.getChildren(plex, "250").requireSuccess()
        val episodes = children.mapNotNull { PlexMapper.toEpisode(it, 4L, plex) }
        assertThat(episodes).hasSize(1)
        val pilot = episodes.single()
        assertThat(pilot.seriesId).isEqualTo(StableId.of(4L, "series", "200"))
        assertThat(pilot.season).isEqualTo(1)
        assertThat(pilot.episode).isEqualTo(1)
        assertThat(pilot.durationSec).isEqualTo(1800L)
        assertThat(server.takeRequestOrFail().path).isEqualTo("/library/metadata/250/children")
    }

    @Test
    fun `url-builder und 401`() = runBlocking {
        assertThat(PlexUrls.streamUrl(plex, "555")).isEqualTo("${server.baseUrl()}library/parts/555/file?X-Plex-Token=plex-test-token")
        val transcoded = PlexUrls.imageUrl(plex, "/library/metadata/1/thumb/2", width = 300, height = 450)!!
        assertThat(transcoded).contains("/photo/:/transcode?width=300&height=450")
        assertThat(PlexUrls.imageUrl(plex, null)).isNull()

        server.enqueue(jsonResponse("", code = 401))
        assertThat(client.getLibrarySections(plex).requireError()).isInstanceOf(AppError.Unauthorized::class.java)
    }
}
