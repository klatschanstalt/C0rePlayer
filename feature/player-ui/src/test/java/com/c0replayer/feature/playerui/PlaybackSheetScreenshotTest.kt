package com.c0replayer.feature.playerui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.designsystem.component.GlassSheetFrame
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.player.engine.PlaybackRequest
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.core.player.engine.VideoQualityOption
import com.c0replayer.feature.playerui.components.PlaybackSheetActions
import com.c0replayer.feature.playerui.components.PlaybackSheetContent
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Inhalt des Wiedergabe-Menüs (ohne ModalBottomSheet) in LIGHT/DARK; Bilder nur mit `recordRoborazziDebug`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PlaybackSheetScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test fun vod_light() = capture("playback-vod", dark = false) { VodSheet() }
    @Test fun vod_dark() = capture("playback-vod", dark = true) { VodSheet() }
    @Test fun live_light() = capture("playback-live", dark = false) { LiveSheet() }
    @Test fun live_dark() = capture("playback-live", dark = true) { LiveSheet() }

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    GlassSheetFrame(title = { Text(stringResource(R.string.playerui_playback_menu)) }) { content() }
                }
            }
        }
        val theme = if (dark) "dark" else "light"
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/playerui_${name}_$theme.png")
    }
}

private val NoSheetActions = PlaybackSheetActions(
    onSelectQuality = {},
    onSelectSpeed = {},
    onStartSleepTimer = {},
    onSleepAtEndOfItem = {},
    onCancelSleepTimer = {},
    onResetZoom = {},
)

@Composable
private fun VodSheet() {
    PlaybackSheetContent(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/movie.mp4", title = "Sample Movie", isLive = false),
            isPlaying = true,
            videoQualities = listOf(
                VideoQualityOption(0, 0, 3840, 2160, 15_000_000, "2160p", isSelected = false),
                VideoQualityOption(0, 1, 1920, 1080, 6_000_000, "1080p", isSelected = true),
                VideoQualityOption(0, 2, 1280, 720, 3_000_000, "720p", isSelected = false),
            ),
            qualityAuto = false,
            playbackSpeed = 1.25f,
            sleepTimerEndsAtMs = 1_000_000L + 754_000L,
        ),
        zoomed = true,
        statsVisible = true,
        nowMs = 1_000_000L,
        actions = NoSheetActions.copy(onToggleStats = {}),
    )
}

@Composable
private fun LiveSheet() {
    PlaybackSheetContent(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/live.m3u8", title = "Sample Channel HD", isLive = true),
            isPlaying = true,
        ),
        zoomed = false,
        statsVisible = false,
        nowMs = 0L,
        actions = NoSheetActions,
    )
}
