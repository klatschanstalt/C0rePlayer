package com.c0replayer.core.network.http

/**
 * Schwärzt Zugangsdaten in URLs und Freitext, bevor sie geloggt oder in Fehlermeldungen übernommen werden.
 *
 * Abgedeckt sind Query-Parameter (Passwörter, Tokens, API-Keys), Userinfo (`user:pass@host`) und
 * die Xtream-Pfadschemata `/live|movie|series|timeshift/{user}/{pass}/...`.
 */
object UrlRedactor {
    private const val MASK = "***"

    private val sensitiveQuery = Regex(
        "(?i)([?&](?:username|password|pass|pw|token|access_token|refresh_token|api_key|apikey|" +
            "x-plex-token|client_secret|code)=)[^&#\\s]*",
    )
    private val userInfo = Regex("(?i)(\\b[a-z][a-z0-9+.-]*://)[^/@\\s]+@")
    private val xtreamPath = Regex("(?i)(/(?:live|movie|series|timeshift)/)[^/\\s]+/[^/\\s]+/")

    fun redact(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        return text
            .replace(userInfo) { "${it.groupValues[1]}$MASK@" }
            .replace(xtreamPath) { "${it.groupValues[1]}$MASK/$MASK/" }
            .replace(sensitiveQuery) { "${it.groupValues[1]}$MASK" }
    }
}
