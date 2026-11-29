package com.c0replayer.feature.search

import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchContentStatusTest {

    private val results = SearchResults(
        query = "sample",
        channels = listOf(SearchResult(SearchResultType.CHANNEL, 1, "Sample Channel")),
    )

    private fun status(state: SearchUiState) = SearchContentStatuses.of(state)

    @Test
    fun `short query without history shows the intro`() {
        assertThat(status(SearchUiState(query = "a"))).isEqualTo(SearchContentStatus.INTRO)
    }

    @Test
    fun `short query with history shows the history`() {
        assertThat(status(SearchUiState(query = "", history = listOf("news")))).isEqualTo(SearchContentStatus.HISTORY)
    }

    @Test
    fun `first search shows the loading skeleton`() {
        assertThat(status(SearchUiState(query = "sample", status = SearchStatus.Loading))).isEqualTo(SearchContentStatus.LOADING)
    }

    @Test
    fun `errors show the error state even with old results`() {
        val state = SearchUiState(query = "sample", status = SearchStatus.Error, lastResults = results)

        assertThat(status(state)).isEqualTo(SearchContentStatus.ERROR)
    }

    @Test
    fun `old results stay visible while typing`() {
        val state = SearchUiState(query = "sampl", status = SearchStatus.Loading, lastResults = results)

        assertThat(status(state)).isEqualTo(SearchContentStatus.RESULTS)
    }

    @Test
    fun `no hits at all versus no hits in the selected filter`() {
        val none = SearchResults(query = "zzz")
        assertThat(status(SearchUiState(query = "zzz", status = SearchStatus.Success(none), lastResults = none)))
            .isEqualTo(SearchContentStatus.NO_RESULTS)

        val filtered = SearchUiState(
            query = "sample",
            filter = SearchFilter.MOVIES,
            status = SearchStatus.Success(results),
            lastResults = results,
        )
        assertThat(status(filtered)).isEqualTo(SearchContentStatus.NO_RESULTS_IN_FILTER)
    }
}
