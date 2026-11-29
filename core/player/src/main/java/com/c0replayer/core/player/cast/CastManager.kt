package com.c0replayer.core.player.cast

import android.content.Context
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.google.android.gms.cast.framework.CastContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google Cast über Media3 [CastPlayer]. Beim Verbinden wird der aktuelle Inhalt samt Position auf das
 * Cast-Gerät übertragen und lokal pausiert; beim Trennen wird lokal an der Cast-Position fortgesetzt.
 * Geräte ohne Google Play-Dienste werden toleriert (Cast ist dann einfach nicht verfügbar).
 */
@UnstableApi
@Singleton
class CastManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerManager: C0rePlayerManager,
) {
    private var castPlayer: CastPlayer? = null

    private val _available = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _available.asStateFlow()

    private val _casting = MutableStateFlow(false)
    val isCasting: StateFlow<Boolean> = _casting.asStateFlow()

    /** Muss auf dem Main-Thread aufgerufen werden (z. B. in Activity.onCreate). */
    @Suppress("DEPRECATION")
    fun initialize() {
        if (castPlayer != null) return
        val castContext = runCatching { CastContext.getSharedInstance(context) }.getOrNull() ?: return
        castPlayer = CastPlayer(castContext).apply {
            setSessionAvailabilityListener(object : SessionAvailabilityListener {
                override fun onCastSessionAvailable() = transferToCast()
                override fun onCastSessionUnavailable() = transferToLocal()
            })
        }
        _available.value = true
    }

    private fun transferToCast() {
        val cast = castPlayer ?: return
        val request = playerManager.state.value.request ?: run {
            _casting.value = true
            return
        }
        val local = playerManager.player
        val position = if (request.isLive) C.TIME_UNSET else local?.currentPosition ?: 0L
        local?.pause()
        cast.setMediaItem(playerManager.buildMediaItem(request.copy(externalSubtitles = emptyList())), position)
        cast.prepare()
        cast.playWhenReady = true
        _casting.value = true
        playerManager.setCasting(true)
    }

    private fun transferToLocal() {
        val cast = castPlayer
        val position = cast?.currentPosition ?: 0L
        cast?.stop()
        _casting.value = false
        playerManager.setCasting(false)
        val request = playerManager.state.value.request ?: return
        if (!request.isLive) playerManager.seekTo(position)
        playerManager.resume()
    }

    fun release() {
        castPlayer?.setSessionAvailabilityListener(null)
        castPlayer?.release()
        castPlayer = null
        _available.value = false
    }
}
