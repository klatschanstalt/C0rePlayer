package com.c0replayer.core.network.opensubtitles

import com.c0replayer.core.common.AppError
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

class OpenSubtitlesClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OpenSubtitlesClient

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = OpenSubtitlesClient(TestSupport.okHttp, TestSupport.json, TestSupport.io, server.baseUrl() + "api/v1/")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `ohne API-Key wird kein Request gesendet`() = runBlocking {
        assertThat(client.search(apiKey = null, query = "film").requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(client.search(apiKey = "  ", imdbId = "tt0000001").requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(client.download(apiKey = "", fileId = 1).requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(client.login(apiKey = null, username = "u", password = "p").requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun `ohne Suchkriterium Validation-Fehler`() = runBlocking {
        assertThat(client.search(apiKey = "user-key").requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun `suche mit Key setzt Header und mappt Ergebnisse`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"total_count":2,"data":[
                  {"id":"1","type":"subtitle","attributes":{"language":"de","download_count":1234,"hearing_impaired":false,
                    "fps":23.976,"from_trusted":true,"release":"Film.2021.1080p","files":[{"file_id":4711,"file_name":"film.srt"}]}},
                  {"id":"2","type":"subtitle","attributes":{"language":"en","download_count":"5","hearing_impaired":true,
                    "fps":0,"release":null,"files":[{"file_id":"4712","file_name":"film.en.srt"}]}},
                  {"id":"3","type":"subtitle","attributes":{"language":"fr","files":[]}}
                ]}""",
            ),
        )
        val results = client.search(
            apiKey = "user-key",
            imdbId = "tt0000123",
            languages = listOf("EN", "de"),
            season = 1,
            episode = 2,
        ).requireSuccess()

        assertThat(results).hasSize(2)
        assertThat(results[0]).isEqualTo(
            SubtitleResult(4711, "de", "Film.2021.1080p", 1234, false, 23.976, true, "film.srt"),
        )
        assertThat(results[1].fileId).isEqualTo(4712)
        assertThat(results[1].release).isEqualTo("film.en.srt")
        assertThat(results[1].fps).isNull()
        assertThat(results[1].hearingImpaired).isTrue()

        val request = server.takeRequestOrFail()
        assertThat(request.getHeader("Api-Key")).isEqualTo("user-key")
        assertThat(request.getHeader("User-Agent")).isEqualTo("C0rePlayer v1.0")
        assertThat(request.getHeader("Content-Type")).isEqualTo("application/json")
        assertThat(request.path).isEqualTo("/api/v1/subtitles?episode_number=2&imdb_id=123&languages=de%2Cen&season_number=1")
    }

    @Test
    fun `download mit Token und 401-Mapping`() = runBlocking {
        server.enqueue(jsonResponse("""{"link":"https://dl.example.invalid/x.srt","file_name":"x.srt","requests":3,"remaining":17}"""))
        server.enqueue(jsonResponse("""{"message":"invalid"}""", code = 401))

        val download = client.download("user-key", 4711, token = "user-token").requireSuccess()
        assertThat(download.link).isEqualTo("https://dl.example.invalid/x.srt")
        assertThat(download.remaining).isEqualTo(17)
        val request = server.takeRequestOrFail()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.path).isEqualTo("/api/v1/download")
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer user-token")
        assertThat(request.body.readUtf8()).isEqualTo("""{"file_id":4711}""")

        val error = client.download("user-key", 4711).requireError()
        assertThat(error).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(server.takeRequestOrFail().getHeader("Authorization")).isNull()
    }

    @Test
    fun `login liefert Token`() = runBlocking {
        server.enqueue(jsonResponse("""{"token":"jwt-test","status":200}"""))
        assertThat(client.login("user-key", "user", "pass").requireSuccess()).isEqualTo("jwt-test")
        assertThat(server.takeRequestOrFail().body.readUtf8()).isEqualTo("""{"username":"user","password":"pass"}""")
    }
}
