package com.c0replayer.core.network.opensubtitles

import com.c0replayer.core.network.json.FlexibleBooleanSerializer
import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import com.c0replayer.core.network.json.FlexibleStringSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.QueryMap

/** Retrofit-Definition der OpenSubtitles.com REST API v1. */
internal interface OpenSubtitlesApi {
    @GET("subtitles")
    suspend fun search(
        @Header("Api-Key") apiKey: String,
        @QueryMap query: Map<String, String>,
    ): Response<OsSearchResponse>

    @POST("login")
    suspend fun login(
        @Header("Api-Key") apiKey: String,
        @Body body: OsLoginRequest,
    ): Response<OsLoginResponse>

    @POST("download")
    suspend fun download(
        @Header("Api-Key") apiKey: String,
        @Header("Authorization") authorization: String?,
        @Body body: OsDownloadRequest,
    ): Response<OsDownloadResponse>
}

@Serializable
internal data class OsSearchResponse(
    @Serializable(FlexibleIntSerializer::class) @SerialName("total_count") val totalCount: Int? = null,
    val data: List<OsSubtitle> = emptyList(),
)

@Serializable
internal data class OsSubtitle(
    val id: String? = null,
    val attributes: OsAttributes? = null,
)

@Serializable
internal data class OsAttributes(
    val language: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("download_count") val downloadCount: Int? = null,
    @Serializable(FlexibleBooleanSerializer::class) @SerialName("hearing_impaired") val hearingImpaired: Boolean? = null,
    @Serializable(FlexibleDoubleSerializer::class) val fps: Double? = null,
    @Serializable(FlexibleBooleanSerializer::class) @SerialName("from_trusted") val fromTrusted: Boolean? = null,
    @Serializable(FlexibleStringSerializer::class) val release: String? = null,
    val files: List<OsFile> = emptyList(),
)

@Serializable
internal data class OsFile(
    @Serializable(FlexibleLongSerializer::class) @SerialName("file_id") val fileId: Long? = null,
    @SerialName("file_name") val fileName: String? = null,
)

@Serializable
internal data class OsLoginRequest(val username: String, val password: String)

@Serializable
internal data class OsLoginResponse(val token: String? = null)

@Serializable
internal data class OsDownloadRequest(@SerialName("file_id") val fileId: Long)

@Serializable
internal data class OsDownloadResponse(
    val link: String? = null,
    @SerialName("file_name") val fileName: String? = null,
    @Serializable(FlexibleIntSerializer::class) val requests: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val remaining: Int? = null,
    @SerialName("reset_time_utc") val resetTimeUtc: String? = null,
)

/** Vereinfachtes Suchergebnis für die Untertitel-Auswahl im Player. */
data class SubtitleResult(
    val fileId: Long,
    val language: String,
    val release: String,
    val downloadCount: Int,
    val hearingImpaired: Boolean,
    val fps: Double?,
    val fromTrusted: Boolean,
    val fileName: String? = null,
)

/** Temporärer Download-Link einer Untertiteldatei und das verbleibende Tageskontingent. */
data class SubtitleDownload(
    val link: String,
    val fileName: String?,
    val remaining: Int?,
    val resetTimeUtc: String?,
)
