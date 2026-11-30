package com.c0replayer.feature.search

import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SearchProfileFilterTest {
    private val kids = Profile(id = 2, name = "Kids", isKids = true)
    private val adult = Profile(id = Profile.DEFAULT_ID, name = Profile.DEFAULT_NAME)

    private fun r(type: SearchResultType, id: Long) = SearchResult(type = type, id = id, title = "T$id")

    private val results = SearchResults(
        query = "q",
        channels = listOf(r(SearchResultType.CHANNEL, 1), r(SearchResultType.CHANNEL, 2)),
        movies = listOf(r(SearchResultType.MOVIE, 3), r(SearchResultType.MOVIE, 4)),
    )

    // gerade IDs liegen in der gesperrten Kategorie 9
    private val categoryOf: suspend (SearchResult) -> Long? = { if (it.id % 2 == 0L) 9L else 1L }

    @Test
    fun `Kinderprofil blendet gesperrte Kategorie aus`() = runTest {
        val filtered = SearchProfileFilter.apply(results, ProfileFilter.hiddenCategoryIds(setOf(9L), kids), categoryOf)
        assertThat(filtered.channels.map { it.id }).containsExactly(1L)
        assertThat(filtered.movies.map { it.id }).containsExactly(3L)
    }

    @Test
    fun `Standardprofil sieht alles`() = runTest {
        val filtered = SearchProfileFilter.apply(results, ProfileFilter.hiddenCategoryIds(setOf(9L), adult), categoryOf)
        assertThat(filtered).isEqualTo(results)
    }
}
