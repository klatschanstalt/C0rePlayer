package com.c0replayer.core.network.trakt

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

/** Retrofit-Definition der benötigten Trakt.tv-Endpunkte (API-Version 2). */
internal interface TraktApi {
    @Headers("trakt-api-version: 2")
    @POST("oauth/device/code")
    suspend fun deviceCode(
        @Header("trakt-api-key") clientId: String,
        @Body body: TraktDeviceCodeRequest,
    ): Response<TraktDeviceCodeDto>

    @Headers("trakt-api-version: 2")
    @POST("oauth/device/token")
    suspend fun deviceToken(
        @Header("trakt-api-key") clientId: String,
        @Body body: TraktDeviceTokenRequest,
    ): Response<TraktTokenDto>

    @Headers("trakt-api-version: 2")
    @POST("oauth/token")
    suspend fun refreshToken(
        @Header("trakt-api-key") clientId: String,
        @Body body: TraktRefreshRequest,
    ): Response<TraktTokenDto>

    @Headers("trakt-api-version: 2")
    @POST("scrobble/{action}")
    suspend fun scrobble(
        @Header("trakt-api-key") clientId: String,
        @Header("Authorization") authorization: String,
        @Path("action") action: String,
        @Body body: TraktScrobbleRequest,
    ): Response<TraktScrobbleResponse>

    @Headers("trakt-api-version: 2")
    @POST("sync/history")
    suspend fun addToHistory(
        @Header("trakt-api-key") clientId: String,
        @Header("Authorization") authorization: String,
        @Body body: TraktHistoryRequest,
    ): Response<TraktHistoryResponse>
}
