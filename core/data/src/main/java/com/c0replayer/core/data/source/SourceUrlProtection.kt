package com.c0replayer.core.data.source

import com.c0replayer.core.data.transfer.SourceTransfer
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import java.net.URI

/**
 * Reine Logik (JVM-testbar) fuer den Schutz von Quellen-URLs (Audit CP-01): URLs, die Zugangsdaten tragen koennen
 * (Userinfo, username/password/token/key-Query, Xtream-Pfad-Credentials, Token-Pfade), werden nicht in Room
 * gespeichert. Room haelt nur eine bereinigte Anzeige-URL (`https://host/...`), die vollstaendige URL liegt
 * verschluesselt im `SecureStorage`.
 */
object SourceUrlProtection {
    private const val ELLIPSIS = "…"
    private val SECRET_QUERY_KEYS = setOf(
        "username", "password", "user", "pass", "pwd", "token", "key", "api_key", "apikey", "x-plex-token",
        "auth", "secret", "sig", "signature", "access_token", "code",
    )

    /** Ergebnis von [protect]: was in Room steht und was ins SecureStorage gehoert (`null` = nichts Geheimes). */
    data class Protected(val displayUrl: String, val displayEpgUrl: String?, val secrets: SecretUrls?)

    data class SecretUrls(val url: String?, val epgUrl: String?)

    /** `true` fuer unsere eigenen Anzeige-URLs (enden auf `/...` bzw. `?...`) - diese sind nie "echt". */
    fun isDisplayUrl(url: String): Boolean = url.endsWith("/$ELLIPSIS") || url.endsWith("?$ELLIPSIS")

    fun isSensitive(type: SourceType, url: String?): Boolean {
        if (url.isNullOrBlank() || isDisplayUrl(url)) return false
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val uri = try { URI(trimmed) } catch (_: Exception) { return true }
        if (uri.host == null) return true
        if (!uri.rawUserInfo.isNullOrEmpty()) return true
        val query = uri.rawQuery.orEmpty()
        if (query.isNotEmpty() && query.split('&').any { it.substringBefore('=').lowercase() in SECRET_QUERY_KEYS }) return true
        if (SourceTransfer.isPathSuspicious(trimmed)) return true
        if (type == SourceType.STREMIO) {
            val segments = (uri.path ?: "").split('/').filter { it.isNotEmpty() }
            if (segments.any { !it.equals("manifest.json", ignoreCase = true) }) return true
        }
        return false
    }

    /** Anzeige-URL ohne Geheimnisse: Schema, Host, Port, unverdaechtiger Pfad; Query/Userinfo entfallen. */
    fun displayUrl(url: String, hidePath: Boolean = false): String {
        val trimmed = url.trim()
        val uri = try { URI(trimmed) } catch (_: Exception) { null }
        val host = uri?.host
        if (uri == null || host == null) {
            val schemeEnd = trimmed.indexOf("://")
            if (schemeEnd < 0) return "https://$ELLIPSIS"
            val rest = trimmed.substring(schemeEnd + 3).substringAfterLast('@').substringBefore('/').substringBefore('?').substringBefore('#')
            return trimmed.substring(0, schemeEnd + 3) + rest + "/$ELLIPSIS"
        }
        val origin = uri.scheme + "://" + (if (':' in host) "[$host]" else host) + (if (uri.port >= 0) ":${uri.port}" else "")
        val path = uri.path.orEmpty()
        val pathSafe = !hidePath && (path.isEmpty() || !SourceTransfer.isPathSuspicious(origin + path))
        return when {
            !pathSafe -> "$origin/$ELLIPSIS"
            !uri.rawQuery.isNullOrEmpty() -> origin + path.trimEnd('/') + "?$ELLIPSIS"
            else -> origin + path
        }
    }

    /**
     * Zerlegt [url]/[epgUrl] einer Quelle: sensible Werte wandern in [Protected.secrets], in Room kommt die
     * Anzeige-URL. Nicht sensible URLs bleiben unveraendert in Room.
     */
    fun protect(type: SourceType, url: String, epgUrl: String?): Protected {
        val urlSecret = url.takeIf { isSensitive(type, it) }
        val epgSecret = epgUrl?.takeIf { isSensitive(type, it) }
        return Protected(
            displayUrl = if (urlSecret != null) displayUrl(urlSecret, type == SourceType.STREMIO) else url,
            displayEpgUrl = if (epgSecret != null) displayUrl(epgSecret, false) else epgUrl,
            secrets = if (urlSecret != null || epgSecret != null) SecretUrls(urlSecret, epgSecret) else null,
        )
    }

    /** Wendet [protect] auf eine [SourceConfig] an; liefert die Room-Variante und die Geheimnisse. */
    fun protect(source: SourceConfig): Pair<SourceConfig, SecretUrls?> {
        val p = protect(source.type, source.url, source.epgUrl)
        return source.copy(url = p.displayUrl, epgUrl = p.displayEpgUrl) to p.secrets
    }
}
