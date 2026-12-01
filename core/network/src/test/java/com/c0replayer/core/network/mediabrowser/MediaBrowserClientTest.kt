package com.c0replayer.core.network.mediabrowser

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

class MediaBrowserClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: MediaBrowserClient

    private val authResponse = """{"AccessToken":"jf-token","User":{"Id":"user-1","Name":"tester"},"ServerId":"srv"}"""

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = MediaBrowserClient(TestSupport.okHttp, TestSupport.json, TestSupport.io)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `jellyfin authentifizierung nutzt Authorization-Header`() = runBlocking {
        server.enqueue(jsonResponse(authResponse))
        val session = client.authenticateByName(
            MediaBrowserFlavor.JELLYFIN, server.baseUrl(), "tester", "pw-test", "dev-1",
        ).requireSuccess()

        assertThat(session.accessToken).isEqualTo("jf-token")
        assertThat(session.userId).isEqualTo("user-1")
        assertThat(session.toString()).doesNotContain("jf-token")

        val request = server.takeRequestOrFail()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.path).isEqualTo("/Users/AuthenticateByName")
        assertThat(request.getHeader("Authorization"))
            .isEqualTo("MediaBrowser Client=\"C0rePlayer\", Device=\"Android\", DeviceId=\"dev-1\", Version=\"1.0\"")
        assertThat(request.getHeader("X-Emby-Authorization")).isNull()
        val body = request.body.readUtf8()
        assertThat(body).contains("\"Username\":\"tester\"")
        assertThat(body).contains("\"Pw\":\"pw-test\"")
    }

    @Test
    fun `emby nutzt X-Emby-Authorization und X-Emby-Token`() = runBlocking {
        server.enqueue(jsonResponse(authResponse))
        server.enqueue(jsonResponse("""{"Items":[{"Id":"v1","Name":"Filme","CollectionType":"movies"}],"TotalRecordCount":1}"""))

        val session = client.authenticateByName(MediaBrowserFlavor.EMBY, server.baseUrl(), "tester", "pw-test", "dev-2")
            .requireSuccess()
        val authRequest = server.takeRequestOrFail()
        assertThat(authRequest.getHeader("X-Emby-Authorization")).startsWith("MediaBrowser Client=\"C0rePlayer\"")
        assertThat(authRequest.getHeader("Authorization")).isNull()
        assertThat(authRequest.getHeader("X-Emby-Token")).isNull()

        val views = client.getViews(session).requireSuccess()
        assertThat(views.single().name).isEqualTo("Filme")
        val viewsRequest = server.takeRequestOrFail()
        assertThat(viewsRequest.path).isEqualTo("/Users/user-1/Views")
        assertThat(viewsRequest.getHeader("X-Emby-Token")).isEqualTo("jf-token")
        assertThat(viewsRequest.getHeader("X-Emby-Authorization")).endsWith("Token=\"jf-token\"")
    }

    @Test
    fun `fehlender Token ergibt Unauthorized`() = runBlocking {
        server.enqueue(jsonResponse("""{"User":{"Id":"user-1"}}"""))
        val error = client.authenticateByName(MediaBrowserFlavor.JELLYFIN, server.baseUrl(), "a", "b", "d").requireError()
        assertThat(error).isInstanceOf(AppError.Unauthorized::class.java)
    }

    @Test
    fun `items werden seitenweise geladen und gemappt`() = runBlocking {
        val session = MediaBrowserSession(MediaBrowserFlavor.JELLYFIN, server.baseUrl().trimEnd('/'), "user-1", "jf-token", "dev-1")
        server.enqueue(
            jsonResponse(
                """{"Items":[
                  {"Id":"m1","Name":"Ein Film","Type":"Movie","Overview":"Text","ProductionYear":2022,"CommunityRating":6.8,
                   "Genres":["Sci-Fi"],"RunTimeTicks":72000000000,"DateCreated":"2023-05-01T12:00:00.1234567Z",
                   "ImageTags":{"Primary":"tag1"},"BackdropImageTags":["bd1"],"Container":"mkv"},
                  {"Id":"s1","Name":"Eine Serie","Type":"Series","DateCreated":"2023-05-01T12:00:00.0000000+00:00"},
                  {"Id":"x1","Name":"Ordner","Type":"Folder"}
                ],"TotalRecordCount":120,"StartIndex":100}""",
            ),
        )
        val page = client.getItems(session, parentId = "lib-1", startIndex = 100, limit = 50).requireSuccess()
        assertThat(page.totalRecordCount).isEqualTo(120)
        assertThat(page.hasMore).isTrue()

        val request = server.takeRequestOrFail()
        val url = request.requestUrl!!
        assertThat(url.encodedPath).isEqualTo("/Items")
        assertThat(url.queryParameter("userId")).isEqualTo("user-1")
        assertThat(url.queryParameter("ParentId")).isEqualTo("lib-1")
        assertThat(url.queryParameter("IncludeItemTypes")).isEqualTo("Movie,Series")
        assertThat(url.queryParameter("StartIndex")).isEqualTo("100")
        assertThat(url.queryParameter("Limit")).isEqualTo("50")
        assertThat(request.getHeader("Authorization")).endsWith("Token=\"jf-token\"")

        val mapped = page.items.mapNotNull { MediaBrowserMapper.toVodItem(it, 3L, session, parentViewId = "lib-1") }
        assertThat(mapped).hasSize(2)
        val movie = mapped[0]
        assertThat(movie.kind).isEqualTo(ContentKind.MOVIE)
        assertThat(movie.id).isEqualTo(StableId.of(3L, "movie", "m1"))
        assertThat(movie.durationSec).isEqualTo(7200L)
        assertThat(movie.addedAt).isEqualTo(1_682_942_400_123L)
        assertThat(movie.posterUrl).isEqualTo("${server.baseUrl()}Items/m1/Images/Primary?tag=tag1")
        assertThat(movie.streamUrl).isEqualTo("c0re://source/3/path/Videos/m1/stream?static=true")
        assertThat(movie.streamUrl).doesNotContain("jf-token")
        assertThat(mapped[1].kind).isEqualTo(ContentKind.SERIES)
        assertThat(mapped[1].addedAt).isEqualTo(1_682_942_400_000L)
    }

    @Test
    fun `episoden und live-kanaele werden gemappt`() = runBlocking {
        val session = MediaBrowserSession(MediaBrowserFlavor.EMBY, server.baseUrl(), "user-1", "tok", "dev")
        server.enqueue(
            jsonResponse(
                """{"Items":[{"Id":"e1","Name":"Pilot","Type":"Episode","IndexNumber":1,"ParentIndexNumber":2,
                   "SeriesId":"s1","RunTimeTicks":18000000000}]}""",
            ),
        )
        server.enqueue(jsonResponse("""{"Items":[{"Id":"c1","Name":"Kanal","ChannelNumber":"7","ImageTags":{"Primary":"t"}}],"TotalRecordCount":1}"""))

        val episode = MediaBrowserMapper.toEpisode(client.getEpisodes(session, "s1").requireSuccess().single(), 3L, session)!!
        assertThat(episode.season).isEqualTo(2)
        assertThat(episode.episode).isEqualTo(1)
        assertThat(episode.seriesId).isEqualTo(StableId.of(3L, "series", "s1"))
        assertThat(episode.durationSec).isEqualTo(1800L)
        assertThat(server.takeRequestOrFail().requestUrl?.encodedPath).isEqualTo("/Shows/s1/Episodes")

        val channel = MediaBrowserMapper.toChannel(client.getLiveTvChannels(session).requireSuccess().items.single(), 3L, session)!!
        assertThat(channel.number).isEqualTo(7)
        assertThat(channel.id).isEqualTo(StableId.of(3L, "live", "c1"))
        assertThat(server.takeRequestOrFail().requestUrl?.encodedPath).isEqualTo("/LiveTv/Channels")
    }
}
