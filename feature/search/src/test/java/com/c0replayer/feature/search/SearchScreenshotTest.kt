package com.c0replayer.feature.search

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Suche mit Fake-State (Treffer, Verlauf, keine Treffer, Fehler) in Phone/Tablet/TV × Hell/Dunkel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SearchScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun results_phone_light() = shot("results", "phone", ShotTheme.LIGHT, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun results_phone_dark() = shot("results", "phone", ShotTheme.DARK, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun results_tablet_light() = shot("results", "tablet", ShotTheme.LIGHT, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.TABLET)
    fun results_tablet_dark() = shot("results", "tablet", ShotTheme.DARK, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun results_tv_light() = shot("results", "tv", ShotTheme.LIGHT, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun results_tv_dark() = shot("results", "tv", ShotTheme.DARK, SearchFakes.results, "sample")

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun history_phone_light() = shot("history", "phone", ShotTheme.LIGHT, SearchFakes.history, "")

    @Test @Config(qualifiers = ScreenSizes.TV)
    fun history_tv_dark() = shot("history", "tv", ShotTheme.DARK, SearchFakes.history, "")

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun noResults_phone_dark() = shot("no-results", "phone", ShotTheme.DARK, SearchFakes.noResults, "zzz")

    @Test @Config(qualifiers = ScreenSizes.PHONE)
    fun error_phone_light() = shot("error", "phone", ShotTheme.LIGHT, SearchFakes.error, "sample")

    private fun shot(screen: String, size: String, theme: ShotTheme, state: SearchUiState, queryText: String) =
        composeRule.captureScreen(screen, size, theme) {
            SearchContent(
                state = state,
                queryText = queryText,
                snackbarHostState = remember { SnackbarHostState() },
                onQueryChange = {},
                onClear = {},
                onSubmit = {},
                onSelectFilter = {},
                onOpen = {},
                onHistoryEntry = {},
                onClearHistory = {},
                onRetry = {},
                autoFocusSearchField = false,
            )
        }
}

/** Neutrale Testdaten ohne echte Sender, Titel oder URLs. */
private object SearchFakes {
    private val hits = SearchResults(
        query = "sample",
        channels = listOf(
            SearchResult(SearchResultType.CHANNEL, 1, "Sample Channel HD", subtitle = "News"),
            SearchResult(SearchResultType.CHANNEL, 2, "Sample Sport"),
        ),
        programs = listOf(
            SearchResult(SearchResultType.PROGRAM, 3, "Sample Evening Show", subtitle = "Sample Channel HD", startMs = 1_800_000_000_000L),
        ),
        movies = listOf(SearchResult(SearchResultType.MOVIE, 4, "Sample Movie", subtitle = "2026")),
        series = listOf(SearchResult(SearchResultType.SERIES, 5, "Sample Series")),
    )

    val results = SearchUiState(query = "sample", status = SearchStatus.Success(hits), lastResults = hits)

    val history = SearchUiState(query = "", history = listOf("sample news", "documentary", "evening show"))

    private val none = SearchResults(query = "zzz")
    val noResults = SearchUiState(query = "zzz", status = SearchStatus.Success(none), lastResults = none)

    val error = SearchUiState(query = "sample", status = SearchStatus.Error)
}
