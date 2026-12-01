package com.c0replayer.feature.playerui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.player.engine.PlaybackRequest
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.feature.playerui.components.OverlayActions
import com.c0replayer.feature.playerui.components.PlayerOverlay
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Player-Overlay (VOD und Live) auf schwarzem Hintergrund in Phone/Tablet/TV × LIGHT/DARK.
 * Bilder entstehen nur mit `recordRoborazziDebug`; sonst wird nur gerendert. Glas im Fallback (glassEnabled = false).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PlayerOverlayScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = PHONE) fun vod_phone_light() = capture("overlay-vod", "phone", dark = false) { VodOverlay() }
    @Test @Config(qualifiers = PHONE) fun vod_phone_dark() = capture("overlay-vod", "phone", dark = true) { VodOverlay() }
    @Test @Config(qualifiers = TABLET) fun vod_tablet_light() = capture("overlay-vod", "tablet", dark = false) { VodOverlay() }
    @Test @Config(qualifiers = TABLET) fun vod_tablet_dark() = capture("overlay-vod", "tablet", dark = true) { VodOverlay() }
    @Test @Config(qualifiers = TV) fun vod_tv_light() = capture("overlay-vod", "tv", dark = false) { VodOverlay() }
    @Test @Config(qualifiers = TV) fun vod_tv_dark() = capture("overlay-vod", "tv", dark = true) { VodOverlay() }

    @Test @Config(qualifiers = PHONE) fun live_phone_light() = capture("overlay-live", "phone", dark = false) { LiveOverlay() }
    @Test @Config(qualifiers = PHONE) fun live_phone_dark() = capture("overlay-live", "phone", dark = true) { LiveOverlay() }
    @Test @Config(qualifiers = TABLET) fun live_tablet_light() = capture("overlay-live", "tablet", dark = false) { LiveOverlay() }
    @Test @Config(qualifiers = TABLET) fun live_tablet_dark() = capture("overlay-live", "tablet", dark = true) { LiveOverlay() }
    @Test @Config(qualifiers = TV) fun live_tv_light() = capture("overlay-live", "tv", dark = false) { LiveOverlay() }
    @Test @Config(qualifiers = TV) fun live_tv_dark() = capture("overlay-live", "tv", dark = true) { LiveOverlay() }

    private fun capture(screen: String, size: String, dark: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
            }
        }
        val theme = if (dark) "dark" else "light"
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/playerui_${screen}_${size}_$theme.png")
    }

    private companion object {
        const val PHONE = "w411dp-h891dp-xxhdpi"
        const val TABLET = "w1280dp-h800dp-xhdpi"
        const val TV = "w960dp-h540dp-television-xhdpi"
    }
}

private val NoActions = OverlayActions(
    onBack = {},
    onTogglePlay = {},
    onSeekBy = {},
    onSeekTo = {},
    onOpenTracks = {},
    onOpenAudioDelay = {},
    onCycleAspect = {},
    onEnterPip = {},
    onOpenMultiView = {},
    onInteraction = {},
)

@Composable
private fun VodOverlay() {
    PlayerOverlay(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/movie.mp4", title = "Sample Movie", subtitle = "2026 · Drama", isLive = false),
            isPlaying = true,
            positionMs = 1_234_000,
            durationMs = 5_400_000,
        ),
        title = "Sample Movie",
        subtitle = "2026 · Drama",
        nowProgram = null,
        nextProgram = null,
        nowMs = 0,
        seekIncrementMs = 10_000,
        aspectLabel = "Fit",
        castAvailable = false,
        isCasting = false,
        actions = NoActions,
        animated = false,
    )
}

@Composable
private fun LiveOverlay() {
    val start = 1_700_000_000_000L
    PlayerOverlay(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/live.m3u8", title = "Sample Channel HD", isLive = true),
            isPlaying = true,
        ),
        title = "Sample Channel HD",
        subtitle = null,
        nowProgram = EpgProgram(sourceId = 1, epgChannelId = "sample", startMs = start, endMs = start + 3_600_000, title = "Evening News"),
        nextProgram = EpgProgram(sourceId = 1, epgChannelId = "sample", startMs = start + 3_600_000, endMs = start + 7_200_000, title = "Late Movie"),
        nowMs = start + 1_800_000,
        seekIncrementMs = 10_000,
        aspectLabel = "Fit",
        castAvailable = false,
        isCasting = false,
        actions = NoActions.copy(onZap = {}),
        animated = false,
    )
}
