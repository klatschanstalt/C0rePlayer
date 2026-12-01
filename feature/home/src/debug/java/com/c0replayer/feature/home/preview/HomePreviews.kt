package com.c0replayer.feature.home.preview

import androidx.compose.runtime.Composable
import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.feature.home.HomeContent
import com.c0replayer.feature.home.HomeUiState

// Deterministische Beispieldaten ohne echte Sender, Titel oder URLs (BYOC).
private const val NOW = 1_800_000_000_000L
private const val HOUR = 3_600_000L

private fun channel(id: Long, name: String) =
    Channel(id = id, sourceId = 1, remoteId = "c$id", name = name, streamUrl = "https://example.invalid/$id.ts")

private fun event(id: Long, channel: Channel, title: String, start: Long, end: Long) = ChannelProgram(
    channel = channel,
    program = EpgProgram(id = id, sourceId = 1, epgChannelId = "c${channel.id}", startMs = start, endMs = end, title = title, isSportEvent = true),
)

private val sportChannel = channel(1, "Sample Sport HD")
private val secondChannel = channel(2, "Second Channel")

private val contentState = HomeUiState(
    isLoading = false,
    hasSources = true,
    nowMs = NOW,
    continueWatching = listOf(
        WatchProgress("movie:1", ProgressType.MOVIE, 1, "Sample Movie", null, "https://example.invalid/1", 1_200_000, 6_000_000, 0),
        WatchProgress("episode:2", ProgressType.EPISODE, 2, "Sample Series · S01E02", null, "https://example.invalid/2", 600_000, 2_700_000, 0),
    ),
    liveEvents = listOf(event(10, sportChannel, "Final match live", NOW - HOUR, NOW + HOUR)),
    upcomingEvents = listOf(event(11, secondChannel, "Evening race", NOW + 2 * HOUR, NOW + 4 * HOUR)),
    favorites = listOf(sportChannel, secondChannel),
    newMovies = (1L..8L).map { VodItem(id = it, sourceId = 1, remoteId = "m$it", kind = ContentKind.MOVIE, title = "Sample Movie $it", year = 2026) },
    newSeries = (1L..6L).map { VodItem(id = 100 + it, sourceId = 1, remoteId = "s$it", kind = ContentKind.SERIES, title = "Sample Series $it") },
)

@Composable
private fun HomeFixture(state: HomeUiState) {
    HomeContent(
        state = state,
        onPlayChannel = {},
        onResume = {},
        onRemoveProgress = {},
        onOpenVod = {},
        onOpenSettings = {},
        onRetry = {},
        profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Sample Profile", isKids = false), onClick = {}) },
    )
}

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun HomeScreenPreview() = C0rePreviewTheme { HomeFixture(contentState) }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun HomeScreenLocaleFontPreview() = C0rePreviewTheme { HomeFixture(contentState) }

@C0reThemePreviews
@Composable
fun HomeWelcomePreview() = C0rePreviewTheme { HomeFixture(HomeUiState(isLoading = false, hasSources = false)) }

@C0reThemePreviews
@Composable
fun HomeErrorPreview() = C0rePreviewTheme { HomeFixture(HomeUiState(isLoading = false, isError = true)) }
