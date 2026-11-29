package com.c0replayer.core.network.xtream

import com.c0replayer.core.network.http.ServerUrls
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** URL-Bausteine für Xtream-Codes-Panels. Benutzername/Passwort werden korrekt URL-kodiert. */
object XtreamUrls {

    private val KNOWN_ENDPOINTS = setOf("player_api.php", "get.php", "xmltv.php", "panel_api.php")

    /** "panel.example.invalid:8080/" → "http://panel.example.invalid:8080"; entfernt bekannte Endpunkte am Ende. */
    fun normalizeBaseUrl(input: String): String = ServerUrls.normalize(input, KNOWN_ENDPOINTS)

    fun live(base: String, username: String, password: String, streamId: Any, ext: String = "ts"): String =
        streamUrl(base, "live", username, password, streamId, ext)

    fun movie(base: String, username: String, password: String, streamId: Any, ext: String = "mp4"): String =
        streamUrl(base, "movie", username, password, streamId, ext)

    fun series(base: String, username: String, password: String, episodeId: Any, ext: String = "mp4"): String =
        streamUrl(base, "series", username, password, episodeId, ext)

    fun xmltv(base: String, username: String, password: String): String =
        ServerUrls.build(normalizeBaseUrl(base), "xmltv.php")
            .addQueryParameter("username", username)
            .addQueryParameter("password", password)
            .build()
            .toString()

    /** `player_api.php` mit optionaler Aktion und Zusatzparametern. */
    fun playerApi(
        credentials: XtreamCredentials,
        action: String? = null,
        params: Map<String, String> = emptyMap(),
    ): HttpUrl {
        val builder = ServerUrls.build(normalizeBaseUrl(credentials.baseUrl), "player_api.php")
            .addQueryParameter("username", credentials.username)
            .addQueryParameter("password", credentials.password)
        if (action != null) builder.addQueryParameter("action", action)
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build()
    }

    private fun streamUrl(base: String, kind: String, username: String, password: String, id: Any, ext: String): String {
        val cleanExt = ext.trim().trimStart('.').ifEmpty { "ts" }
        return normalizeBaseUrl(base).toHttpUrl().newBuilder()
            .addPathSegment(kind)
            .addPathSegment(username)
            .addPathSegment(password)
            .addPathSegment("$id.$cleanExt")
            .build()
            .toString()
    }
}
