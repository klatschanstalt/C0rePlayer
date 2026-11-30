package com.c0replayer.core.network.http

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Leitet aus dem geteilten Client einen Client NUR für API-Aufrufe ab (Sicherheits-Audit SEC-03).
 * Der geteilte Basis-Client bleibt ohne `callTimeout`, weil Media3-Streams (Live, Downloads) ihn direkt nutzen.
 */
object ApiHttpClient {
    const val CALL_TIMEOUT_SECONDS = 180L

    fun derive(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addNetworkInterceptor(HttpsDowngradeGuard)
        .build()
}

/** Bricht einen Redirect von HTTPS auf HTTP ab (Zugangsdaten/Tokens würden sonst im Klartext gesendet). */
object HttpsDowngradeGuard : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (request.isHttps && response.isRedirect) {
            val target = response.header("Location")?.let { request.url.resolve(it) }
            if (target != null && !target.isHttps) {
                response.close()
                throw IOException("HTTPS->HTTP-Redirect blockiert")
            }
        }
        return response
    }
}
