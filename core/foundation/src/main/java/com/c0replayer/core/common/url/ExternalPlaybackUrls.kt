package com.c0replayer.core.common.url

/**
 * Gemeinsame Regeln für die Übergabe einer Stream-URL an einen externen Player (Android und Desktop).
 * Reine Kotlin-Funktionen ohne Plattform-Abhängigkeit (JVM-testbar). Nichts hier loggt oder speichert URLs.
 */
object ExternalPlaybackUrls {
    /** Schemata, die an externe Player übergeben werden dürfen. */
    val ALLOWED_SCHEMES: Set<String> = setOf("http", "https", "rtsp", "rtmp", "udp", "rtp", "file")

    /** Query-Parameter (kleingeschrieben), die Zugangsdaten tragen. */
    private val CREDENTIAL_PARAMS = setOf(
        "username", "user", "password", "pass", "pwd", "token", "key",
        "api_key", "apikey", "access_token", "x-plex-token", "auth", "secret",
    )

    private val SCHEME_REGEX = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")

    /** Xtream-Pfadmuster `/live/<user>/<pass>/<id>` (auch movie/series/timeshift). */
    private val XTREAM_PATH = Regex("/(live|movie|series|timeshift)/[^/?#]+/[^/?#]+/[^/?#]+", RegexOption.IGNORE_CASE)

    /** Das (kleingeschriebene) Schema der URL oder `null`. */
    fun scheme(url: String): String? = SCHEME_REGEX.find(url)?.groupValues?.get(1)?.lowercase()

    /**
     * `true`, wenn [url] sicher als einzelnes Argument übergeben werden kann: nicht leer, ohne Leer-/Steuerzeichen,
     * beginnt nicht mit `-` (Argument-Injection) und hat ein erlaubtes Schema.
     */
    fun isLaunchable(url: String): Boolean {
        if (url.isEmpty() || url.startsWith("-")) return false
        if (url.any { it.isWhitespace() || it.isISOControl() }) return false
        return scheme(url) in ALLOWED_SCHEMES
    }

    /** Erkennt Zugangsdaten in der URL: userinfo, Query-Parameter oder Xtream-Pfad. */
    fun containsCredentials(url: String): Boolean {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isNotEmpty()) {
            val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            if (authority.contains('@')) return true
        }
        val withoutFragment = url.substringBefore('#')
        val query = if (withoutFragment.contains('?')) withoutFragment.substringAfter('?') else ""
        if (query.isNotEmpty() && query.split('&').any { part ->
                part.substringBefore('=').lowercase() in CREDENTIAL_PARAMS
            }
        ) {
            return true
        }
        val path = withoutFragment.substringBefore('?')
        return XTREAM_PATH.containsMatchIn(path)
    }
}
