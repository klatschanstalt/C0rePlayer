package com.c0replayer.feature.playerui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.player.engine.PlaybackRequest
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.feature.playerui.components.OverlayActions
import com.c0replayer.feature.playerui.components.PlaybackSheetActions
import com.c0replayer.feature.playerui.components.PlaybackSheetContent
import com.c0replayer.feature.playerui.components.PlayerOverlay
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Interaktions-Tests des Player-Overlays (Play/Pause, Tracks) und des Wiedergabe-Menues (Geschwindigkeit). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayerInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int, vararg args: Any): String =
        ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

    private fun themed(content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.DARK, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                content()
            }
        }
    }

    private fun overlay(isPlaying: Boolean, actions: OverlayActions) = themed {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            PlayerOverlay(
                playback = PlayerUiState(
                    request = PlaybackRequest(url = "https://media.example.invalid/movie.mp4", title = "Sample Movie", isLive = false),
                    isPlaying = isPlaying,
                    positionMs = 1_000,
                    durationMs = 5_400_000,
                ),
                title = "Sample Movie",
                subtitle = null,
                nowProgram = null,
                nextProgram = null,
                nowMs = 0,
                seekIncrementMs = 10_000,
                aspectLabel = "Fit",
                castAvailable = false,
                isCasting = false,
                actions = actions,
                animated = false,
            )
        }
    }

    private fun actions(onTogglePlay: () -> Unit = {}, onOpenTracks: () -> Unit = {}) = OverlayActions(
        onBack = {},
        onTogglePlay = onTogglePlay,
        onSeekBy = {},
        onSeekTo = {},
        onOpenTracks = onOpenTracks,
        onOpenAudioDelay = {},
        onCycleAspect = {},
        onEnterPip = {},
        onOpenMultiView = {},
        onInteraction = {},
    )

    @Test
    fun playPauseClick_invokesToggle() {
        var toggled = 0
        overlay(isPlaying = true, actions = actions(onTogglePlay = { toggled++ }))
        composeRule.onNode(hasContentDescription(string(R.string.playerui_pause))).assertIsDisplayed().performClick()
        assertThat(toggled).isEqualTo(1)
    }

    @Test
    fun pausedState_showsPlayAction() {
        overlay(isPlaying = false, actions = actions())
        composeRule.onNode(hasContentDescription(string(R.string.playerui_play))).assertIsDisplayed()
    }

    @Test
    fun tracksButton_invokesCallback() {
        var opened = 0
        overlay(isPlaying = true, actions = actions(onOpenTracks = { opened++ }))
        composeRule.onNode(hasContentDescription(string(R.string.playerui_tracks))).performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun playbackSheet_showsMenu_andSpeedClickReportsSpeed() {
        val speeds = mutableListOf<Float>()
        themed {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                PlaybackSheetContent(
                    playback = PlayerUiState(
                        request = PlaybackRequest(url = "https://media.example.invalid/movie.mp4", title = "Sample Movie", isLive = false),
                        isPlaying = true,
                    ),
                    zoomed = false,
                    statsVisible = false,
                    nowMs = 0L,
                    actions = PlaybackSheetActions(
                        onSelectQuality = {},
                        onSelectSpeed = { speeds += it },
                        onStartSleepTimer = {},
                        onSleepAtEndOfItem = {},
                        onCancelSleepTimer = {},
                        onResetZoom = {},
                    ),
                )
            }
        }
        composeRule.onNodeWithText(string(R.string.playerui_sleep_timer)).assertIsDisplayed() // Menütitel steht seit dem Redesign im GlassBottomSheet-Rahmen
        composeRule.onNodeWithText(string(R.string.playerui_speed_value, "2")).performClick()
        assertThat(speeds).containsExactly(2f)
    }
}
