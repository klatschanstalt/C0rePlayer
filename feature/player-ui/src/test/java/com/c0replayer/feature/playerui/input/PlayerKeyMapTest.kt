package com.c0replayer.feature.playerui.input

import android.view.KeyEvent
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlayerKeyMapTest {

    private val vod = PlayerKeyContext(canSeek = true, canZap = false, controlsFocused = false, seekIncrementMs = 10_000)
    private val live = PlayerKeyContext(canSeek = false, canZap = true, controlsFocused = false, seekIncrementMs = 10_000)

    @Test
    fun mediaKeys_alwaysHandled_evenWhenControlsFocused() {
        val focused = vod.copy(controlsFocused = true)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, focused)).isEqualTo(PlayerKeyAction.TogglePlayPause)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_PLAY, focused)).isEqualTo(PlayerKeyAction.Play)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_PAUSE, focused)).isEqualTo(PlayerKeyAction.Pause)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, focused)).isEqualTo(PlayerKeyAction.SeekBy(10_000))
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_REWIND, focused)).isEqualTo(PlayerKeyAction.SeekBy(-10_000))
    }

    @Test
    fun vod_dpadLeftRight_seeksBySeekIncrement() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_LEFT, vod)).isEqualTo(PlayerKeyAction.SeekBy(-10_000))
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_RIGHT, vod)).isEqualTo(PlayerKeyAction.SeekBy(10_000))
        val custom = vod.copy(seekIncrementMs = 30_000)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_RIGHT, custom)).isEqualTo(PlayerKeyAction.SeekBy(30_000))
    }

    @Test
    fun vod_dpadUpDownAndCenter_focusControls() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_UP, vod)).isEqualTo(PlayerKeyAction.FocusControls)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_DOWN, vod)).isEqualTo(PlayerKeyAction.FocusControls)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_CENTER, vod)).isEqualTo(PlayerKeyAction.FocusControls)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_ENTER, vod)).isEqualTo(PlayerKeyAction.FocusControls)
    }

    @Test
    fun live_dpadUpDown_andChannelKeys_zap() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_UP, live)).isEqualTo(PlayerKeyAction.Zap(1))
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_DOWN, live)).isEqualTo(PlayerKeyAction.Zap(-1))
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_CHANNEL_UP, live)).isEqualTo(PlayerKeyAction.Zap(1))
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_CHANNEL_DOWN, live)).isEqualTo(PlayerKeyAction.Zap(-1))
        // Kanaltasten wirken auch bei fokussiertem Overlay.
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_CHANNEL_UP, live.copy(controlsFocused = true))).isEqualTo(PlayerKeyAction.Zap(1))
    }

    @Test
    fun live_dpadLeftRight_showControlsInsteadOfSeeking() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_LEFT, live)).isEqualTo(PlayerKeyAction.FocusControls)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_RIGHT, live)).isEqualTo(PlayerKeyAction.FocusControls)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, live)).isEqualTo(PlayerKeyAction.ShowOverlay)
    }

    @Test
    fun liveWithoutChannelList_channelKeysOnlyShowOverlay() {
        val noZap = live.copy(canZap = false)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_CHANNEL_UP, noZap)).isEqualTo(PlayerKeyAction.ShowOverlay)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_UP, noZap)).isEqualTo(PlayerKeyAction.FocusControls)
    }

    @Test
    fun controlsFocused_navigationKeysBelongToFocusSystem() {
        val focused = vod.copy(controlsFocused = true)
        listOf(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
        ).forEach { assertThat(PlayerKeyMap.map(it, focused)).isNull() }
    }

    @Test
    fun backVolumeAndUnknownKeys_areNotConsumed() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_BACK, vod)).isNull()
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_VOLUME_UP, vod)).isNull()
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_A, live)).isNull()
    }

    @Test
    fun tinySeekIncrement_isClampedToOneSecond() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_DPAD_RIGHT, vod.copy(seekIncrementMs = 0))).isEqualTo(PlayerKeyAction.SeekBy(1_000))
    }

    @Test
    fun lastChannelKey_recallsOnLive_andOnlyShowsOverlayOtherwise() {
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_LAST_CHANNEL, live)).isEqualTo(PlayerKeyAction.RecallLastChannel)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_LAST_CHANNEL, live.copy(controlsFocused = true))).isEqualTo(PlayerKeyAction.RecallLastChannel)
        assertThat(PlayerKeyMap.map(KeyEvent.KEYCODE_LAST_CHANNEL, vod)).isEqualTo(PlayerKeyAction.ShowOverlay)
    }
}
