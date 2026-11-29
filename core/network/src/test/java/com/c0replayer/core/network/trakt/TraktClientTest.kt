package com.c0replayer.core.network.trakt

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.time.Clock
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

class TraktClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: TraktClient

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = TraktClient(TestSupport.okHttp, TestSupport.json, TestSupport.io, Clock { 1_000_000L }, server.baseUrl())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `device code wird angefordert`() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"device_code":"dev-code","user_code":"ABCD1234","verification_url":"https://trakt.tv/activate",
                   "expires_in":600,"interval":5}""",
            ),
        )
        val code = client.requestDeviceCode("client-id").requireSuccess()
        assertThat(code.userCode).isEqualTo("ABCD1234")
        assertThat(code.intervalSec).isEqualTo(5)
        assertThat(code.toString()).doesNotContain("dev-code")

        val request = server.takeRequestOrFail()
        assertThat(request.path).isEqualTo("/oauth/device/code")
        assertThat(request.getHeader("trakt-api-version")).isEqualTo("2")
        assertThat(request.getHeader("trakt-api-key")).isEqualTo("client-id")
        assertThat(request.getHeader("Content-Type")).startsWith("application/json")
        assertThat(request.body.readUtf8()).isEqualTo("""{"client_id":"client-id"}""")
    }

    @Test
    fun `device token polling pending dann success`() = runBlocking {
        server.enqueue(jsonResponse("", code = 400))
        server.enqueue(
            jsonResponse(
                """{"access_token":"acc","token_type":"bearer","expires_in":7776000,"refresh_token":"ref",
                   "scope":"public","created_at":1700000000}""",
            ),
        )
        val pending = client.pollDeviceToken("client-id", "client-secret", "dev-code").requireSuccess()
        assertThat(pending).isEqualTo(TraktDevicePollResult.Pending)
        assertThat(server.takeRequestOrFail().body.readUtf8())
            .isEqualTo("""{"code":"dev-code","client_id":"client-id","client_secret":"client-secret"}""")

        val authorized = client.pollDeviceToken("client-id", "client-secret", "dev-code").requireSuccess()
        assertThat(authorized).isInstanceOf(TraktDevicePollResult.Authorized::class.java)
        val token = (authorized as TraktDevicePollResult.Authorized).token
        assertThat(token.accessToken).isEqualTo("acc")
        assertThat(token.refreshToken).isEqualTo("ref")
        assertThat(token.expiresAtMs).isEqualTo((1_700_000_000L + 7_776_000L) * 1000L)
        assertThat(token.isExpired(nowMs = 1_700_000_000_000L)).isFalse()
        assertThat(token.toString()).doesNotContain("acc")
    }

    @Test
    fun `device token endzustaende`() = runBlocking {
        val expected = mapOf(
            429 to TraktDevicePollResult.SlowDown,
            404 to TraktDevicePollResult.InvalidCode,
            409 to TraktDevicePollResult.AlreadyUsed,
            410 to TraktDevicePollResult.Expired,
            418 to TraktDevicePollResult.Denied,
        )
        for ((code, result) in expected) {
            server.enqueue(jsonResponse("", code = code))
            assertThat(client.pollDeviceToken("client-id", "s", "d").requireSuccess()).isEqualTo(result)
        }
        server.enqueue(jsonResponse("", code = 500))
        val error = client.pollDeviceToken("client-id", "s", "d").requireError()
        assertThat((error as AppError.Http).code).isEqualTo(500)
    }

    @Test
    fun `refresh token sendet grant_type`() = runBlocking {
        server.enqueue(jsonResponse("""{"access_token":"new","refresh_token":"ref2","expires_in":100}"""))
        val token = client.refreshToken(TraktAppCredentials("client-id", "client-secret"), "ref").requireSuccess()
        assertThat(token.expiresAtMs).isEqualTo((1_000L + 100L) * 1000L)
        val body = server.takeRequestOrFail().body.readUtf8()
        assertThat(body).contains("\"grant_type\":\"refresh_token\"")
        assertThat(body).contains("\"refresh_token\":\"ref\"")
    }

    @Test
    fun `scrobble sendet Bearer und episode ids`() = runBlocking {
        server.enqueue(jsonResponse("""{"id":42,"action":"start","progress":12.5}""", code = 201))
        val result = client.scrobble(
            clientId = "client-id",
            accessToken = "acc",
            action = TraktScrobbleAction.START,
            media = TraktMedia.Episode(TraktIds(tvdb = 123L)),
            progressPercent = 12.5,
        ).requireSuccess()
        assertThat(result).isEqualTo(TraktScrobbleResult(42, "start", 12.5))

        val request = server.takeRequestOrFail()
        assertThat(request.path).isEqualTo("/scrobble/start")
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer acc")
        assertThat(request.body.readUtf8()).isEqualTo("""{"episode":{"ids":{"tvdb":123}},"progress":12.5}""")
    }

    @Test
    fun `history und 401-Mapping`() = runBlocking {
        server.enqueue(jsonResponse("""{"added":{"movies":1,"episodes":0},"not_found":{"movies":[],"episodes":[]}}""", code = 201))
        server.enqueue(jsonResponse("", code = 401))
        val media = listOf(TraktMedia.Movie(TraktIds(imdb = "tt0000001", tmdb = 5L)))

        val result = client.addToHistory("client-id", "acc", media).requireSuccess()
        assertThat(result.addedMovies).isEqualTo(1)
        assertThat(server.takeRequestOrFail().body.readUtf8())
            .isEqualTo("""{"movies":[{"ids":{"imdb":"tt0000001","tmdb":5}}],"episodes":[]}""")

        assertThat(client.addToHistory("client-id", "acc", media).requireError()).isInstanceOf(AppError.Unauthorized::class.java)
    }

    @Test
    fun `ohne Client-ID kein Request`() = runBlocking {
        assertThat(client.requestDeviceCode(" ").requireError()).isInstanceOf(AppError.Validation::class.java)
        assertThat(server.requestCount).isEqualTo(0)
    }
}
