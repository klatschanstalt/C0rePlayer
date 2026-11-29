package com.c0replayer.mobile

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.os.Build
import android.util.Rational
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.c0replayer.core.player.pip.PictureInPictureState
import com.c0replayer.core.player.service.C0rePlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Systemweites Picture-in-Picture für den Vollbild-Player:
 * - Android 12+: Auto-Enter über [PictureInPictureParams.Builder.setAutoEnterEnabled], solange der Player sichtbar ist und spielt.
 * - Android 10/11: manueller Wechsel in [onUserLeaveHint].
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

    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(pipState.playerVisible, playerManager.state, pipState.aspectRatio) { visible, state, aspect ->
                Triple(visible && state.request != null && state.isPlaying, state.request != null, aspect)
            }.distinctUntilChanged().collect { (eligible, hasMedia, aspect) ->
                autoEnter = eligible && autoEnterEnabled()
                applyParams(aspect)
                if (hasMedia) connectSession()
            }
        }
        scope.launch {
            pipState.enterRequests.drop(1).collect { enter() }
        }
    }

    private fun params(aspect: Pair<Int, Int>): PictureInPictureParams {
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
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter).setSeamlessResizeEnabled(true) }
            .build()
    }

    private fun applyParams(aspect: Pair<Int, Int>) {
        runCatching { activity.setPictureInPictureParams(params(aspect)) }
    }

    fun enter() {
        if (playerManager.state.value.request == null) return
        runCatching { activity.enterPictureInPictureMode(params(pipState.aspectRatio.value)) }
    }

    /** Android 10/11 kennen kein Auto-Enter – dort beim Verlassen der App manuell wechseln. */
    fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && autoEnter) enter()
    }

    private fun connectSession() {
        if (controllerFuture != null) return
        val token = SessionToken(activity, ComponentName(activity, C0rePlaybackService::class.java))
        controllerFuture = MediaController.Builder(activity, token).buildAsync()
    }

    fun release() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }
}
