package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppError
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.common.crash.SensitiveDataRedactor
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Öffnet große Remote-Dateien (Playlists/EPG) als Stream – ohne sie vollständig in den Speicher zu laden. */
class HttpStreams @Inject constructor(private val client: OkHttpClient) {

    /** Unterstützt http(s) sowie lokale `file://`-Pfade bzw. `content://` über [localOpener]. */
    inline fun <R> open(url: String, userAgent: String?, localOpener: (String) -> InputStream?, block: (InputStream) -> R): R {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            val stream = localOpener(url) ?: throw SourceSyncRepository.SyncException(SyncFailureKind.FILE_UNREADABLE)
            return stream.use(block)
        }
        return execute(url, UserAgents.parse(userAgent)).use { response ->
            // OkHttp 5: body ist nie null (leere Antworten liefern einen leeren Body, den die Parser melden).
            response.body.byteStream().use(block)
        }
    }

    /**
     * Führt den Abruf aus. [userAgents] ist die Fallback-Reihenfolge: bei [UserAgents.SYNC_RETRY_CODES]
     * (z. B. 403) wird der nächste User-Agent versucht; leer = Client-Standard. Wirft [HttpStatusException].
     */
    fun execute(url: String, userAgents: List<String>): Response {
        val candidates: List<String?> = userAgents.ifEmpty { listOf(null) }
        for ((index, agent) in candidates.withIndex()) {
            val request = Request.Builder().url(url).apply { agent?.let { header("User-Agent", it) } }.build()
            val response = newCall(request)
            if (response.isSuccessful) return response
            val code = response.code
            response.close()
            if (code in UserAgents.SYNC_RETRY_CODES && index < candidates.lastIndex) continue
            throw HttpStatusException(code)
        }
        throw HttpStatusException(0)
    }

    fun newCall(request: Request) = client.newCall(request).execute()

    class HttpStatusException(val code: Int) : IOException("HTTP $code")

    companion object {
        /**
         * Fehlermeldungen landen in [SyncStatus.Failed] und damit in der UI. Sie werden daher immer geschwärzt:
         * Die festen HTTP-Texte enthalten keine Daten, alle übrigen Meldungen schwärzt [AppError.from] über
         * [SensitiveDataRedactor].
         */
        fun toAppError(e: Throwable): AppError = when (e) {
            is HttpStatusException -> when (e.code) {
                401, 403 -> AppError.Unauthorized()
                404 -> AppError.NotFound("Datei nicht gefunden (HTTP 404)")
                else -> AppError.Http(e.code, "Server-Fehler (HTTP ${e.code})")
            }
            else -> AppError.from(e)
        }

        /** Geschwärzte, für die Anzeige geeignete Meldung zu [e]. */
        fun describe(e: Throwable): String = SensitiveDataRedactor.redact(toAppError(e).message)
    }
}
