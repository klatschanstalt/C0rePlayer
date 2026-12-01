package com.c0replayer.core.network.http

import com.c0replayer.core.common.NetworkReason
import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/** Wird geworfen, wenn eine Weiterleitung von HTTPS auf HTTP (oder zu viele Weiterleitungen) blockiert wurde. */
class InsecureRedirectException(val reason: NetworkReason = NetworkReason.INSECURE_REDIRECT) : IOException(reason.name) {
    companion object {
        /** Technische, nicht lokalisierte Kurzmeldung (nur Logs/Tests); die UI nutzt [reason]. */
        const val MESSAGE = "Insecure redirect blocked"
    }
}

/**
 * Gemeinsame Redirect-Regeln für API, Import, Bilder, Wiedergabe, Downloads und Aufnahme (Audit CP-02).
 * Der Basis-Client deaktiviert OkHttps eigenes Folgen ([HttpClientFactory]); diese Policy folgt manuell:
 * - HTTPS -> HTTP wird mit [InsecureRedirectException] abgelehnt.
 * - Bei Wechsel der Origin (Schema/Host/Port) werden sensible und Anbieter-Header entfernt.
 * - Höchstens [MAX_REDIRECTS] Weiterleitungen.
 * HTTP -> HTTP und HTTP -> HTTPS bleiben erlaubt (explizit als HTTP eingerichtete Quellen, z. B. im Heimnetz).
 */
object SafeRedirectPolicy : Interceptor {
    const val MAX_REDIRECTS = 10

    private val EXACT_SENSITIVE = setOf(
        "authorization", "proxy-authorization", "cookie", "cookie2", "x-plex-token", "x-emby-token",
        "x-emby-authorization", "x-mediabrowser-token", "api-key", "trakt-api-key", "referer",
    )

    private fun isSensitive(name: String): Boolean {
        val n = name.lowercase()
        return n in EXACT_SENSITIVE || n.contains("token") || n.contains("auth") || n.contains("api-key") ||
            n.startsWith("x-plex-") && n != "x-plex-client-identifier" && n != "x-plex-product"
    }

    fun sameOrigin(a: HttpUrl, b: HttpUrl): Boolean = a.scheme == b.scheme && a.host == b.host && a.port == b.port

    /** Liefert die Folge-Anfrage oder wirft [InsecureRedirectException]. */
    fun nextRequest(request: Request, response: Response): Request? {
        val code = response.code
        if (code !in intArrayOf(300, 301, 302, 303, 307, 308)) return null
        val location = response.header("Location") ?: return null
        val target = request.url.resolve(location) ?: return null
        if (request.url.isHttps && !target.isHttps) throw InsecureRedirectException()
        if (target.scheme != "http" && target.scheme != "https") throw InsecureRedirectException()
        val builder = request.newBuilder().url(target)
        if (!sameOrigin(request.url, target)) {
            request.headers.names().filter(::isSensitive).forEach { builder.removeHeader(it) }
        }
        val keepBody = code == 307 || code == 308
        if (!keepBody && request.method != "GET" && request.method != "HEAD") {
            builder.method("GET", null)
            builder.removeHeader("Content-Type").removeHeader("Content-Length").removeHeader("Transfer-Encoding")
        }
        return builder.build()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var count = 0
        while (true) {
            val response = chain.proceed(request)
            val next = try {
                nextRequest(request, response)
            } catch (e: InsecureRedirectException) {
                response.close()
                throw e
            } ?: return response
            if (++count > MAX_REDIRECTS) {
                response.close()
                throw InsecureRedirectException(NetworkReason.TOO_MANY_REDIRECTS)
            }
            response.close()
            request = next
        }
    }
}
