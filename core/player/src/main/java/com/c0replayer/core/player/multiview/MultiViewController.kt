package com.c0replayer.core.player.multiview

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.player.engine.PlayerFactory
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

data class MultiViewSlot(
    val index: Int,
    val title: String,
    val url: String,
    val plan: SlotPlan,
    val player: ExoPlayer,
)

data class MultiViewState(
    val slots: List<MultiViewSlot?> = List(MultiViewPlanner.MAX_SLOTS) { null },
    val audioFocusSlot: Int = 0,
    val lastRejection: String? = null,
) {
    val activeCount: Int get() = slots.count { it != null }
}

/**
 * Bis zu 4 gleichzeitige Live-Streams (2x2-Raster). Vor jedem neuen Slot wird über [MultiViewPlanner]
 * (basierend auf [android.media.MediaCodecList]) geprüft, ob ein Hardware-Decoder frei ist; sonst wird auf
 * Software-Decoding bzw. niedrigere Bitraten ausgewichen. Ton kommt immer nur aus dem fokussierten Slot.
 */
@UnstableApi
@Singleton
class MultiViewController @Inject constructor(
    private val factory: PlayerFactory,
    private val preferences: UserPreferencesRepository,
) {
    private val planner by lazy { MultiViewPlanner(MediaCodecDecoderInventory.shared) }

    private val _state = MutableStateFlow(MultiViewState())
    val state: StateFlow<MultiViewState> = _state.asStateFlow()

    /** @return `true`, wenn der Slot geöffnet werden konnte. */
    suspend fun open(slot: Int, title: String, url: String, userAgent: String? = null, referrer: String? = null): Boolean {
        close(slot)
        val current = _state.value
        val hardwareInUse = current.slots.count { it != null && it.index != 0 && it.plan.decoder == DecoderPreference.HARDWARE }
        val plan = planner.plan(slot, hardwareInUse, totalSlots = current.activeCount + 1)
        if (plan == null) {
            _state.value = current.copy(lastRejection = "Kein freier Decoder für Slot ${slot + 1}")
            return false
        }
        val settings = preferences.playerSettings.first()
        val built = factory.build(settings, isLive = { true }, slotPlan = plan, userAgent = userAgent, referrer = referrer)
        built.player.apply {
            setMediaItem(MediaItem.fromUri(url))
            volume = if (slot == current.audioFocusSlot) 1f else 0f
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            prepare()
            playWhenReady = true
        }
        val slots = current.slots.toMutableList()
        slots[slot] = MultiViewSlot(slot, title, url, plan, built.player)
        _state.value = current.copy(slots = slots, lastRejection = null)
        return true
    }

    fun focusAudio(slot: Int) {
        val current = _state.value
        current.slots.forEach { it?.player?.volume = if (it?.index == slot) 1f else 0f }
        _state.value = current.copy(audioFocusSlot = slot)
    }

    fun close(slot: Int) {
        val current = _state.value
        val existing = current.slots.getOrNull(slot) ?: return
        existing.player.release()
        val slots = current.slots.toMutableList()
        slots[slot] = null
        _state.value = current.copy(slots = slots)
    }

    fun pauseAll() = _state.value.slots.forEach { it?.player?.pause() }
    fun resumeAll() = _state.value.slots.forEach { it?.player?.play() }

    fun releaseAll() {
        _state.value.slots.forEach { it?.player?.release() }
        _state.value = MultiViewState()
    }
}
