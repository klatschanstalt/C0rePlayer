package com.c0replayer.mobile

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.model.ContentResolver

/**
 * Löst credential-freie Bild-Platzhalter (`c0re://source/...`, z. B. Plex-Cover) erst beim Laden mit den
 * Zugangsdaten der Quelle auf (Audit CP-01). Memory- und Disk-Cache-Schlüssel bleiben die Platzhalter-URL,
 * damit Tokens weder in Room noch im Coil-Cache-Index landen. Normale URLs laufen unverändert durch.
 */
class SourceImageInterceptor(private val resolver: () -> ContentResolver) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val placeholder = chain.request.data as? String
        if (placeholder == null || !SourceUrls.isPlaceholder(placeholder)) return chain.proceed()
        // Ohne auflösbare Zugangsdaten schlägt das Laden mit dem Platzhalter fehl (kein Cover statt Absturz).
        val real = try {
            resolver().resolveUrl(placeholder)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return chain.proceed()
        val request = chain.request.newBuilder()
            .data(real)
            .memoryCacheKey(placeholder)
            .diskCacheKey(placeholder)
            .build()
        return chain.withRequest(request).proceed()
    }
}
