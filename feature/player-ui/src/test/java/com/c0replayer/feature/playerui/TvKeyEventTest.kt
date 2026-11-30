package com.c0replayer.feature.playerui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.c0replayer.feature.playerui.input.PlayerKeyAction
import com.c0replayer.feature.playerui.input.PlayerKeyContext
import com.c0replayer.feature.playerui.input.PlayerKeyMap
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Key-Event-Tests (Fernbedienung/D-Pad): Compose-Key-Events -> [PlayerKeyMap] -> Callback sowie Fokusnavigation
 * in einem TV-Raster. Die Harness bildet die Verdrahtung aus PlayerScreen nach (onPreviewKeyEvent + PlayerKeyMap),
 * weil PlayerScreen ein Hilt-ViewModel braucht. Einschraenkung: Fokus-Assertions laufen unter Robolectric nach
 * waitForIdle; Richtungsfokus nutzt die Standard-Fokussuche von Compose.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvKeyEventTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val live = PlayerKeyContext(canSeek = false, canZap = true, controlsFocused = false)
    private val vod = PlayerKeyContext(canSeek = true, canZap = false, controlsFocused = false)

    private class Calls {
        val actions = mutableListOf<PlayerKeyAction>()
    }

    @Composable
    private fun KeyHarness(context: PlayerKeyContext, calls: Calls) {
        val focus = remember { FocusRequester() }
        Box(
            Modifier
                .size(100.dp)
                .testTag("player")
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val action = PlayerKeyMap.map(event.nativeKeyEvent.keyCode, context)
                    if (action != null) calls.actions += action
                    action != null
                }
                .focusable(),
        )
        LaunchedEffect(Unit) { focus.requestFocus() }
    }

    /** Drueckt die Tasten nacheinander in EINER Komposition (setContent darf pro Test nur einmal laufen). */
    private fun press(context: PlayerKeyContext, keys: List<Key>): List<PlayerKeyAction> {
        val calls = Calls()
        composeRule.setContent { KeyHarness(context, calls) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player").assertIsFocused()
        keys.forEach { key ->
            composeRule.onRoot().performKeyInput { pressKey(key) }
            composeRule.waitForIdle()
        }
        return calls.actions
    }

    @Test
    fun mediaPlayPause_togglesPlay() {
        assertThat(press(live, listOf(Key.MediaPlayPause))).containsExactly(PlayerKeyAction.TogglePlayPause)
    }

    @Test
    fun dpadCenter_focusesControls() {
        assertThat(press(live, listOf(Key.DirectionCenter))).containsExactly(PlayerKeyAction.FocusControls)
    }

    @Test
    fun live_channelUpDown_zap() {
        assertThat(press(live, listOf(Key.ChannelUp, Key.ChannelDown)))
            .containsExactly(PlayerKeyAction.Zap(1), PlayerKeyAction.Zap(-1)).inOrder()
    }

    @Test
    fun live_dpadUpDown_zapInQuickMode() {
        assertThat(press(live, listOf(Key.DirectionUp, Key.DirectionDown)))
            .containsExactly(PlayerKeyAction.Zap(1), PlayerKeyAction.Zap(-1)).inOrder()
    }

    @Test
    fun lastChannel_recalls() {
        assertThat(press(live, listOf(Key.LastChannel))).containsExactly(PlayerKeyAction.RecallLastChannel)
    }

    @Test
    fun vod_dpadRight_seeks() {
        assertThat(press(vod, listOf(Key.DirectionRight))).containsExactly(PlayerKeyAction.SeekBy(10_000L))
    }

    @Test
    fun keyMap_controlsFocused_leavesDpadToFocusSystem() {
        val focused = live.copy(controlsFocused = true)
        assertThat(PlayerKeyMap.map(AndroidKeyEvent.KEYCODE_DPAD_DOWN, focused)).isNull()
        assertThat(PlayerKeyMap.map(AndroidKeyEvent.KEYCODE_DPAD_CENTER, focused)).isNull()
        assertThat(PlayerKeyMap.map(AndroidKeyEvent.KEYCODE_LAST_CHANNEL, focused))
            .isEqualTo(PlayerKeyAction.RecallLastChannel)
    }

    @Test
    fun grid_startFocusAndDpadNavigation() {
        composeRule.setContent {
            val first = remember { FocusRequester() }
            Column {
                Row {
                    Box(Modifier.size(80.dp).testTag("a").focusRequester(first).focusable())
                    Box(Modifier.size(80.dp).testTag("b").focusable())
                }
                Row {
                    Box(Modifier.size(80.dp).testTag("c").focusable())
                    Box(Modifier.size(80.dp).testTag("d").focusable())
                }
            }
            LaunchedEffect(Unit) { first.requestFocus() }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("a").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("b").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("d").assertIsFocused()
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun enterOnFocusedItem_triggersClick() {
        var clicks = 0
        composeRule.setContent {
            val fr = remember { FocusRequester() }
            // Wie auf Android TV: Tastatur-/D-Pad-Eingabemodus, in dem clickable fokussierbar ist.
            val inputMode = androidx.compose.ui.platform.LocalInputModeManager.current
            Box(Modifier.size(80.dp).testTag("item").focusRequester(fr).clickable { clicks++ })
            LaunchedEffect(Unit) {
                inputMode.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
                fr.requestFocus()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("item").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertThat(clicks).isEqualTo(1)
    }
}
