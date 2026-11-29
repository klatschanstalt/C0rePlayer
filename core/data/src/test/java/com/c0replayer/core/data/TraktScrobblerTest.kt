package com.c0replayer.core.data

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.trakt.TraktMediaResolver
import com.c0replayer.core.data.trakt.TraktScrobbler
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.TraktTokens
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.PlaybackAction
import com.c0replayer.core.model.PlaybackEvent
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.trakt.TraktClient
import com.c0replayer.core.network.trakt.TraktMedia
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class TraktScrobblerTest {
    private val server = MockWebServer()
    private lateinit var db: C0reDatabase
    private val now = 1_000_000L

    private fun movie(imdb: String? = null, tmdb: Long? = null) = VodItem(
        id = 1, sourceId = 1, remoteId = "1", kind = ContentKind.MOVIE, title = "Film", imdbId = imdb, tmdbId = tmdb,
    )

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        server.start()
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    @Test
    fun resolver_requiresImdbOrTmdb() {
        assertThat(TraktMediaResolver.movie(movie())).isNull()
        assertThat((TraktMediaResolver.movie(movie(tmdb = 603)) as TraktMedia.Movie).ids.tmdb).isEqualTo(603L)
        val series = movie(imdb = "tt0944947").copy(kind = ContentKind.SERIES)
        val episode = Episode(id = 2, seriesId = 1, sourceId = 1, remoteId = "2", season = 1, episode = 3, title = "E", streamUrl = "u")
        val showEpisode = TraktMediaResolver.episode(episode, series) as TraktMedia.ShowEpisode
        assertThat(showEpisode.ids.imdb).isEqualTo("tt0944947")
        assertThat(showEpisode.season to showEpisode.number).isEqualTo(1 to 3)
        assertThat(TraktMediaResolver.episode(episode.copy(tmdbId = 77), series)).isInstanceOf(TraktMedia.Episode::class.java)
        assertThat(TraktMediaResolver.episode(episode, null)).isNull()
    }

    @Test
    fun scrobbler_sendsStartForMovieWithTmdbAndSkipsWithoutIds() = runTest {
        val sourceId = db.sourceDao().insert(
            SourceEntity(name = "S", type = SourceType.XTREAM, url = "https://example.invalid", username = null, epgUrl = null,
                userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0, lastSyncedAt = null, createdAt = 0),
        )
        val withIds = movie(tmdb = 603).copy(id = StableId.of("a"), sourceId = sourceId)
        val withoutIds = movie().copy(id = StableId.of("b"), sourceId = sourceId)
        db.vodDao().upsertAll(listOf(withIds.asEntity(1), withoutIds.asEntity(1)))

        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        secure.setTraktClient("client-id", "client-secret")
        secure.setTraktTokens(TraktTokens("access", "refresh", expiresAtMs = now + 86_400_000))
        val client = TraktClient(OkHttpClient(), C0reNetworkJson.default, Dispatchers.IO, Clock { now }, server.url("/").toString())
        val scrobbler = TraktScrobbler(secure, client, db.vodDao(), Clock { now })

        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":1,"action":"start","progress":12.5}"""))
        scrobbler.onPlaybackEvent(PlaybackEvent(ProgressType.MOVIE, withIds.id, PlaybackAction.START, 12.5))
        val request = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertThat(request.path).isEqualTo("/scrobble/start")
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer access")
        val body = request.body.readUtf8()
        assertThat(body).contains("\"tmdb\":603")
        assertThat(body).contains("\"progress\":12.5")

        // Gleiches Ereignis erneut → kein zweiter Request; Inhalt ohne IDs → ebenfalls kein Request.
        scrobbler.onPlaybackEvent(PlaybackEvent(ProgressType.MOVIE, withIds.id, PlaybackAction.START, 13.0))
        scrobbler.onPlaybackEvent(PlaybackEvent(ProgressType.MOVIE, withoutIds.id, PlaybackAction.START, 1.0))
        scrobbler.onPlaybackEvent(PlaybackEvent(ProgressType.LIVE, 5, PlaybackAction.START, 0.0))
        assertThat(server.requestCount).isEqualTo(1)
    }

    @Test
    fun scrobbler_doesNothingWhenNotConnected() = runTest {
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val client = TraktClient(OkHttpClient(), C0reNetworkJson.default, Dispatchers.IO, Clock { now }, server.url("/").toString())
        TraktScrobbler(secure, client, db.vodDao(), Clock { now })
            .onPlaybackEvent(PlaybackEvent(ProgressType.MOVIE, 1, PlaybackAction.STOP, 90.0))
        assertThat(server.requestCount).isEqualTo(0)
    }
}
