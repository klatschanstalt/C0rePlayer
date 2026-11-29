package com.c0replayer.core.player.pip

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gemeinsamer PiP-Zustand zwischen Activity (`:app-mobile`) und Player-Oberfläche (`:feature:player-ui`).
 * - Die Player-UI meldet über [setPlayerVisible], ob gerade der Vollbild-Player angezeigt wird.
 * - Die Activity meldet über [setInPictureInPicture], ob das Fenster im PiP-Modus ist (Steuerelemente ausblenden).
 */
@Singleton
class PictureInPictureState @Inject constructor() {
    private val _inPip = MutableStateFlow(false)
    val inPictureInPicture: StateFlow<Boolean> = _inPip.asStateFlow()

    private val _playerVisible = MutableStateFlow(false)
    val playerVisible: StateFlow<Boolean> = _playerVisible.asStateFlow()

    /** Seitenverhältnis des aktuellen Videos für die PiP-Fenstergröße (Breite, Höhe). */
    private val _aspect = MutableStateFlow(16 to 9)
    val aspectRatio: StateFlow<Pair<Int, Int>> = _aspect.asStateFlow()

    /** Wird von der Player-UI gesetzt, wenn der Benutzer PiP explizit per Button anfordert. */
    private val _requests = MutableStateFlow(0)
    val enterRequests: StateFlow<Int> = _requests.asStateFlow()

    fun setInPictureInPicture(value: Boolean) { _inPip.value = value }
    fun setPlayerVisible(value: Boolean) { _playerVisible.value = value }
    fun setAspectRatio(width: Int, height: Int) {
        if (width > 0 && height > 0) _aspect.value = width to height
    }
    fun requestEnter() { _requests.value += 1 }
}
