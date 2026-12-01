package com.c0replayer.core.data.sync

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.crash.SensitiveDataRedactor
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import okhttp3.OkHttpClient
import okhttp3.Request

/** Öffnet große Remote-Dateien (Playlists/EPG) als Stream – ohne sie vollständig in den Speicher zu laden. */
class HttpStreams @Inject constructor(private val client: OkHttpClient) {

    /** Unterstützt http(s) sowie lokale `file://`-Pfade bzw. `content://` über [localOpener]. */
    inline fun <R> open(url: String, userAgent: String?, localOpener: (String) -> InputStream?, block: (InputStream) -> R): R {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            val stream = localOpener(url) ?: throw SourceSyncRepository.SyncException(SyncFailureKind.FILE_UNREADABLE)
            return stream.use(block)
        }
        val request = Request.Builder().url(url).apply { userAgent?.let { header("User-Agent", it) } }.build()
        return newCall(request).use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            // OkHttp 5: body ist nie null (leere Antworten liefern einen leeren Body, den die Parser melden).
            response.body.byteStream().use(block)
        }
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
