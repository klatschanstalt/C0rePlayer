package com.c0replayer.core.network.opensubtitles

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.network.di.NetworkJson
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
 * Client für die OpenSubtitles.com REST API v1.
 *
 * Der API-Key wird vom Benutzer in den Einstellungen hinterlegt und je Aufruf übergeben; ohne Key wird
 * kein Request ausgeführt ([AppError.Validation]).
 */
class OpenSubtitlesClient(
    okHttpClient: OkHttpClient,
    json: Json,
    private val ioDispatcher: CoroutineDispatcher,
    baseUrl: String,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(okHttpClient, json, ioDispatcher, DEFAULT_BASE_URL)

    private val api: OpenSubtitlesApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
        .client(
            com.c0replayer.core.network.http.ApiHttpClient.derive(okHttpClient).newBuilder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val builder = request.newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                    if (request.body == null) builder.header("Content-Type", "application/json")
                    chain.proceed(builder.build())
                }
                .build(),
        )
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(OpenSubtitlesApi::class.java)

    /**
     * Sucht Untertitel. Mindestens eines von [query], [imdbId] oder [tmdbId] ist erforderlich.
     * @param languages ISO-639-1-Codes, z. B. `["de", "en"]`.
     */
    suspend fun search(
        apiKey: String?,
        query: String? = null,
        imdbId: String? = null,
        tmdbId: Long? = null,
        languages: List<String> = emptyList(),
        season: Int? = null,
        episode: Int? = null,
    ): AppResult<List<SubtitleResult>> {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) return missingKey()
        val imdbNumeric = imdbId?.trim()?.removePrefix("tt")?.toLongOrNull()
        if (query.isNullOrBlank() && imdbNumeric == null && tmdbId == null) {
            return AppResult.Error(AppError.Validation("Suchbegriff, IMDb- oder TMDB-ID erforderlich"))
        }
        // Alphabetisch sortierte, kleingeschriebene Parameter vermeiden Redirects der API.
        val params = sortedMapOf<String, String>().apply {
            query?.trim()?.takeIf { it.isNotEmpty() }?.let { put("query", it.lowercase()) }
            imdbNumeric?.let { put("imdb_id", it.toString()) }
            tmdbId?.let { put("tmdb_id", it.toString()) }
            languages.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().sorted()
                .takeIf { it.isNotEmpty() }?.let { put("languages", it.joinToString(",")) }
            season?.let { put("season_number", it.toString()) }
            episode?.let { put("episode_number", it.toString()) }
        }
        return safeNetworkCall(ioDispatcher) {
            api.search(key, params).bodyOrThrow().data.mapNotNull { it.toResult() }
        }
    }

    /** Optionaler Login; erhöht das Download-Kontingent. Liefert den Bearer-Token. */
    suspend fun login(apiKey: String?, username: String, password: String): AppResult<String> {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) return missingKey()
        return safeNetworkCall(ioDispatcher) {
            api.login(key, OsLoginRequest(username, password)).bodyOrThrow().token
                ?.takeIf { it.isNotBlank() } ?: fail(AppError.Unauthorized())
        }
    }

    /** Fordert einen temporären Download-Link für [fileId] an; [token] ist optional. */
    suspend fun download(apiKey: String?, fileId: Long, token: String? = null): AppResult<SubtitleDownload> {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) return missingKey()
        return safeNetworkCall(ioDispatcher) {
            val auth = token?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            val body = api.download(key, auth, OsDownloadRequest(fileId)).bodyOrThrow()
            val link = body.link?.takeIf { it.isNotBlank() } ?: fail(AppError.Parse("Kein Download-Link erhalten"))
            SubtitleDownload(link, body.fileName, body.remaining, body.resetTimeUtc)
        }
    }

    private fun missingKey(): AppResult<Nothing> =
        AppResult.Error(AppError.Validation("Kein OpenSubtitles-API-Key hinterlegt"))

    private fun OsSubtitle.toResult(): SubtitleResult? {
        val attrs = attributes ?: return null
        val file = attrs.files.firstOrNull { it.fileId != null } ?: return null
        return SubtitleResult(
            fileId = file.fileId ?: return null,
            language = attrs.language.orEmpty(),
            release = attrs.release ?: file.fileName.orEmpty(),
            downloadCount = attrs.downloadCount ?: 0,
            hearingImpaired = attrs.hearingImpaired ?: false,
            fps = attrs.fps?.takeIf { it > 0 },
            fromTrusted = attrs.fromTrusted ?: false,
            fileName = file.fileName,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.opensubtitles.com/api/v1/"
        const val USER_AGENT = "C0rePlayer v1.0"
    }
}
