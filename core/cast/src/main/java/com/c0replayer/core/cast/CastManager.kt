package com.c0replayer.core.cast

import android.content.Context
import android.util.Log
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.media.MediaRouter
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.network.cast.HeaderRelay
import com.c0replayer.core.player.cast.CastController
import com.c0replayer.core.player.cast.CastError
import com.c0replayer.core.player.cast.CastRoute
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.google.android.gms.cast.framework.CastContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ergebnis der Formatprüfung für Cast. */
sealed interface CastMimeResult {
    data class Supported(val mimeType: String) : CastMimeResult
    data object Unsupported : CastMimeResult
}

/**
 * Google Cast über Media3 [RemoteCastPlayer]. Beim Verbinden wird der aktuelle Inhalt samt Position auf das
 * Cast-Gerät übertragen und lokal pausiert; beim Trennen wird lokal an der Cast-Position fortgesetzt.
 * Geräte ohne Google Play-Dienste werden toleriert (Cast ist dann einfach nicht verfügbar).
 *
 * Formate, die der Default Media Receiver nicht abspielen kann (MPEG-TS), werden nicht übertragen: Die
 * lokale Wiedergabe läuft weiter, die Cast-Sitzung wird beendet und [lastError] gesetzt.
 */
@UnstableApi
@Singleton
class CastManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerManager: C0rePlayerManager,
) : CastController {
    private var castPlayer: RemoteCastPlayer? = null

    /** Header-Relay fuer Streams mit User-Agent-/Referrer-Pflicht; nur waehrend einer Cast-Sitzung aktiv. */
    private val relay = HeaderRelay()
    private var routeCallback: MediaRouter.Callback? = null
    private var routeMap: Map<String, MediaRouter.RouteInfo> = emptyMap()

    /** `true`, solange tatsächlich ein Inhalt an das Cast-Gerät übergeben wurde. */
    private var transferred = false

    private val _available = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = _available.asStateFlow()

    private val _casting = MutableStateFlow(false)
    override val isCasting: StateFlow<Boolean> = _casting.asStateFlow()

    private val _lastError = MutableStateFlow<CastError?>(null)

    /** Letzter Cast-Fehler; die UI zeigt ihn an und quittiert ihn mit [clearError]. */
    override val lastError: StateFlow<CastError?> = _lastError.asStateFlow()

    private val _routes = MutableStateFlow<List<CastRoute>>(emptyList())
    override val routes: StateFlow<List<CastRoute>> = _routes.asStateFlow()

    override fun clearError() {
        _lastError.value = null
    }

    /**
     * Muss auf dem Main-Thread aufgerufen werden (z. B. in Activity.onCreate).
     * Media3 1.11: `RemoteCastPlayer` ersetzt den veralteten Konstruktor `CastPlayer(CastContext)`; die Übergabe
     * lokal ↔ Cast bleibt hier (Formatprüfung, Position, Live), daher kein `CastPlayer` mit lokalem Player.
     */
    override fun initialize() {
        if (castPlayer != null) return
        // Ohne Google-Play-Dienste (kein CastContext) bleibt Cast deaktiviert, statt beim Bauen zu scheitern.
        runCatching { CastContext.getSharedInstance(context) }.getOrNull() ?: return
        castPlayer = runCatching {
            RemoteCastPlayer.Builder(context).build().apply {
                setSessionAvailabilityListener(object : SessionAvailabilityListener {
                    override fun onCastSessionAvailable() = transferToCast()
                    override fun onCastSessionUnavailable() = transferToLocal()
                })
            }
        }.getOrNull() ?: return
        _available.value = true
    }

    private fun transferToCast() {
        val cast = castPlayer ?: return
        val request = playerManager.state.value.request ?: run {
            _casting.value = true
            return
        }
        val mimeType = when (val result = castMimeTypeFor(request.url, request.mimeType, request.isLive)) {
            is CastMimeResult.Supported -> result.mimeType
            CastMimeResult.Unsupported -> {
                // Lokal weiterspielen statt einen nicht abspielbaren Stream zu übergeben.
                _lastError.value = CastError.UNSUPPORTED_FORMAT
                endCastSession()
                return
            }
        }
        // Chromecast kann keine eigenen Header senden: Streams mit User-Agent/Referrer laufen ueber das lokale Relay.
        val userAgent = UserAgents.first(request.userAgent)
        var castUrl = request.url
        if (HeaderRelay.needsRelay(userAgent, request.referrer)) {
            val relayUrl = if (relay.start()) relay.register(request.url, userAgent, request.referrer) else null
            if (relayUrl == null) {
                relay.stop()
                _lastError.value = CastError.RELAY_UNAVAILABLE
                endCastSession()
                return
            }
            castUrl = relayUrl
        }
        val local = playerManager.player
        val position = if (request.isLive) C.TIME_UNSET else local?.currentPosition ?: 0L
        val item = playerManager.buildMediaItem(request.copy(url = castUrl, externalSubtitles = emptyList()))
            .buildUpon()
            .setMimeType(mimeType)
            .build()
        try {
            cast.setMediaItem(item, position)
            cast.prepare()
            cast.playWhenReady = true
        } catch (e: Exception) {
            // Keine Exception nach außen: lokale Wiedergabe bleibt unverändert.
            Log.w(TAG, "Übergabe an Cast fehlgeschlagen", e)
            _lastError.value = CastError.TRANSFER_FAILED
            relay.stop()
            endCastSession()
            return
        }
        local?.pause()
        transferred = true
        _lastError.value = null
        _casting.value = true
        playerManager.setCasting(true)
    }

    private fun transferToLocal() {
        val cast = castPlayer
        val wasTransferred = transferred
        transferred = false
        val position = runCatching { cast?.currentPosition }.getOrNull() ?: 0L
        runCatching { cast?.stop() }
        relay.stop()
        _casting.value = false
        playerManager.setCasting(false)
        // Wurde nichts übertragen (z. B. nicht unterstütztes Format), läuft die lokale Wiedergabe unverändert.
        if (!wasTransferred) return
        val request = playerManager.state.value.request ?: return
        if (!request.isLive) playerManager.seekTo(position)
        playerManager.resume()
    }

    private fun endCastSession() {
        runCatching { CastContext.getSharedInstance(context).sessionManager.endCurrentSession(true) }
            .onFailure { Log.w(TAG, "Cast-Sitzung konnte nicht beendet werden", it) }
    }

    override fun startDiscovery() {
        if (routeCallback != null) return
        val selector = runCatching { CastContext.getSharedInstance(context).mergedSelector }.getOrNull() ?: return
        val router = MediaRouter.getInstance(context.applicationContext)
        fun refresh() {
            val found = router.routes.filter { it.isEnabled && !it.isDefault && it.matchesSelector(selector) }
            routeMap = found.associateBy { it.id }
            _routes.value = found.map { CastRoute(it.id, it.name, it.description) }
        }
        val callback = object : MediaRouter.Callback() {
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        }
        routeCallback = callback
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refresh()
    }

    override fun stopDiscovery() {
        val callback = routeCallback ?: return
        routeCallback = null
        runCatching { MediaRouter.getInstance(context.applicationContext).removeCallback(callback) }
        routeMap = emptyMap()
        _routes.value = emptyList()
    }

    override fun selectRoute(routeId: String) {
        routeMap[routeId]?.select()
    }

    override fun connectedRouteName(): String? =
        runCatching { MediaRouter.getInstance(context.applicationContext).selectedRoute }
            .getOrNull()?.takeIf { !it.isDefault }?.name

    override fun stopCasting() = endCastSession()

    override fun release() {
        stopDiscovery()
        castPlayer?.setSessionAvailabilityListener(null)
        castPlayer?.release()
        castPlayer = null
        transferred = false
        relay.stop()
        _available.value = false
    }

    companion object {
        private const val TAG = "CastManager"

        /**
         * Bestimmt den MIME-Typ für den Media3-`DefaultMediaItemConverter` (der einen MIME-Typ verlangt).
         * Reihenfolge: expliziter MIME-Typ der Anfrage, dann Dateiendung, sonst MP4 als Standard.
         * MPEG-TS (`.ts`, `video/mp2t`) und Live-Streams ohne erkennbares Format (typisch Xtream-Live)
         * kann der Default Media Receiver nicht abspielen → [CastMimeResult.Unsupported].
         */
        fun castMimeTypeFor(url: String, requestMimeType: String?, isLive: Boolean): CastMimeResult {
            val explicit = requestMimeType?.trim().orEmpty()
            if (explicit.isNotEmpty()) {
                return when (explicit.lowercase()) {
                    // MPEG-TS und RTSP spielt der Default Media Receiver nicht ab.
                    MimeTypes.VIDEO_MP2T.lowercase(), MimeTypes.APPLICATION_RTSP.lowercase() -> CastMimeResult.Unsupported
                    MimeTypes.APPLICATION_M3U8.lowercase(), "application/vnd.apple.mpegurl" ->
                        CastMimeResult.Supported(MimeTypes.APPLICATION_M3U8)
                    MimeTypes.APPLICATION_MPD.lowercase() -> CastMimeResult.Supported(MimeTypes.APPLICATION_MPD)
                    else -> CastMimeResult.Supported(explicit)
                }
            }
            val path = url.substringBefore('#').substringBefore('?').lowercase()
            val lastSegment = path.substringAfterLast('/')
            val extension = lastSegment.substringAfterLast('.', missingDelimiterValue = "")
            return when (extension) {
                "m3u8", "m3u" -> CastMimeResult.Supported(MimeTypes.APPLICATION_M3U8)
                "mpd" -> CastMimeResult.Supported(MimeTypes.APPLICATION_MPD)
                "ts", "m2ts", "mts" -> CastMimeResult.Unsupported
                "mp4", "m4v", "mov" -> CastMimeResult.Supported(MimeTypes.VIDEO_MP4)
                "mkv" -> CastMimeResult.Supported(MimeTypes.VIDEO_MATROSKA)
                "webm" -> CastMimeResult.Supported(MimeTypes.VIDEO_WEBM)
                "mp3" -> CastMimeResult.Supported(MimeTypes.AUDIO_MPEG)
                "aac" -> CastMimeResult.Supported(MimeTypes.AUDIO_AAC)
                else -> if (isLive) CastMimeResult.Unsupported else CastMimeResult.Supported(MimeTypes.VIDEO_MP4)
            }
        }
    }
}
