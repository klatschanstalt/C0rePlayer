package com.c0replayer.core.network.http

/**
 * Schwärzt Zugangsdaten in URLs und Freitext, bevor sie geloggt oder in Fehlermeldungen übernommen werden.
 *
 * Abgedeckt sind Query-Parameter (Passwörter, Tokens, API-Keys), Userinfo (`user:pass@host`) und
 * die Xtream-Pfadschemata `/live|movie|series|timeshift/{user}/{pass}/...` sowie die Kurzform
 * `http(s)://host[:port]/{user}/{pass}/{streamId}(.ext)`.
 */
object UrlRedactor {
    private const val MASK = "***"

    private val sensitiveQuery = Regex(
        "(?i)([?&](?:username|password|pass|pw|token|access_token|refresh_token|api_key|apikey|" +
            "x-plex-token|client_secret|code)=)[^&#\\s]*",
    )
    private val userInfo = Regex("(?i)(\\b[a-z][a-z0-9+.-]*://)[^/@\\s]+@")
    private val xtreamPath = Regex("(?i)(/(?:live|movie|series|timeshift)/)[^/\\s]+/[^/\\s]+/")

    /** Xtream-Kurzform: genau drei Pfadsegmente, das letzte numerisch mit optionaler Endung. */
    private val xtreamShort = Regex(
        "(?i)(\\bhttps?://[^/\\s?#]+/)[^/\\s?#]+/[^/\\s?#]+(?=/\\d+(?:\\.[a-z0-9]+)?(?![\\w/.~%-]))",
    )

    fun redact(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        return text
            .replace(userInfo) { "${it.groupValues[1]}$MASK@" }
            .replace(xtreamPath) { "${it.groupValues[1]}$MASK/$MASK/" }
            .replace(xtreamShort) { "${it.groupValues[1]}$MASK/$MASK" }
            .replace(sensitiveQuery) { "${it.groupValues[1]}$MASK" }
    }
}
