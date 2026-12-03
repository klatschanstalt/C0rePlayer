package com.c0replayer.core.common

import com.c0replayer.core.common.crash.SensitiveDataRedactor
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Typisierte Netzwerk-Gruende fuer lokalisierte Anzeige (kein Freitext). */
enum class NetworkReason { INSECURE_REDIRECT, TOO_MANY_REDIRECTS }

/** Fachliche Fehlerklassen. Enthalten niemals Zugangsdaten oder vollständige URLs mit Credentials. */
sealed class AppError(open val message: String, open val cause: Throwable? = null) {
    /** [reason] ist gesetzt, wenn die Oberflaeche eine lokalisierte Meldung statt [message] zeigen soll. */
    data class Network(
        override val message: String,
        override val cause: Throwable? = null,
        val reason: NetworkReason? = null,
    ) : AppError(message, cause)
    data class Timeout(override val message: String, override val cause: Throwable? = null) : AppError(message, cause)
    data class Http(val code: Int, override val message: String) : AppError(message)
    data class Unauthorized(override val message: String = "Authentifizierung fehlgeschlagen") : AppError(message)
    data class NotFound(override val message: String = "Nicht gefunden") : AppError(message)
    data class Parse(override val message: String, override val cause: Throwable? = null) : AppError(message, cause)
    data class Storage(override val message: String, override val cause: Throwable? = null) : AppError(message, cause)
    data class Validation(override val message: String) : AppError(message)
    data class Unsupported(override val message: String) : AppError(message)
    data class Unknown(override val message: String, override val cause: Throwable? = null) : AppError(message, cause)

    companion object {
        /**
         * Übersetzt eine Exception in einen [AppError]. Meldungen werden über [SensitiveDataRedactor] geschwärzt,
         * weil Exceptions von OkHttp/ExoPlayer häufig vollständige URLs mit Zugangsdaten enthalten.
         */
        fun from(t: Throwable): AppError {
            val message = t.message?.let(SensitiveDataRedactor::redact)
            return when (t) {
                is SocketTimeoutException -> Timeout(message ?: "Zeitüberschreitung", t)
                is UnknownHostException -> Network(message ?: "Host nicht erreichbar", t)
                is IOException -> Network(message ?: "Netzwerkfehler", t)
                is IllegalArgumentException -> Validation(message ?: "Ungültige Eingabe")
                else -> Unknown(message ?: t::class.java.simpleName, t)
            }
        }
    }
}
