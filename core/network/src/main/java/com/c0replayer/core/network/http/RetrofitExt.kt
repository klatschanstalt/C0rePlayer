package com.c0replayer.core.network.http

import com.c0replayer.core.common.AppError
import retrofit2.Response

/** Liefert den Body erfolgreicher Retrofit-Antworten oder wirft einen passend gemappten Fehler. */
internal fun <T> Response<T>.bodyOrThrow(): T {
    if (!isSuccessful) {
        errorBody()?.close()
        fail(NetworkErrorMapper.fromHttpCode(code()))
    }
    return body() ?: fail(AppError.Parse("Leere Antwort"))
}
