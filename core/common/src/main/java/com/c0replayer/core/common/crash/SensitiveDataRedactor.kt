package com.c0replayer.core.common.crash

/**
 * Entfernt Zugangsdaten aus Texten, bevor sie in einem Absturzbericht landen. Exception-Meldungen von
 * ExoPlayer/OkHttp enthalten häufig vollständige Stream-URLs – bei Xtream stehen Benutzername und Passwort
 * direkt im Pfad.
 */
object SensitiveDataRedactor {
    private const val MASK = "***"

    /** Xtream: `/live/<user>/<pass>/123.ts`, ebenso movie, series und timeshift. */
    private val XTREAM_PATH = Regex("""(/(?:live|movie|series|timeshift)/)[^/\s?#]+/[^/\s?#]+(?=/)""", RegexOption.IGNORE_CASE)

    /**
     * Xtream-Kurzform ohne Typ-Präfix: `http(s)://host[:port]/<user>/<pass>/<streamId>(.ext)` – genau drei
     * Pfadsegmente, das letzte numerisch mit optionaler Endung.
     */
    private val XTREAM_SHORT = Regex(
        """(\bhttps?://[^/\s?#]+/)[^/\s?#]+/[^/\s?#]+(?=/\d+(?:\.[a-z0-9]+)?(?![\w/.~%-]))""",
        RegexOption.IGNORE_CASE,
    )

    /** Geheime Query-Parameter, z. B. `?username=…&password=…`, `api_key`, `X-Plex-Token`. */
    private val SECRET_QUERY = Regex(
        """([?&](?:username|user|password|pass|pwd|token|access_token|api_key|apikey|x-plex-token|auth)=)[^&\s#"']+""",
        RegexOption.IGNORE_CASE,
    )

    /** Zugangsdaten vor dem Host: `scheme://user:pass@host`. */
    private val USER_INFO = Regex("""(\b[a-z][a-z0-9+.-]*://)[^/\s@:]+:[^/\s@]+@""", RegexOption.IGNORE_CASE)

    /** Autorisierungs-Header in Meldungen, z. B. `Authorization: Bearer …`. */
    private val AUTH_HEADER = Regex("""((?:authorization|x-emby-token|x-plex-token|api-key)\s*[:=]\s*)(?:bearer\s+)?\S+""", RegexOption.IGNORE_CASE)

    fun redact(text: String): String = text
        .replace(USER_INFO) { "${it.groupValues[1]}$MASK:$MASK@" }
        .replace(XTREAM_PATH) { "${it.groupValues[1]}$MASK/$MASK" }
        .replace(XTREAM_SHORT) { "${it.groupValues[1]}$MASK/$MASK" }
        .replace(SECRET_QUERY) { "${it.groupValues[1]}$MASK" }
        .replace(AUTH_HEADER) { "${it.groupValues[1]}$MASK" }
}
