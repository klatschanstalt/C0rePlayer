package com.c0replayer.feature.vod

import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Haupt-Screens des VOD-Moduls mit Fake-State in Phone/Tablet/TV × Hell/Dunkel. Ohne Bilder (BYOC),
 * ohne Endlos-Animationen (keine Lade-/Download-Fortschritte im unbestimmten Zustand).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class VodScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun browser_phone_light() = browser("phone", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun browser_phone_dark() = browser("phone", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun browser_tablet_light() = browser("tablet", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun browser_tablet_dark() = browser("tablet", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun browser_tv_light() = browser("tv", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun browser_tv_dark() = browser("tv", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun detail_phone_light() = detail("phone", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun detail_phone_dark() = detail("phone", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun detail_tablet_light() = detail("tablet", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun detail_tablet_dark() = detail("tablet", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun detail_tv_light() = detail("tv", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun detail_tv_dark() = detail("tv", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun downloads_phone_light() = downloads("phone", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun downloads_phone_dark() = downloads("phone", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun downloads_tablet_light() = downloads("tablet", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun downloads_tablet_dark() = downloads("tablet", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun downloads_tv_light() = downloads("tv", ShotTheme.LIGHT)

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun downloads_tv_dark() = downloads("tv", ShotTheme.DARK)

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun browserLocked_phone_light() = composeRule.captureScreen("browser-locked", "phone", ShotTheme.LIGHT) {
        BrowserFixture(VodFakes.browserState.copy(selection = VodSelection.InCategory(2), lockedCategoryIds = setOf(2)), emptyList())
    }

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun browserEmpty_phone_dark() = composeRule.captureScreen("browser-empty", "phone", ShotTheme.DARK) {
        BrowserFixture(VodBrowserUiState(isLoading = false), emptyList())
    }

    private fun browser(size: String, theme: ShotTheme) = composeRule.captureScreen("browser", size, theme) {
        BrowserFixture(VodFakes.browserState, VodFakes.movies)
    }

    private fun detail(size: String, theme: ShotTheme) = composeRule.captureScreen("detail", size, theme) {
        VodDetailContent(
            state = VodFakes.seriesDetail,
            embedded = false,
            onBack = {},
            onPlayMovie = {},
            onPlayEpisode = {},
            onDownloadMovie = {},
            onDownloadEpisode = {},
            onSelectSeason = {},
            onRetryEpisodes = {},
        )
    }

    private fun downloads(size: String, theme: ShotTheme) = composeRule.captureScreen("downloads", size, theme) {
        DownloadsContent(
            state = DownloadsUiState(isLoading = false, downloads = VodFakes.downloads),
            onBack = {},
            onPlay = {},
            onRemove = {},
            onPauseAll = {},
            onResumeAll = {},
        )
    }
}

@Composable
private fun BrowserFixture(state: VodBrowserUiState, items: List<VodItem>) {
    val paging = flowOf(PagingData.from(items)).collectAsLazyPagingItems()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoPane = VodLayout.isTwoPane(maxWidth)
        VodBrowserContent(
            state = state,
            items = paging,
            twoPane = twoPane,
            selectedId = if (twoPane) items.firstOrNull()?.id else null,
            onOpenSearch = {},
            onSelect = {},
            onOpenItem = {},
            onOpenDownloads = {},
            onUnlock = {},
            onLockAgain = {},
            onRetry = {},
            profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Max", false), onClick = {}) },
            detailPane = {
                VodDetailContent(
                    state = VodFakes.movieDetail,
                    embedded = true,
                    onBack = {},
                    onPlayMovie = {},
                    onPlayEpisode = {},
                    onDownloadMovie = {},
                    onDownloadEpisode = {},
                    onSelectSeason = {},
                    onRetryEpisodes = {},
                )
            },
        )
    }
}

/** Neutrale Testdaten ohne echte Titel oder URLs. */
internal object VodFakes {
    private val categories = listOf(
        Category(id = 1, sourceId = 1, remoteId = "1", name = "Action", kind = ContentKind.MOVIE),
        Category(id = 2, sourceId = 1, remoteId = "2", name = "Family", kind = ContentKind.MOVIE),
        Category(id = 3, sourceId = 1, remoteId = "3", name = "Documentary", kind = ContentKind.MOVIE),
    )

    val browserState = VodBrowserUiState(
        kind = ContentKind.MOVIE,
        categories = categories,
        lockedCategoryIds = setOf(2),
        isLoading = false,
    )

    val movies = (1L..12L).map { id ->
        VodItem(
            id = id,
            sourceId = 1,
            categoryId = 1,
            remoteId = "m$id",
            kind = ContentKind.MOVIE,
            title = if (id == 3L) "Sample Movie With A Very Long Title That Wraps" else "Sample Movie $id",
            year = 2020 + (id % 6).toInt(),
            rating = if (id % 3 == 0L) null else 6.0 + id % 4,
        )
    }

    private val movie = movies.first().copy(
        plot = "A neutral placeholder description for screenshot tests. It spans a few lines to show the text layout.",
        durationSec = 6_300,
        genre = "Action",
        streamUrl = "https://example.invalid/movie.mp4",
    )

    val movieDetail = VodDetailUiState(
        isLoading = false,
        item = movie,
        progress = mapOf(
            WatchProgress.keyFor(ProgressType.MOVIE, movie.id) to WatchProgress(
                contentKey = WatchProgress.keyFor(ProgressType.MOVIE, movie.id),
                type = ProgressType.MOVIE,
                itemId = movie.id,
                title = movie.title,
                streamUrl = "https://example.invalid/movie.mp4",
                positionMs = 1_800_000,
                durationMs = 6_300_000,
                updatedAt = 0,
            ),
        ),
    )

    private val series = VodItem(
        id = 100,
        sourceId = 1,
        remoteId = "s100",
        kind = ContentKind.SERIES,
        title = "Sample Series",
        plot = "Placeholder series description.",
        year = 2024,
        rating = 8.1,
        genre = "Drama",
    )

    private val episodes = (1..4).map { number ->
        Episode(
            id = 1_000L + number,
            seriesId = series.id,
            sourceId = 1,
            remoteId = "e$number",
            season = 1,
            episode = number,
            title = "Episode title $number",
            streamUrl = "https://example.invalid/e$number.mp4",
            durationSec = 2_700,
        )
    }

    val seriesDetail = VodDetailUiState(
        isLoading = false,
        item = series,
        seasons = EpisodeMatrix.group(episodes),
        selectedSeason = 1,
        nextUp = episodes.first(),
    )

    val downloads = listOf(
        OfflineDownload(
            id = "d1",
            contentKey = "movie:1",
            title = "Sample Movie 1",
            uri = "https://example.invalid/d1",
            state = DownloadState.COMPLETED,
            bytesDownloaded = 1_500_000_000,
            totalBytes = 1_500_000_000,
        ),
        OfflineDownload(
            id = "d2",
            contentKey = "episode:1001",
            title = "Sample Series · S01E01",
            uri = "https://example.invalid/d2",
            state = DownloadState.PAUSED,
            bytesDownloaded = 300_000_000,
            totalBytes = 900_000_000,
        ),
        OfflineDownload(
            id = "d3",
            contentKey = "movie:2",
            title = "Sample Movie 2",
            uri = "https://example.invalid/d3",
            state = DownloadState.FAILED,
        ),
    )
}
