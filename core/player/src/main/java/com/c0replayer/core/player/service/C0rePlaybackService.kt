package com.c0replayer.core.player.service

import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.c0replayer.core.player.engine.C0rePlayerManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * MediaSession für Systemsteuerung (Benachrichtigung, Sperrbildschirm, Bluetooth-Tasten, PiP-Aktionen)
 * und Hintergrund-Audio. Nutzt den Haupt-Player des [C0rePlayerManager].
 */
@UnstableApi
@AndroidEntryPoint
class C0rePlaybackService : MediaSessionService() {
    @Inject lateinit var playerManager: C0rePlayerManager

    private var session: MediaSession? = null

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        val player = playerManager.player ?: return null
        val existing = session
        if (existing != null && existing.player === player) return existing
        existing?.release()
        return MediaSession.Builder(this, player).build().also {
            session = it
            addSession(it)
        }
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }
}
