package com.c0replayer.mobile

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.c0replayer.core.player.pip.PictureInPictureState
import com.c0replayer.core.player.pip.PipLogic
import com.c0replayer.core.player.service.C0rePlaybackService
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Systemweites Picture-in-Picture für den Vollbild-Player:
 * - Android 12+: Auto-Enter über [PictureInPictureParams.Builder.setAutoEnterEnabled], solange der Player sichtbar ist und spielt.
 * - Android 10/11 (und als Fallback ab 12): manueller Wechsel in [onUserLeaveHint].
 * - Expliziter PiP-Button im Player über [PictureInPictureState.requestEnter].
 * Zusätzlich wird die MediaSession verbunden, damit PiP-Fenster, Benachrichtigung und Sperrbildschirm Steuerelemente zeigen.
 */
@UnstableApi
class PipController(
    private val activity: Activity,
    private val pipState: PictureInPictureState,
    private val playerManager: C0rePlayerManager,
    private val autoEnterEnabled: suspend () -> Boolean,
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var autoEnter = false
    private var autoEnterPref = true
    private var isPlaying = false
    private var isLive = false
    private var receiverRegistered = false

    private val actionPlayPause = "${activity.packageName}.pip.PLAY_PAUSE"
    private val actionRewind = "${activity.packageName}.pip.REWIND"
    private val actionForward = "${activity.packageName}.pip.FORWARD"

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                actionPlayPause -> playerManager.togglePlayPause()
                actionRewind -> playerManager.seekBy(-PipActions.SEEK_STEP_MS)
                actionForward -> playerManager.seekBy(PipActions.SEEK_STEP_MS)
            }
        }
    }

    private fun registerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(actionPlayPause)
            addAction(actionRewind)
            addAction(actionForward)
        }
        ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    private fun remoteAction(action: PipAction): RemoteAction {
        val (iconRes, titleRes, intentAction, code) = when (action) {
            PipAction.REWIND -> Quad(R.drawable.ic_pip_rewind, R.string.pip_action_rewind, actionRewind, 1)
            PipAction.FORWARD -> Quad(R.drawable.ic_pip_forward, R.string.pip_action_forward, actionForward, 2)
            PipAction.PLAY_PAUSE -> if (isPlaying) {
                Quad(R.drawable.ic_pip_pause, R.string.pip_action_pause, actionPlayPause, 0)
            } else {
                Quad(R.drawable.ic_pip_play, R.string.pip_action_play, actionPlayPause, 0)
            }
        }
        val title = activity.getString(titleRes)
        val pending = PendingIntent.getBroadcast(
            activity, code, Intent(intentAction).setPackage(activity.packageName), PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteAction(Icon.createWithResource(activity, iconRes), title, title, pending)
    }

    private data class Quad(val icon: Int, val title: Int, val action: String, val code: Int)

    fun start(scope: CoroutineScope) {
        scope.launch {
            registerReceiver()
            combine(pipState.playerVisible, playerManager.state, pipState.aspectRatio) { visible, state, aspect ->
                PipUiState(
                    PipLogic.eligible(visible, state.request != null, state.isPlaying, state.isBuffering),
                    state.request != null, aspect, state.isPlaying, state.isLive,
                )
            }.distinctUntilChanged().collect { (eligible, hasMedia, aspect, playing, live) ->
                isPlaying = playing
                isLive = live
                autoEnterPref = runCatching { autoEnterEnabled() }.getOrDefault(true)
                autoEnter = eligible && autoEnterPref
                applyParams(aspect)
                if (hasMedia) connectSession()
            }
        }
        scope.launch {
            pipState.enterRequests.drop(1).collect { enter() }
        }
    }

    private data class PipUiState(
        val eligible: Boolean,
        val hasMedia: Boolean,
        val aspect: Pair<Int, Int>,
        val playing: Boolean,
        val live: Boolean,
    )

    private fun params(aspect: Pair<Int, Int>, withActions: Boolean = true): PictureInPictureParams {
        val (w, h) = aspect
        // Android erlaubt nur Seitenverhältnisse zwischen 1:2,39 und 2,39:1.
        val ratio = Rational(w, h).let { r ->
            val value = r.toFloat()
            when {
                value > 2.39f -> Rational(239, 100)
                value < 1 / 2.39f -> Rational(100, 239)
                else -> r
            }
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .apply { if (withActions) setActions(PipActions.forState(isPlaying, isLive).map(::remoteAction)) }
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter).setSeamlessResizeEnabled(true) }
            .build()
    }

    private fun applyParams(aspect: Pair<Int, Int>) {
        // Schlägt das Setzen mit Aktionen fehl (z. B. Icon/Aktionsanzahl), ohne Aktionen erneut versuchen –
        // sonst bliebe Auto-Enter dauerhaft aus.
        runCatching { activity.setPictureInPictureParams(params(aspect)) }.onFailure {
            runCatching { activity.setPictureInPictureParams(params(aspect, withActions = false)) }
        }
    }

    fun enter() {
        if (playerManager.state.value.request == null) return
        runCatching { activity.enterPictureInPictureMode(params(pipState.aspectRatio.value)) }.onFailure {
            runCatching { activity.enterPictureInPictureMode(params(pipState.aspectRatio.value, withActions = false)) }
        }
    }

    /**
     * Android 10/11 kennen kein Auto-Enter; ab Android 12 dient dies als Fallback, falls Auto-Enter nicht greift
     * (Parameter zu spät gesetzt, Hersteller-Abweichung). Der Zustand wird live gelesen, nicht aus dem Cache.
     */
    fun onUserLeaveHint() {
        if (activity.isInPictureInPictureMode) return
        val state = playerManager.state.value
        val eligible = PipLogic.eligible(pipState.playerVisible.value, state.request != null, state.isPlaying, state.isBuffering)
        if (eligible && autoEnterPref) enter()
    }

    private fun connectSession() {
        if (controllerFuture != null) return
        val token = SessionToken(activity, ComponentName(activity, C0rePlaybackService::class.java))
        controllerFuture = MediaController.Builder(activity, token).buildAsync()
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { activity.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }
}
