package com.c0replayer.core.common

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Fachliche Fehlerklassen. Enthalten niemals Zugangsdaten oder vollständige URLs mit Credentials. */
sealed class AppError(open val message: String, open val cause: Throwable? = null) {
    data class Network(override val message: String, override val cause: Throwable? = null) : AppError(message, cause)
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
        fun from(t: Throwable): AppError = when (t) {
            is SocketTimeoutException -> Timeout(t.message ?: "Zeitüberschreitung", t)
            is UnknownHostException -> Network(t.message ?: "Host nicht erreichbar", t)
            is IOException -> Network(t.message ?: "Netzwerkfehler", t)
            is IllegalArgumentException -> Validation(t.message ?: "Ungültige Eingabe")
            else -> Unknown(t.message ?: t::class.java.simpleName, t)
        }
    }
}
