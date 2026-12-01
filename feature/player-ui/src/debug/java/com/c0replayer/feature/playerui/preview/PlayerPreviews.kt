package com.c0replayer.feature.playerui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.c0replayer.core.designsystem.component.GlassSheetFrame
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.player.engine.PlaybackRequest
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.core.player.engine.VideoQualityOption
import com.c0replayer.feature.playerui.R
import com.c0replayer.feature.playerui.components.OverlayActions
import com.c0replayer.feature.playerui.components.PlaybackSheetActions
import com.c0replayer.feature.playerui.components.PlaybackSheetContent
import com.c0replayer.feature.playerui.components.PlayerOverlay

private val noActions = OverlayActions(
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

private val noSheetActions = PlaybackSheetActions(
    onSelectQuality = {},
    onSelectSpeed = {},
    onStartSleepTimer = {},
    onSleepAtEndOfItem = {},
    onCancelSleepTimer = {},
    onResetZoom = {},
)

private const val LIVE_START = 1_700_000_000_000L

@Composable
private fun VodOverlay() {
    PlayerOverlay(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/movie.mp4", title = "Sample Movie", subtitle = "2026 - Drama", isLive = false),
            isPlaying = true,
            positionMs = 1_234_000,
            durationMs = 5_400_000,
        ),
        title = "Sample Movie",
        subtitle = "2026 - Drama",
        nowProgram = null,
        nextProgram = null,
        nowMs = 0,
        seekIncrementMs = 10_000,
        aspectLabel = "Fit",
        castAvailable = false,
        isCasting = false,
        actions = noActions,
        animated = false,
    )
}

@Composable
private fun LiveOverlay() {
    PlayerOverlay(
        playback = PlayerUiState(
            request = PlaybackRequest(url = "https://media.example.invalid/live.m3u8", title = "Sample Channel HD", isLive = true),
            isPlaying = true,
        ),
        title = "Sample Channel HD",
        subtitle = null,
        nowProgram = EpgProgram(sourceId = 1, epgChannelId = "sample", startMs = LIVE_START, endMs = LIVE_START + 3_600_000, title = "Evening News"),
        nextProgram = EpgProgram(sourceId = 1, epgChannelId = "sample", startMs = LIVE_START + 3_600_000, endMs = LIVE_START + 7_200_000, title = "Late Movie"),
        nowMs = LIVE_START + 1_800_000,
        seekIncrementMs = 10_000,
        aspectLabel = "Fit",
        castAvailable = false,
        isCasting = false,
        actions = noActions.copy(onZap = {}),
        animated = false,
    )
}

@Composable
private fun BlackBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
}

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun PlayerVodOverlayDevicesPreview() = C0rePreviewTheme { BlackBox { VodOverlay() } }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun PlayerLiveOverlayLocaleFontPreview() = C0rePreviewTheme { BlackBox { LiveOverlay() } }

@Preview(name = "live-landscape", device = "spec:width=891dp,height=411dp,dpi=420", showBackground = true)
@Composable
fun PlayerLiveOverlayLandscapePreview() = C0rePreviewTheme { BlackBox { LiveOverlay() } }

@C0reThemePreviews
@Composable
fun PlayerPlaybackSheetPreview() = C0rePreviewTheme {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GlassSheetFrame(title = { Text(stringResource(R.string.playerui_playback_menu)) }) {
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
                actions = noSheetActions.copy(onToggleStats = {}),
            )
        }
    }
}
