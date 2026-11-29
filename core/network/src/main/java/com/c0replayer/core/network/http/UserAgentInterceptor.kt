package com.c0replayer.core.network.http

import okhttp3.Interceptor
import okhttp3.Response

/** Setzt den App-User-Agent, sofern ein Request nicht bereits einen eigenen mitbringt. */
class UserAgentInterceptor(private val userAgent: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(HEADER) != null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header(HEADER, userAgent).build())
    }

    private companion object {
        const val HEADER = "User-Agent"
    }
}
