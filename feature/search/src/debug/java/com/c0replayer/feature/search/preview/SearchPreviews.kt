package com.c0replayer.feature.search.preview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.c0replayer.feature.search.SearchContent
import com.c0replayer.feature.search.SearchStatus
import com.c0replayer.feature.search.SearchUiState

// Neutrale Beispieldaten ohne echte Sender, Titel oder URLs.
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

private val resultsState = SearchUiState(query = "sample", status = SearchStatus.Success(hits), lastResults = hits)
private val historyState = SearchUiState(query = "", history = listOf("sample news", "documentary", "evening show"))
private val noneResults = SearchResults(query = "zzz")
private val noResultsState = SearchUiState(query = "zzz", status = SearchStatus.Success(noneResults), lastResults = noneResults)

@Composable
private fun SearchFixture(state: SearchUiState, queryText: String) {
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

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun SearchResultsPreview() = C0rePreviewTheme { SearchFixture(resultsState, "sample") }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun SearchResultsLocaleFontPreview() = C0rePreviewTheme { SearchFixture(resultsState, "sample") }

@C0reThemePreviews
@Composable
fun SearchHistoryPreview() = C0rePreviewTheme { SearchFixture(historyState, "") }

@C0reThemePreviews
@Composable
fun SearchNoResultsPreview() = C0rePreviewTheme { SearchFixture(noResultsState, "zzz") }
