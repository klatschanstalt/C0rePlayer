package com.c0replayer.feature.home

import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.c0replayer.core.data.source.SourceSummary
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.GlassSheetFrame
import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Startseite mit Fake-State in Phone/Tablet/TV × Hell/Dunkel; dazu Willkommens- und Fehlerzustand. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class HomeScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun home_phone_light() = home("phone", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun home_phone_dark() = home("phone", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun home_tablet_light() = home("tablet", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun home_tablet_dark() = home("tablet", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun home_tv_light() = home("tv", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun home_tv_dark() = home("tv", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun welcome_phone_light() = shot("welcome", "phone", ShotTheme.LIGHT, HomeUiState(isLoading = false, hasSources = false))

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun welcome_tv_dark() = shot("welcome", "tv", ShotTheme.DARK, HomeUiState(isLoading = false, hasSources = false))

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun error_phone_dark() = shot("error", "phone", ShotTheme.DARK, HomeUiState(isLoading = false, isError = true))

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun playlistsSheet_phone_dark() = composeRule.captureScreen("playlists_sheet", "phone", ShotTheme.DARK) {
        GlassSheetFrame(title = { Text(stringResource(R.string.home_playlists_title), style = MaterialTheme.typography.headlineSmall) }) {
            PlaylistsSheetContent(sources = listOf(sampleSource), activeSourceId = sampleSource.id, onSelect = {}, onInfo = {}, onAdd = {}, onDismiss = {})
        }
    }

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun playlistDetailSheet_phone_dark() = composeRule.captureScreen("playlist_detail_sheet", "phone", ShotTheme.DARK) {
        GlassSheetFrame(title = { Text(sampleSource.name, style = MaterialTheme.typography.headlineSmall) }) {
            PlaylistDetailSheetContent(source = sampleSource, onReload = {}, onManage = {})
        }
    }

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun syncSheet_phone_dark() = composeRule.captureScreen("sync_sheet", "phone", ShotTheme.DARK) {
        GlassSheetFrame(title = { Text(stringResource(R.string.home_sync_title), style = MaterialTheme.typography.headlineSmall) }) {
            SyncSheetContent(
                sourceId = sampleSource.id,
                status = SyncStatus.Running(sampleSource.id, sampleSource.name, SyncPhase.CHANNELS, 120),
                onDone = {},
            )
        }
    }

    private val sampleSource = SourceSummary(
        id = 1, name = "Sample Playlist", type = "M3U", lastSyncMs = 1_800_000_000_000L,
        channelCount = 120, movieCount = 40, seriesCount = 12,
    )

    private fun home(size: String, theme: ShotTheme) = shot("home", size, theme, HomeFakes.content)

    private fun shot(screen: String, size: String, theme: ShotTheme, state: HomeUiState) =
        composeRule.captureScreen(screen, size, theme) {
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
}

/** Neutrale Testdaten ohne echte Sender, Titel oder URLs. */
private object HomeFakes {
    private const val NOW = 1_800_000_000_000L
    private const val HOUR = 3_600_000L

    private fun channel(id: Long, name: String) =
        Channel(id = id, sourceId = 1, remoteId = "c$id", name = name, streamUrl = "https://example.invalid/$id.ts")

    private fun event(id: Long, channel: Channel, title: String, start: Long, end: Long) = ChannelProgram(
        channel = channel,
        program = EpgProgram(id = id, sourceId = 1, epgChannelId = "c${channel.id}", startMs = start, endMs = end, title = title, isSportEvent = true),
    )

    private val sport = channel(1, "Sample Sport HD")
    private val news = channel(2, "Second Channel")

    val content = HomeUiState(
        isLoading = false,
        hasSources = true,
        nowMs = NOW,
        continueWatching = listOf(
            WatchProgress("movie:1", ProgressType.MOVIE, 1, "Sample Movie", null, "https://example.invalid/1", 1_200_000, 6_000_000, 0),
            WatchProgress("episode:2", ProgressType.EPISODE, 2, "Sample Series · S01E02", null, "https://example.invalid/2", 600_000, 2_700_000, 0),
        ),
        liveEvents = listOf(event(10, sport, "Final match live", NOW - HOUR, NOW + HOUR)),
        upcomingEvents = listOf(event(11, news, "Evening race", NOW + 2 * HOUR, NOW + 4 * HOUR)),
        favorites = listOf(sport, news),
        newMovies = (1L..8L).map { VodItem(id = it, sourceId = 1, remoteId = "m$it", kind = ContentKind.MOVIE, title = "Sample Movie $it", year = 2026) },
        newSeries = (1L..6L).map { VodItem(id = 100 + it, sourceId = 1, remoteId = "s$it", kind = ContentKind.SERIES, title = "Sample Series $it") },
    )
}
