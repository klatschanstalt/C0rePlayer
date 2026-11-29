package com.c0replayer.core.network.trakt

import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Vom Benutzer registrierte Trakt-App (Client-ID/Secret werden in den Einstellungen eingegeben). */
data class TraktAppCredentials(
    val clientId: String,
    val clientSecret: String,
) {
    override fun toString(): String = "TraktAppCredentials(***)"
}

/** Ergebnis von `oauth/device/code`: Code, den der Benutzer unter [verificationUrl] eingibt. */
data class TraktDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val expiresInSec: Long,
    val intervalSec: Long,
) {
    override fun toString(): String = "TraktDeviceCode(userCode=$userCode, verificationUrl=$verificationUrl, ***)"
}

/** OAuth-Token mit absolutem Ablaufzeitpunkt. */
data class TraktToken(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val scope: String? = null,
) {
    fun isExpired(nowMs: Long, skewMs: Long = 60_000L): Boolean = nowMs + skewMs >= expiresAtMs

    override fun toString(): String = "TraktToken(expiresAtMs=$expiresAtMs, ***)"
}

/** Zustände beim Pollen von `oauth/device/token`. */
sealed interface TraktDevicePollResult {
    data class Authorized(val token: TraktToken) : TraktDevicePollResult

    /** 400: Benutzer hat den Code noch nicht bestätigt – weiter pollen. */
    data object Pending : TraktDevicePollResult

    /** 429: zu schnell gepollt – Intervall erhöhen. */
    data object SlowDown : TraktDevicePollResult

    /** 404: ungültiger Device-Code. */
    data object InvalidCode : TraktDevicePollResult

    /** 409: Code wurde bereits verwendet. */
    data object AlreadyUsed : TraktDevicePollResult

    /** 410: Code abgelaufen – neuen Code anfordern. */
    data object Expired : TraktDevicePollResult

    /** 418: Benutzer hat die Autorisierung abgelehnt. */
    data object Denied : TraktDevicePollResult
}

enum class TraktScrobbleAction(val path: String) { START("start"), PAUSE("pause"), STOP("stop") }

@Serializable
data class TraktIds(
    val trakt: Long? = null,
    val imdb: String? = null,
    val tmdb: Long? = null,
    val tvdb: Long? = null,
) {
    val isEmpty: Boolean get() = trakt == null && imdb.isNullOrBlank() && tmdb == null && tvdb == null
}

/** Ziel eines Scrobbles bzw. History-Eintrags. */
sealed interface TraktMedia {
    val ids: TraktIds

    data class Movie(override val ids: TraktIds) : TraktMedia
    data class Episode(override val ids: TraktIds) : TraktMedia

    /** Episode über die IDs der Serie + Staffel/Folge (wenn die Episode selbst keine IDs hat). */
    data class ShowEpisode(override val ids: TraktIds, val season: Int, val number: Int) : TraktMedia
}

data class TraktScrobbleResult(
    val id: Long?,
    val action: String?,
    val progress: Double?,
)

data class TraktHistoryResult(
    val addedMovies: Int,
    val addedEpisodes: Int,
    val notFoundMovies: Int,
    val notFoundEpisodes: Int,
)

// --- DTOs ----------------------------------------------------------------------------------------------------------

@Serializable
internal data class TraktDeviceCodeRequest(@SerialName("client_id") val clientId: String)

@Serializable
internal data class TraktDeviceCodeDto(
    @SerialName("device_code") val deviceCode: String? = null,
    @SerialName("user_code") val userCode: String? = null,
    @SerialName("verification_url") val verificationUrl: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("expires_in") val expiresIn: Long? = null,
    @Serializable(FlexibleLongSerializer::class) val interval: Long? = null,
)

@Serializable
internal data class TraktDeviceTokenRequest(
    val code: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String,
)

@Serializable
internal data class TraktRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String,
    @SerialName("redirect_uri") val redirectUri: String,
    @SerialName("grant_type") val grantType: String,
)

@Serializable
internal data class TraktTokenDto(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("expires_in") val expiresIn: Long? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("created_at") val createdAt: Long? = null,
    val scope: String? = null,
)

@Serializable
internal data class TraktIdsWrapper(val ids: TraktIds)

@Serializable
internal data class TraktScrobbleRequest(
    val movie: TraktIdsWrapper? = null,
    val show: TraktIdsWrapper? = null,
    val episode: TraktEpisodeRef? = null,
    val progress: Double,
)

@Serializable
internal data class TraktEpisodeRef(
    val ids: TraktIds? = null,
    val season: Int? = null,
    val number: Int? = null,
)

@Serializable
internal data class TraktScrobbleResponse(
    @Serializable(FlexibleLongSerializer::class) val id: Long? = null,
    val action: String? = null,
    @Serializable(FlexibleDoubleSerializer::class) val progress: Double? = null,
)

@Serializable
internal data class TraktHistoryItem(
    val ids: TraktIds,
    @SerialName("watched_at") val watchedAt: String? = null,
)

@Serializable
internal data class TraktHistoryRequest(
    val movies: List<TraktHistoryItem>,
    val episodes: List<TraktHistoryItem>,
)

@Serializable
internal data class TraktHistoryResponse(
    val added: TraktCounts? = null,
    @SerialName("not_found") val notFound: TraktNotFound? = null,
)

@Serializable
internal data class TraktCounts(
    @Serializable(FlexibleIntSerializer::class) val movies: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val episodes: Int? = null,
)

@Serializable
internal data class TraktNotFound(
    val movies: List<TraktIdsWrapper> = emptyList(),
    val episodes: List<TraktIdsWrapper> = emptyList(),
)
