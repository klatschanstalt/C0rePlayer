package com.c0replayer.core.player.service

import android.os.Process
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.c0replayer.core.player.engine.C0rePlayerManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * MediaSession für Systemsteuerung (Benachrichtigung, Sperrbildschirm, Bluetooth-Tasten, PiP-Aktionen)
 * und Hintergrund-Audio. Nutzt den Haupt-Player des [C0rePlayerManager] und folgt ihm, falls er neu
 * gebaut wird, damit die Session nie einen freigegebenen Player hält.
 *
 * Android 17 (Background-Audio-Hardening): Wiedergabe/AudioFocus im Hintergrund nur mit while-in-use-faehigem
 * Vordergrunddienst. Wiedergabe wird deshalb ausschliesslich aus der sichtbaren Activity gestartet (PlayerViewModel);
 * Hintergrund-Worker (Erinnerungen) zeigen nur eine Benachrichtigung, der Start erfolgt erst nach Klick.
 * Der Dienst bleibt bei transienten Fehlern (Reconnect) im Vordergrund.
 *
 * Der Service ist (für System-UI/Bluetooth) exportiert; Verbindungen werden daher in
 * [SessionCallback.onConnect] auf die eigene App, das System und von Media3 als vertrauenswürdig
 * eingestufte Controller beschränkt.
 */
@UnstableApi
@AndroidEntryPoint
class C0rePlaybackService : MediaSessionService() {
    @Inject lateinit var playerManager: C0rePlayerManager

    private var session: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate() // Hilt injiziert hier
        serviceScope.launch {
            playerManager.currentPlayer.collect { player -> onPlayerChanged(player) }
        }
    }

    private fun onPlayerChanged(player: Player?) {
        val existing = session ?: return
        if (player == null) {
            removeSession(existing)
            existing.release()
            session = null
        } else if (existing.player !== player) {
            existing.player = player
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        val player = playerManager.player ?: return null
        val existing = session
        if (existing != null) {
            if (existing.player !== player) existing.player = player
            return existing
        }
        return MediaSession.Builder(this, player)
            .setCallback(SessionCallback())
            .build()
            .also {
                session = it
                addSession(it)
            }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
            if (isAllowedController(controller)) {
                super.onConnect(session, controller)
            } else {
                MediaSession.ConnectionResult.reject()
            }
    }

    /**
     * Erlaubt: eigene App (inkl. Media3-Benachrichtigungs-Controller, der im eigenen Prozess läuft),
     * System-Prozess (Media-Tasten), sowie Controller mit `MEDIA_CONTENT_CONTROL` bzw. aktivem
     * Benachrichtigungs-Listener (System-UI, Bluetooth, Wear-Begleit-Apps) – das bildet
     * [MediaSession.ControllerInfo.isTrusted] ab.
     */
    private fun isAllowedController(controller: MediaSession.ControllerInfo): Boolean =
        controller.packageName == packageName ||
            controller.uid == Process.myUid() ||
            controller.uid == Process.SYSTEM_UID ||
            controller.isTrusted

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        session?.release()
        session = null
        super.onDestroy()
    }
}
