package com.c0replayer.core.network.plex

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.http.HttpEngine
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.network.http.ServerUrls
import com.c0replayer.core.network.http.safeNetworkCall
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Client für die lokale Plex-Media-Server-API (JSON). */
class PlexClient internal constructor(
    private val engine: HttpEngine,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(HttpEngine(okHttpClient, json), ioDispatcher)

    suspend fun getLibrarySections(server: PlexServer): AppResult<List<PlexDirectory>> = safeNetworkCall(ioDispatcher) {
        get(server, PlexUrls.api(server, "library", "sections").build()).directories
    }

    /** Filme bzw. Serien einer Sektion, optional seitenweise über `X-Plex-Container-Start/Size`. */
    suspend fun getSectionItems(
        server: PlexServer,
        sectionKey: String,
        start: Int? = null,
        size: Int? = null,
    ): AppResult<PlexPage> = safeNetworkCall(ioDispatcher) {
        val url = PlexUrls.api(server, "library", "sections", sectionKey, "all").apply {
            addQueryParameter("includeGuids", "1")
            if (start != null) addQueryParameter("X-Plex-Container-Start", start.toString())
            if (size != null) addQueryParameter("X-Plex-Container-Size", size.toString())
        }.build()
        val container = get(server, url)
        PlexPage(container.metadata, container.totalSize ?: container.size)
    }

    /** Kinder eines Eintrags: Serie → Staffeln, Staffel → Episoden. */
    suspend fun getChildren(server: PlexServer, ratingKey: String): AppResult<List<PlexMetadata>> =
        safeNetworkCall(ioDispatcher) {
            get(server, PlexUrls.api(server, "library", "metadata", ratingKey, "children").build()).metadata
        }

    /** Alle Episoden einer Serie über sämtliche Staffeln hinweg. */
    suspend fun getAllEpisodes(server: PlexServer, showRatingKey: String): AppResult<List<PlexMetadata>> =
        safeNetworkCall(ioDispatcher) {
            get(server, PlexUrls.api(server, "library", "metadata", showRatingKey, "allLeaves").addQueryParameter("includeGuids", "1").build()).metadata
        }

    private suspend fun get(server: PlexServer, url: HttpUrl): PlexMediaContainer =
        engine.getJson(url, PlexEnvelope.serializer(), PlexUrls.headers(server)).container
}

/** URL- und Header-Bausteine für Plex. */
object PlexUrls {
    const val PRODUCT = "C0rePlayer"
    const val VERSION = "1.0"

    fun headers(server: PlexServer): Headers = Headers.Builder()
        .add("Accept", "application/json")
        .add("X-Plex-Token", server.token)
        .add("X-Plex-Client-Identifier", server.clientIdentifier)
        .add("X-Plex-Product", PRODUCT)
        .add("X-Plex-Version", VERSION)
        .add("X-Plex-Platform", "Android")
        .build()

    internal fun api(server: PlexServer, vararg segments: String): HttpUrl.Builder =
        ServerUrls.build(ServerUrls.normalize(server.baseUrl), *segments)

    /** Credential-freie Platzhalter-URL für den Part-Key (Speicherung in Room); Token ergänzt der `StreamUrlResolver`. */
    fun storedStreamUrl(sourceId: Long, partKey: String): String =
        if (partKey.startsWith("http://") || partKey.startsWith("https://")) SourceUrls.stripCredentialParams(partKey)
        else SourceUrls.path(sourceId, partKey)

    /** Credential-freie Bild-URL (Platzhalter) bzw. absolute URL ohne Token; `null` bei leerem [path]. */
    fun storedImageUrl(sourceId: Long, path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return SourceUrls.stripCredentialParams(path)
        return SourceUrls.path(sourceId, path)
    }

    /** Direkte Stream-URL über den Part-Key, z. B. `/library/parts/123/1600000000/file.mkv`. */
    fun streamUrlFromPartKey(server: PlexServer, partKey: String): String = withToken(server, partKey)

    /** Stream-URL über die Part-ID: `/library/parts/{part}/file?X-Plex-Token=...`. */
    fun streamUrl(server: PlexServer, partId: String): String =
        api(server, "library", "parts", partId, "file")
            .addQueryParameter("X-Plex-Token", server.token)
            .build()
            .toString()

    /**
     * Bild-URL inkl. Token. Mit [width]/[height] wird der Plex-Transcoder genutzt (spart Bandbreite).
     * @return `null`, wenn [path] leer ist.
     */
    fun imageUrl(server: PlexServer, path: String?, width: Int? = null, height: Int? = null): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        if (width == null || height == null) return withToken(server, path)
        return api(server, "photo", ":", "transcode")
            .addQueryParameter("width", width.toString())
            .addQueryParameter("height", height.toString())
            .addQueryParameter("minSize", "1")
            .addQueryParameter("url", path)
            .addQueryParameter("X-Plex-Token", server.token)
            .build()
            .toString()
    }

    private fun withToken(server: PlexServer, path: String): String {
        val base = ServerUrls.normalize(server.baseUrl)
        val absolute = (base + "/" + path.trimStart('/')).toHttpUrl()
        return absolute.newBuilder().addQueryParameter("X-Plex-Token", server.token).build().toString()
    }
}
