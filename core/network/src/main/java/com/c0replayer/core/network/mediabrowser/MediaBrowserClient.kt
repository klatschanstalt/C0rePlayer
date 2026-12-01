package com.c0replayer.core.network.mediabrowser

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.http.HttpEngine
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.network.http.ServerUrls
import com.c0replayer.core.network.http.fail
import com.c0replayer.core.network.http.safeNetworkCall
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

/**
 * Gemeinsamer Client für Jellyfin und Emby (beide basieren auf der MediaBrowser-API).
 * Unterschiede (Auth-Header, einzelne Endpunkte) werden über [MediaBrowserFlavor] gesteuert.
 */
class MediaBrowserClient internal constructor(
    private val engine: HttpEngine,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(HttpEngine(okHttpClient, json), ioDispatcher)

    /** Meldet einen Benutzer an und liefert Token + User-ID als [MediaBrowserSession]. */
    suspend fun authenticateByName(
        flavor: MediaBrowserFlavor,
        serverUrl: String,
        username: String,
        password: String,
        deviceId: String,
    ): AppResult<MediaBrowserSession> = safeNetworkCall(ioDispatcher) {
        val base = ServerUrls.normalize(serverUrl)
        val url = ServerUrls.build(base, "Users", "AuthenticateByName").build()
        val body = engine.json.encodeToJsonElement(MbAuthRequest.serializer(), MbAuthRequest(username, password))
        val response = engine.postJson(
            url,
            body,
            MbAuthResponse.serializer(),
            MediaBrowserAuth.headers(flavor, deviceId, token = null),
        )
        val token = response.accessToken?.takeIf { it.isNotBlank() } ?: fail(AppError.Unauthorized())
        val userId = response.user?.id?.takeIf { it.isNotBlank() } ?: fail(AppError.Unauthorized())
        MediaBrowserSession(flavor, base, userId, token, deviceId)
    }

    /** Bibliotheken ("Views") des Benutzers. */
    suspend fun getViews(session: MediaBrowserSession): AppResult<List<MediaBrowserItem>> = safeNetworkCall(ioDispatcher) {
        val url = when (session.flavor) {
            MediaBrowserFlavor.JELLYFIN -> api(session, "UserViews").addQueryParameter("userId", session.userId)
            MediaBrowserFlavor.EMBY -> api(session, "Users", session.userId, "Views")
        }.build()
        get(session, url).items
    }

    /** Filme/Serien (rekursiv) unterhalb von [parentId], seitenweise. */
    suspend fun getItems(
        session: MediaBrowserSession,
        parentId: String? = null,
        includeItemTypes: Set<MediaBrowserItemType> = setOf(MediaBrowserItemType.MOVIE, MediaBrowserItemType.SERIES),
        startIndex: Int = 0,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<MediaBrowserPage> = safeNetworkCall(ioDispatcher) {
        val builder = when (session.flavor) {
            MediaBrowserFlavor.JELLYFIN -> api(session, "Items").addQueryParameter("userId", session.userId)
            MediaBrowserFlavor.EMBY -> api(session, "Users", session.userId, "Items")
        }
        if (parentId != null) builder.addQueryParameter("ParentId", parentId)
        val url = builder
            .addQueryParameter("IncludeItemTypes", includeItemTypes.joinToString(",") { it.apiName })
            .addQueryParameter("Recursive", "true")
            .addQueryParameter("SortBy", "SortName")
            .addQueryParameter("SortOrder", "Ascending")
            .addQueryParameter("Fields", ITEM_FIELDS)
            .addQueryParameter("StartIndex", startIndex.coerceAtLeast(0).toString())
            .addQueryParameter("Limit", limit.coerceIn(1, MAX_PAGE_SIZE).toString())
            .build()
        val response = get(session, url)
        MediaBrowserPage(
            items = response.items,
            totalRecordCount = response.totalRecordCount ?: (startIndex + response.items.size),
            startIndex = response.startIndex ?: startIndex,
        )
    }

    suspend fun getSeasons(session: MediaBrowserSession, seriesId: String): AppResult<List<MediaBrowserItem>> =
        safeNetworkCall(ioDispatcher) {
            val url = api(session, "Shows", seriesId, "Seasons")
                .addQueryParameter("userId", session.userId)
                .addQueryParameter("Fields", ITEM_FIELDS)
                .build()
            get(session, url).items
        }

    /** Episoden einer Serie, optional auf eine Staffel eingeschränkt. */
    suspend fun getEpisodes(
        session: MediaBrowserSession,
        seriesId: String,
        seasonId: String? = null,
    ): AppResult<List<MediaBrowserItem>> = safeNetworkCall(ioDispatcher) {
        val builder = api(session, "Shows", seriesId, "Episodes")
            .addQueryParameter("userId", session.userId)
            .addQueryParameter("Fields", ITEM_FIELDS)
        if (seasonId != null) builder.addQueryParameter("seasonId", seasonId)
        get(session, builder.build()).items
    }

    suspend fun getLiveTvChannels(
        session: MediaBrowserSession,
        startIndex: Int = 0,
        limit: Int = MAX_PAGE_SIZE,
    ): AppResult<MediaBrowserPage> = safeNetworkCall(ioDispatcher) {
        val url = api(session, "LiveTv", "Channels")
            .addQueryParameter("userId", session.userId)
            .addQueryParameter("StartIndex", startIndex.coerceAtLeast(0).toString())
            .addQueryParameter("Limit", limit.coerceIn(1, MAX_PAGE_SIZE).toString())
            .build()
        val response = get(session, url)
        MediaBrowserPage(response.items, response.totalRecordCount ?: response.items.size, response.startIndex ?: startIndex)
    }

    fun streamUrl(session: MediaBrowserSession, itemId: String): String = MediaBrowserUrls.stream(session, itemId)

    fun imageUrl(session: MediaBrowserSession, itemId: String, type: String = "Primary", tag: String? = null, maxWidth: Int? = null): String =
        MediaBrowserUrls.image(session, itemId, type, tag, maxWidth)

    private fun api(session: MediaBrowserSession, vararg segments: String): HttpUrl.Builder =
        ServerUrls.build(ServerUrls.normalize(session.serverUrl), *segments)

    private suspend fun get(session: MediaBrowserSession, url: HttpUrl): MbItemsResponse =
        engine.getJson(url, MbItemsResponse.serializer(), MediaBrowserAuth.headers(session))

    companion object {
        const val DEFAULT_PAGE_SIZE = 100
        const val MAX_PAGE_SIZE = 500
        private const val ITEM_FIELDS = "Overview,Genres,ProductionYear,DateCreated,CommunityRating,RunTimeTicks,ProviderIds"
    }
}

/** Aufbau der MediaBrowser-Autorisierungs-Header. */
object MediaBrowserAuth {
    const val CLIENT = "C0rePlayer"
    const val DEVICE = "Android"
    const val VERSION = "1.0"

    /** `MediaBrowser Client="C0rePlayer", Device="Android", DeviceId="...", Version="1.0"[, Token="..."]` */
    fun headerValue(deviceId: String, token: String?): String = buildString {
        append("MediaBrowser ")
        append("Client=\"").append(quote(CLIENT)).append("\", ")
        append("Device=\"").append(quote(DEVICE)).append("\", ")
        append("DeviceId=\"").append(quote(deviceId)).append("\", ")
        append("Version=\"").append(quote(VERSION)).append('"')
        if (!token.isNullOrBlank()) append(", Token=\"").append(quote(token)).append('"')
    }

    /** Jellyfin: `Authorization`; Emby: `X-Emby-Authorization` plus `X-Emby-Token`. */
    fun headers(flavor: MediaBrowserFlavor, deviceId: String, token: String?): Headers {
        val builder = Headers.Builder().add("Accept", "application/json")
        val value = headerValue(deviceId, token)
        when (flavor) {
            MediaBrowserFlavor.JELLYFIN -> builder.add("Authorization", value)
            MediaBrowserFlavor.EMBY -> {
                builder.add("X-Emby-Authorization", value)
                if (!token.isNullOrBlank()) builder.add("X-Emby-Token", token)
            }
        }
        return builder.build()
    }

    fun headers(session: MediaBrowserSession): Headers = headers(session.flavor, session.deviceId, session.accessToken)

    private fun quote(value: String): String = value.replace("\"", "").replace("\r", "").replace("\n", "")
}

/** URL-Bausteine für Streams und Bilder. */
object MediaBrowserUrls {

    /** Direkt-Stream ohne Transcoding: `/Videos/{id}/stream?static=true&api_key=...`. */
    fun stream(session: MediaBrowserSession, itemId: String): String =
        ServerUrls.build(ServerUrls.normalize(session.serverUrl), "Videos", itemId, "stream")
            .addQueryParameter("static", "true")
            .addQueryParameter("api_key", session.accessToken)
            .build()
            .toString()

    /** Credential-freie Platzhalter-URL des Direkt-Streams (Speicherung in Room); `api_key` ergänzt der `StreamUrlResolver`. */
    fun storedStream(sourceId: Long, itemId: String): String =
        SourceUrls.path(sourceId, "Videos/" + java.net.URLEncoder.encode(itemId, "UTF-8") + "/stream?static=true")

    /** Bild-URL (`Primary`, `Backdrop`, `Thumb`, `Logo`); Bilder sind ohne Token abrufbar. */
    fun image(session: MediaBrowserSession, itemId: String, type: String = "Primary", tag: String? = null, maxWidth: Int? = null): String {
        val builder = ServerUrls.build(ServerUrls.normalize(session.serverUrl), "Items", itemId, "Images", type)
        if (tag != null) builder.addQueryParameter("tag", tag)
        if (maxWidth != null) builder.addQueryParameter("maxWidth", maxWidth.toString())
        return builder.build().toString()
    }
}
