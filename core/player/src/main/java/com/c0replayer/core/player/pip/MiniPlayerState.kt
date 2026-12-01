package com.c0replayer.core.player.pip

import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.player.engine.C0rePlayerManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Zustand des In-App-Miniplayers: sichtbar, solange eine Wiedergabe läuft, der Vollbild-Player aber nicht
 * angezeigt wird. Gestoppt wird nur über [C0rePlayerManager.stop] (setzt die Anfrage zurück).
 */
@UnstableApi
@Singleton
class MiniPlayerState @Inject constructor(
    pipState: PictureInPictureState,
    manager: C0rePlayerManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    val miniPlayerVisible: StateFlow<Boolean> = combine(
        pipState.playerVisible,
        manager.state.map { it.request != null }.distinctUntilChanged(),
        pipState.inPictureInPicture,
    ) { visible, hasRequest, inPip -> PipLogic.miniPlayerVisible(visible, hasRequest, inPip) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _active = MutableStateFlow<PlaybackTarget?>(null)

    /** Ziel des zuletzt gestarteten Streams (für die Übernahme beim Wiederöffnen des Players). */
    val activeTarget: StateFlow<PlaybackTarget?> = _active.asStateFlow()

    fun setActiveTarget(target: PlaybackTarget?) { _active.value = target }
}
