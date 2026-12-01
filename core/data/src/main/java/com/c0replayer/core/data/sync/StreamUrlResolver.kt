package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.http.ServerUrls
import com.c0replayer.core.network.xtream.XtreamUrls
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Löst credential-freie Platzhalter-URLs (`c0re://source/{id}/{kind}/{rest}`, siehe [SourceUrls]) zur Laufzeit
 * mit den Zugangsdaten aus dem verschlüsselten [SecureStorage] auf. Die aufgelöste URL darf nie dauerhaft
 * gespeichert, geloggt oder exportiert werden (Audit CP-01). Normale URLs (M3U, Stremio, Drittanbieter-Bilder)
 * werden unverändert durchgereicht.
 */
@Singleton
class StreamUrlResolver @Inject constructor(
    private val sources: SourceRepository,
    private val secureStorage: SecureStorage,
    private val sessions: SourceSessions,
) {
    suspend fun resolve(url: String): AppResult<String> {
        if (!SourceUrls.isPlaceholder(url)) return AppResult.Success(url)
        val ref = SourceUrls.parse(url) ?: return AppResult.Error(AppError.Validation("Ungültige Quellen-URL"))
        val source = sources.get(ref.sourceId)?.let { secureStorage.fullSource(it) } ?: return AppResult.Error(AppError.NotFound("Quelle nicht gefunden"))
        val credentials = secureStorage.credentials(source.id)
        var token = credentials?.accessToken
        if (token == null && (source.type == SourceType.JELLYFIN || source.type == SourceType.EMBY)) {
            // Token fehlt (z. B. abgelaufen/gelöscht): einmalig mit Benutzername/Passwort neu anmelden.
            token = (sessions.mediaBrowser(source) as? AppResult.Success)?.data?.accessToken
        }
        return build(ref, source, credentials?.password, token, credentials?.userId)
    }

    suspend fun resolveOrNull(url: String): String? = (resolve(url) as? AppResult.Success)?.data

    companion object {
        /** Reine Aufbau-Logik (JVM-testbar): setzt Credentials in den Platzhalter ein. */
        fun build(ref: SourceUrls.Ref, source: SourceConfig, password: String?, token: String?, userId: String? = null): AppResult<String> {
            return try {
                when (ref.kind) {
                    SourceUrls.KIND_LIVE, SourceUrls.KIND_MOVIE, SourceUrls.KIND_SERIES -> xtream(ref, source, password)
                    SourceUrls.KIND_PATH -> path(ref, source, token)
                    SourceUrls.KIND_M3U -> m3u(ref, source, userId, password)
                    else -> AppResult.Error(AppError.Validation("Unbekannte Quellen-URL"))
                }
            } catch (e: IllegalArgumentException) {
                AppResult.Error(AppError.Validation("Ungültige Server-URL"))
            }
        }

        private fun xtream(ref: SourceUrls.Ref, source: SourceConfig, password: String?): AppResult<String> {
            if (source.type != SourceType.XTREAM) return AppResult.Error(AppError.Validation("Quelle passt nicht zur URL"))
            val user = source.username?.takeIf { it.isNotBlank() }
            if (user == null || password.isNullOrEmpty()) {
                return AppResult.Error(AppError.Unauthorized("Zugangsdaten der Quelle fehlen"))
            }
            val base = XtreamUrls.normalizeBaseUrl(source.url)
            val id = ref.remoteId
            val ext = ref.extension ?: if (ref.kind == SourceUrls.KIND_LIVE) "ts" else "mp4"
            val url = when (ref.kind) {
                SourceUrls.KIND_LIVE -> XtreamUrls.live(base, user, password, id, ext)
                SourceUrls.KIND_MOVIE -> XtreamUrls.movie(base, user, password, id, ext)
                else -> XtreamUrls.series(base, user, password, id, ext)
            }
            return AppResult.Success(url)
        }

        private fun m3u(ref: SourceUrls.Ref, source: SourceConfig, user: String?, password: String?): AppResult<String> {
            if (source.type != SourceType.M3U) return AppResult.Error(AppError.Validation("Quelle passt nicht zur URL"))
            if (user.isNullOrEmpty()) return AppResult.Error(AppError.Unauthorized("Zugangsdaten der Quelle fehlen"))
            return AppResult.Success(SourceUrls.resolveM3u(ref.rest, user, password.orEmpty()))
        }

        private fun path(ref: SourceUrls.Ref, source: SourceConfig, token: String?): AppResult<String> {
            val tokenParam = when (source.type) {
                SourceType.PLEX -> "X-Plex-Token"
                SourceType.JELLYFIN, SourceType.EMBY -> "api_key"
                else -> null
            }
            if (tokenParam != null && token.isNullOrEmpty()) {
                return AppResult.Error(AppError.Unauthorized("Zugangsdaten der Quelle fehlen"))
            }
            val base = ServerUrls.normalize(source.url)
            val parsed = "$base/${ref.rest}".toHttpUrlOrNull() ?: return AppResult.Error(AppError.Validation("Ungültige Quellen-URL"))
            val builder = parsed.newBuilder()
            if (tokenParam != null) builder.addQueryParameter(tokenParam, token)
            return AppResult.Success(builder.build().toString())
        }
    }
}
