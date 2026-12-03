package com.c0replayer.core.common.url

/**
 * Credential-freie Platzhalter-URLs für Quelleninhalte (Audit CP-01). In Room, Fortschritt und Download-Index
 * steht nur `c0re://source/{sourceId}/{kind}/{rest}`; Benutzername/Passwort/Token werden erst bei der Nutzung
 * aus dem verschlüsselten SecureStorage eingesetzt (`StreamUrlResolver` in `:core:data`).
 *
 * - Xtream: `kind` = `live` | `movie` | `series`, `rest` = `{remoteId}.{ext}` (z. B. `c0re://source/3/live/101.ts`).
 * - Plex/Jellyfin/Emby: `kind` = `path`, `rest` = serverrelativer Pfad samt Query ohne Token
 *   (z. B. `c0re://source/4/path/library/parts/555/1600000000/file.mkv`).
 *
 * Reine Kotlin-Funktionen ohne Android-Abhängigkeit (JVM-testbar); wird auch von der Room-Migration genutzt.
 */
object SourceUrls {
    const val SCHEME = "c0re"
    const val KIND_LIVE = "live"
    const val KIND_MOVIE = "movie"
    const val KIND_SERIES = "series"
    const val KIND_PATH = "path"

    /** M3U-Einträge mit eingebetteten Zugangsdaten: `rest` = `{scheme}/{URL-Rest}` mit [USER_TOKEN]/[PASS_TOKEN]. */
    const val KIND_M3U = "m3u"
    const val USER_TOKEN = "__c0user__"
    const val PASS_TOKEN = "__c0pass__"

    private const val PREFIX = "c0re://source/"

    /** Query-Parameter, die Zugangsdaten tragen (kleingeschrieben verglichen). */
    private val CREDENTIAL_PARAMS = setOf("x-plex-token", "api_key", "apikey")

    private val XTREAM_TIMESHIFT = Regex("""^https?://[^/]+(?:/.*?)?/timeshift/[^/]+/[^/]+/.+$""")

    private val XTREAM_STREAM = Regex("""^https?://[^/]+(?:/.*?)?/(live|movie|series)/([^/]+)/([^/]+)/([^/?#]+)$""")

    data class Ref(val sourceId: Long, val kind: String, val rest: String) {
        /** Xtream: `101.ts` → `101`. */
        val remoteId: String get() = if ('.' in rest) rest.substringBeforeLast('.') else rest

        /** Xtream: `101.ts` → `ts`; `null` ohne Endung. */
        val extension: String? get() = if ('.' in rest) rest.substringAfterLast('.').takeIf { it.isNotEmpty() } else null
    }

    fun isPlaceholder(url: String?): Boolean = url != null && url.startsWith(PREFIX)

    fun xtream(sourceId: Long, kind: String, remoteId: Any, ext: String?): String {
        val cleanExt = ext?.trim()?.trimStart('.').orEmpty()
        return PREFIX + sourceId + "/" + kind + "/" + remoteId + if (cleanExt.isEmpty()) "" else ".$cleanExt"
    }

    fun path(sourceId: Long, pathAndQuery: String): String =
        PREFIX + sourceId + "/" + KIND_PATH + "/" + pathAndQuery.trimStart('/')

    fun parse(url: String?): Ref? {
        if (!isPlaceholder(url)) return null
        val rest = url!!.substring(PREFIX.length)
        val sourceId = rest.substringBefore('/').toLongOrNull() ?: return null
        val afterId = rest.substringAfter('/', "")
        val kind = afterId.substringBefore('/')
        val tail = afterId.substringAfter('/', "")
        if (kind.isEmpty() || tail.isEmpty()) return null
        return Ref(sourceId, kind, tail)
    }

    /** In einer M3U-URL gefundene Zugangsdaten (Rohtext wie in der URL). */
    data class EmbeddedCredentials(val username: String, val password: String)

    /** Ergebnis von [sanitizeM3uUrl]: Vorlage mit Tokens plus die entnommenen Zugangsdaten. */
    data class M3uTemplate(val template: String, val credentials: EmbeddedCredentials)

    private val M3U_XTREAM_PATH = Regex("""^(https?://[^/?#]+(?:/[^?#]*?)?/(?:live|movie|series)/)([^/?#]+)/([^/?#]+)/(\d+(?:\.[A-Za-z0-9]+)?)((?:[?#].*)?)$""")

    /**
     * Erkennt eingebettete Zugangsdaten in einer M3U-Stream-URL (Userinfo `user:pass@`, Xtream-Pfad
     * `/live|movie|series/{user}/{pass}/{id}.{ext}` oder Query `username=…&password=…`) und liefert die Vorlage
     * mit Tokens. `null`, wenn die URL keine Zugangsdaten enthält (oder kein http/https ist).
     */
    fun sanitizeM3uUrl(url: String): M3uTemplate? {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return null
        val schemeEnd = url.indexOf("://") + 3
        var authEnd = url.length
        for (i in schemeEnd until url.length) if (url[i] == '/' || url[i] == '?' || url[i] == '#') { authEnd = i; break }
        val authority = url.substring(schemeEnd, authEnd)
        val at = authority.lastIndexOf('@')
        if (at > 0) {
            val info = authority.substring(0, at)
            val user = info.substringBefore(':')
            val pass = info.substringAfter(':', "")
            if (user.isEmpty()) return null
            val newInfo = if (':' in info) "$USER_TOKEN:$PASS_TOKEN" else USER_TOKEN
            return M3uTemplate(
                url.substring(0, schemeEnd) + newInfo + url.substring(schemeEnd + at),
                EmbeddedCredentials(user, pass),
            )
        }
        M3U_XTREAM_PATH.matchEntire(url)?.let { m ->
            val (head, user, pass, id, tail) = m.destructured
            return M3uTemplate("$head$USER_TOKEN/$PASS_TOKEN/$id$tail", EmbeddedCredentials(user, pass))
        }
        val queryStart = url.indexOf('?')
        if (queryStart >= 0) {
            val hash = url.indexOf('#', queryStart).let { if (it < 0) url.length else it }
            val parts = url.substring(queryStart + 1, hash).split('&')
            var user: String? = null
            var pass: String? = null
            val replaced = parts.map { part ->
                when (part.substringBefore('=').lowercase()) {
                    "username" -> { user = part.substringAfter('=', ""); "username=$USER_TOKEN" }
                    "password" -> { pass = part.substringAfter('=', ""); "password=$PASS_TOKEN" }
                    else -> part
                }
            }
            val u = user
            val p = pass
            if (!u.isNullOrEmpty() && p != null) {
                return M3uTemplate(
                    url.substring(0, queryStart + 1) + replaced.joinToString("&") + url.substring(hash),
                    EmbeddedCredentials(u, p),
                )
            }
        }
        return null
    }

    /** Platzhalter-URL für eine [M3uTemplate]-Vorlage: `c0re://source/{id}/m3u/{scheme}/{rest}`. */
    fun m3u(sourceId: Long, template: String): String =
        PREFIX + sourceId + "/" + KIND_M3U + "/" + template.substringBefore("://") + "/" + template.substringAfter("://")

    /** Setzt die Zugangsdaten in den `rest` eines [KIND_M3U]-Platzhalters ein. */
    fun resolveM3u(rest: String, username: String, password: String): String {
        val scheme = rest.substringBefore('/')
        val tail = rest.substringAfter('/', "")
        return "$scheme://" + tail.replace(USER_TOKEN, username).replace(PASS_TOKEN, password)
    }

    fun hasCredentialParams(url: String): Boolean {
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return false
        return query.split('&').any { it.substringBefore('=').lowercase() in CREDENTIAL_PARAMS }
    }

    /** Entfernt Token-Parameter aus der Query; übrige Parameter bleiben unverändert (roh). */
    fun stripCredentialParams(url: String): String {
        if (!hasCredentialParams(url)) return url
        val hash = url.indexOf('#')
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val noFragment = if (hash >= 0) url.substring(0, hash) else url
        val base = noFragment.substringBefore('?')
        val kept = noFragment.substringAfter('?').split('&')
            .filter { it.isNotEmpty() && it.substringBefore('=').lowercase() !in CREDENTIAL_PARAMS }
        return base + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + fragment
    }

    /**
     * Schreibt eine gespeicherte URL einer Quelle in die Platzhalter-Form um (Migration v5 → v6).
     *
     * @param sourceType Name des `SourceType` (`XTREAM`, `PLEX`, `JELLYFIN`, `EMBY`, …)
     * @param sourceBase Server-URL der Quelle (`sources.url`)
     * @param isStream `true` für Stream-/Abspiel-URLs, `false` für Bilder (Logos/Poster: nur mit Token umschreiben)
     * @return die neue URL (bei Xtream-Timeshift leer) oder `null`, wenn nichts zu ändern ist (M3U/Stremio, bereits Platzhalter, ohne Zugangsdaten).
     */
    fun sanitizeStored(url: String?, sourceId: Long, sourceType: String, sourceBase: String, isStream: Boolean): String? {
        if (url.isNullOrBlank() || isPlaceholder(url)) return null
        return when (sourceType) {
            "XTREAM" -> {
                if (!isStream) return null
                // Zeitgebundene Catch-up-URLs lassen sich nicht als Platzhalter speichern (werden aus Sender + Sendung neu gebaut).
                if (XTREAM_TIMESHIFT.matches(url)) return ""
                val match = XTREAM_STREAM.matchEntire(url) ?: return null
                val (kind, _, _, last) = match.destructured
                PREFIX + sourceId + "/" + kind + "/" + last
            }
            "PLEX", "JELLYFIN", "EMBY" -> {
                if (!hasCredentialParams(url)) return null
                val stripped = stripCredentialParams(url)
                val base = sourceBase.trim().trimEnd('/')
                if (base.isNotEmpty() && stripped.startsWith("$base/", ignoreCase = true)) {
                    path(sourceId, stripped.substring(base.length + 1))
                } else {
                    stripped // fremder Host: Token entfernen, absolute URL beibehalten
                }
            }
            else -> null
        }
    }
}
