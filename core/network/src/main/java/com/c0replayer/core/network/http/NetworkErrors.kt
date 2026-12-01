package com.c0replayer.core.network.http

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Interne Exception, die eine HTTP-Antwort mit Fehlerstatus transportiert. */
internal class HttpStatusException(val code: Int) : IOException("HTTP $code")

/** Interne Exception, die bereits einen fachlichen [AppError] trägt (z. B. Xtream `auth == 0`). */
internal class AppErrorException(val error: AppError) : RuntimeException(error.message)

/**
 * Übersetzt Netzwerk-, HTTP- und Parse-Fehler in [AppError].
 * Meldungen werden grundsätzlich über [UrlRedactor] geschwärzt; Parse-Fehler enthalten keine Antwortausschnitte,
 * weil diese Tokens oder Passwörter enthalten könnten.
 */
object NetworkErrorMapper {

    fun fromHttpCode(code: Int): AppError = when (code) {
        401, 403 -> AppError.Unauthorized()
        404 -> AppError.NotFound()
        else -> AppError.Http(code, "HTTP-Fehler $code")
    }

    fun fromThrowable(t: Throwable): AppError = when (t) {
        is AppErrorException -> t.error
        is HttpStatusException -> fromHttpCode(t.code)
        is retrofit2.HttpException -> fromHttpCode(t.code())
        is InsecureRedirectException -> AppError.Network(InsecureRedirectException.MESSAGE, reason = t.reason)
        is SocketTimeoutException -> AppError.Timeout("Zeitüberschreitung bei der Verbindung")
        is UnknownHostException -> AppError.Network("Server nicht erreichbar")
        is ConnectException -> AppError.Network("Verbindung abgelehnt")
        is SSLException -> AppError.Network("TLS-Fehler: ${UrlRedactor.redact(t.message)}")
        is InterruptedIOException -> AppError.Timeout("Zeitüberschreitung")
        is IOException -> AppError.Network("Netzwerkfehler: ${UrlRedactor.redact(t.message)}")
        is SerializationException -> AppError.Parse("Antwort des Servers konnte nicht gelesen werden")
        is IllegalArgumentException -> AppError.Validation(UrlRedactor.redact(t.message ?: "Ungültige Eingabe"))
        else -> AppError.Unknown(UrlRedactor.redact(t.message ?: t::class.java.simpleName))
    }
}

/**
 * Führt einen Netzwerkaufruf auf [dispatcher] aus und liefert ein [AppResult].
 * [CancellationException] wird immer weitergeworfen.
 */
internal suspend fun <T> safeNetworkCall(
    dispatcher: CoroutineDispatcher,
    block: suspend CoroutineScope.() -> T,
): AppResult<T> = withContext(dispatcher) {
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Error(NetworkErrorMapper.fromThrowable(e))
    }
}

internal fun fail(error: AppError): Nothing = throw AppErrorException(error)
