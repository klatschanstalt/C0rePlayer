package com.c0replayer.core.network.stremio

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.http.HttpEngine
import com.c0replayer.core.network.http.fail
import com.c0replayer.core.network.http.safeNetworkCall
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

/** Client für Stremio-Addons (Manifest, Kataloge, Metadaten, Streams). */
class StremioClient internal constructor(
    private val engine: HttpEngine,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(HttpEngine(okHttpClient, json), ioDispatcher)

    suspend fun getManifest(manifestUrl: String): AppResult<StremioManifest> = safeNetworkCall(ioDispatcher) {
        val url = StremioUrls.manifestUrl(manifestUrl).toHttpUrl()
        engine.getJson(url, StremioManifest.serializer(), ACCEPT_JSON)
    }

    /** Katalogeinträge; [skip] für Paging, [extra] für weitere Filter (z. B. `genre`). */
    suspend fun getCatalog(
        baseUrl: String,
        type: String,
        id: String,
        skip: Int? = null,
        extra: Map<String, String> = emptyMap(),
    ): AppResult<List<StremioMeta>> = safeNetworkCall(ioDispatcher) {
        val allExtra = buildMap {
            putAll(extra)
            if (skip != null && skip > 0) put("skip", skip.toString())
        }
        val url = StremioUrls.resource(baseUrl, "catalog", type, id, allExtra).toHttpUrl()
        engine.getJson(url, StremioCatalogResponse.serializer(), ACCEPT_JSON).metas
    }

    /** Detail-Metadaten inkl. `videos` (Episoden bei Serien). */
    suspend fun getMeta(baseUrl: String, type: String, id: String): AppResult<StremioMeta> = safeNetworkCall(ioDispatcher) {
        val url = StremioUrls.resource(baseUrl, "meta", type, id).toHttpUrl()
        engine.getJson(url, StremioMetaResponse.serializer(), ACCEPT_JSON).meta ?: fail(AppError.NotFound())
    }

    suspend fun getStreams(baseUrl: String, type: String, id: String): AppResult<List<StremioStream>> =
        safeNetworkCall(ioDispatcher) {
            val url = StremioUrls.resource(baseUrl, "stream", type, id).toHttpUrl()
            engine.getJson(url, StremioStreamResponse.serializer(), ACCEPT_JSON).streams
        }

    private companion object {
        val ACCEPT_JSON: Headers = Headers.headersOf("Accept", "application/json")
    }
}

/** URL-Bausteine nach dem Stremio-Addon-Protokoll. */
object StremioUrls {
    private const val MANIFEST = "manifest.json"

    /** `stremio://host/x/manifest.json` → `https://host/x`; Query/Fragment und abschließende Slashes entfallen. */
    fun baseUrlFromManifest(manifestUrl: String): String {
        var url = manifestUrl.trim()
        require(url.isNotEmpty()) { "Addon-URL fehlt" }
        if (url.startsWith("stremio://", ignoreCase = true)) url = "https://" + url.substring("stremio://".length)
        if (!url.contains("://")) url = "https://$url"
        url = url.substringBefore('#').substringBefore('?').trimEnd('/')
        if (url.endsWith("/$MANIFEST", ignoreCase = true)) url = url.dropLast(MANIFEST.length + 1)
        requireNotNull(url.toHttpUrlOrNull()) { "Ungültige Addon-URL" }
        return url.trimEnd('/')
    }

    fun manifestUrl(manifestOrBaseUrl: String): String = baseUrlFromManifest(manifestOrBaseUrl) + "/" + MANIFEST

    /** `{base}/{resource}/{type}/{id}[/{extra}].json`, Werte URL-kodiert. */
    fun resource(baseUrl: String, resource: String, type: String, id: String, extra: Map<String, String> = emptyMap()): String {
        val base = baseUrlFromManifest(baseUrl)
        val path = buildString {
            append('/').append(resource)
            append('/').append(encode(type))
            append('/').append(encode(id))
            if (extra.isNotEmpty()) {
                append('/')
                append(extra.entries.joinToString("&") { (key, value) -> "${encode(key)}=${encode(value)}" })
            }
            append(".json")
        }
        return base + path
    }

    /** Kodiert wie `encodeURIComponent`, lässt aber `:` (Stremio-IDs wie `tt123:1:2`) unverändert. */
    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20").replace("%3A", ":")
}
