package com.c0replayer.core.network.trakt

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.http.NetworkErrorMapper
import com.c0replayer.core.network.http.bodyOrThrow
import com.c0replayer.core.network.http.fail
import com.c0replayer.core.network.http.safeNetworkCall
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Client für Trakt.tv mit Device-OAuth-Flow (ohne Redirect, ideal für Mobilgeräte), Scrobbling und History-Sync.
 * Client-ID/Secret und Tokens stammen vom Benutzer und werden als Parameter übergeben.
 */
class TraktClient(
    okHttpClient: OkHttpClient,
    json: Json,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    baseUrl: String,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
        clock: Clock,
    ) : this(okHttpClient, json, ioDispatcher, clock, DEFAULT_BASE_URL)

    private val api: TraktApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
        .client(com.c0replayer.core.network.http.ApiHttpClient.derive(okHttpClient))
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(TraktApi::class.java)

    /** Schritt 1: Device-Code anfordern; der Benutzer bestätigt [TraktDeviceCode.userCode] im Browser. */
    suspend fun requestDeviceCode(clientId: String): AppResult<TraktDeviceCode> {
        if (clientId.isBlank()) return missingClientId()
        return safeNetworkCall(ioDispatcher) {
            val dto = api.deviceCode(clientId, TraktDeviceCodeRequest(clientId)).bodyOrThrow()
            TraktDeviceCode(
                deviceCode = dto.deviceCode ?: fail(AppError.Parse("Kein Device-Code erhalten")),
                userCode = dto.userCode ?: fail(AppError.Parse("Kein User-Code erhalten")),
                verificationUrl = dto.verificationUrl ?: DEFAULT_VERIFICATION_URL,
                expiresInSec = dto.expiresIn ?: 600L,
                intervalSec = dto.interval ?: 5L,
            )
        }
    }

    /** Schritt 2: Im Intervall pollen, bis [TraktDevicePollResult.Authorized] oder ein Endzustand vorliegt. */
    suspend fun pollDeviceToken(
        clientId: String,
        clientSecret: String,
        deviceCode: String,
    ): AppResult<TraktDevicePollResult> {
        if (clientId.isBlank()) return missingClientId()
        return safeNetworkCall(ioDispatcher) {
            val response = api.deviceToken(clientId, TraktDeviceTokenRequest(deviceCode, clientId, clientSecret))
            when (response.code()) {
                in 200..299 -> TraktDevicePollResult.Authorized(response.bodyOrThrow().toToken())
                else -> {
                    response.errorBody()?.close()
                    when (response.code()) {
                        400 -> TraktDevicePollResult.Pending
                        429 -> TraktDevicePollResult.SlowDown
                        404 -> TraktDevicePollResult.InvalidCode
                        409 -> TraktDevicePollResult.AlreadyUsed
                        410 -> TraktDevicePollResult.Expired
                        418 -> TraktDevicePollResult.Denied
                        else -> fail(NetworkErrorMapper.fromHttpCode(response.code()))
                    }
                }
            }
        }
    }

    suspend fun refreshToken(credentials: TraktAppCredentials, refreshToken: String): AppResult<TraktToken> {
        if (credentials.clientId.isBlank()) return missingClientId()
        return safeNetworkCall(ioDispatcher) {
            val request = TraktRefreshRequest(
                refreshToken = refreshToken,
                clientId = credentials.clientId,
                clientSecret = credentials.clientSecret,
                redirectUri = OOB_REDIRECT_URI,
                grantType = "refresh_token",
            )
            api.refreshToken(credentials.clientId, request).bodyOrThrow().toToken()
        }
    }

    /** Scrobbelt Start/Pause/Stop; [progressPercent] wird auf 0–100 begrenzt. */
    suspend fun scrobble(
        clientId: String,
        accessToken: String,
        action: TraktScrobbleAction,
        media: TraktMedia,
        progressPercent: Double,
    ): AppResult<TraktScrobbleResult> {
        if (clientId.isBlank()) return missingClientId()
        if (media.ids.isEmpty) return AppResult.Error(AppError.Validation("Keine Trakt-/IMDb-/TMDB-/TVDB-ID angegeben"))
        return safeNetworkCall(ioDispatcher) {
            val progress = progressPercent.coerceIn(0.0, 100.0)
            val body = when (media) {
                is TraktMedia.Movie -> TraktScrobbleRequest(movie = TraktIdsWrapper(media.ids), progress = progress)
                is TraktMedia.Episode -> TraktScrobbleRequest(episode = TraktEpisodeRef(ids = media.ids), progress = progress)
                is TraktMedia.ShowEpisode -> TraktScrobbleRequest(
                    show = TraktIdsWrapper(media.ids),
                    episode = TraktEpisodeRef(season = media.season, number = media.number),
                    progress = progress,
                )
            }
            val dto = api.scrobble(clientId, bearer(accessToken), action.path, body).bodyOrThrow()
            TraktScrobbleResult(dto.id, dto.action, dto.progress)
        }
    }

    /** Markiert Filme/Episoden als gesehen; [watchedAtIso] optional (ISO-8601, UTC). */
    suspend fun addToHistory(
        clientId: String,
        accessToken: String,
        media: List<TraktMedia>,
        watchedAtIso: String? = null,
    ): AppResult<TraktHistoryResult> {
        if (clientId.isBlank()) return missingClientId()
        val valid = media.filterNot { it.ids.isEmpty }
        if (valid.isEmpty()) return AppResult.Error(AppError.Validation("Keine gültigen Einträge für die History"))
        return safeNetworkCall(ioDispatcher) {
            val body = TraktHistoryRequest(
                movies = valid.filterIsInstance<TraktMedia.Movie>().map { TraktHistoryItem(it.ids, watchedAtIso) },
                // Episoden ohne eigene IDs (ShowEpisode) lassen sich nicht über sync/history melden.
                episodes = valid.filterIsInstance<TraktMedia.Episode>().map { TraktHistoryItem(it.ids, watchedAtIso) },
            )
            val dto = api.addToHistory(clientId, bearer(accessToken), body).bodyOrThrow()
            TraktHistoryResult(
                addedMovies = dto.added?.movies ?: 0,
                addedEpisodes = dto.added?.episodes ?: 0,
                notFoundMovies = dto.notFound?.movies?.size ?: 0,
                notFoundEpisodes = dto.notFound?.episodes?.size ?: 0,
            )
        }
    }

    private fun TraktTokenDto.toToken(): TraktToken {
        val access = accessToken?.takeIf { it.isNotBlank() } ?: fail(AppError.Parse("Kein Access-Token erhalten"))
        val createdSec = createdAt ?: (clock.nowMs() / 1000)
        val expiresSec = expiresIn ?: DEFAULT_EXPIRES_IN_SEC
        return TraktToken(
            accessToken = access,
            refreshToken = refreshToken.orEmpty(),
            expiresAtMs = (createdSec + expiresSec) * 1000L,
            scope = scope,
        )
    }

    private fun bearer(token: String): String = "Bearer $token"

    private fun missingClientId(): AppResult<Nothing> =
        AppResult.Error(AppError.Validation("Keine Trakt-Client-ID hinterlegt"))

    companion object {
        const val DEFAULT_BASE_URL = "https://api.trakt.tv/"
        const val DEFAULT_VERIFICATION_URL = "https://trakt.tv/activate"
        private const val OOB_REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob"
        private const val DEFAULT_EXPIRES_IN_SEC = 90L * 24 * 3600
    }
}
