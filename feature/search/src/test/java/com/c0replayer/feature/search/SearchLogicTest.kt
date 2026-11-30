package com.c0replayer.feature.search

import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchLogicTest {

    @Test
    fun `normalize trims and collapses whitespace`() {
        assertThat(SearchQuery.normalize("  Sky   Sport\t News ")).isEqualTo("Sky Sport News")
    }

    @Test
    fun `queries shorter than two significant characters are ignored`() {
        assertThat(SearchQuery.normalize("")).isNull()
        assertThat(SearchQuery.normalize("   ")).isNull()
        assertThat(SearchQuery.normalize("a")).isNull()
        assertThat(SearchQuery.normalize(" a ")).isNull()
        assertThat(SearchQuery.normalize("a!?")).isNull()
        assertThat(SearchQuery.normalize("ab")).isEqualTo("ab")
        assertThat(SearchQuery.normalize("Ö3")).isEqualTo("Ö3")
    }

    private fun result(type: SearchResultType, id: Long) = SearchResult(type = type, id = id, title = "Treffer $id")

    private val results = SearchResults(
        query = "test",
        channels = listOf(result(SearchResultType.CHANNEL, 1), result(SearchResultType.CHANNEL, 2)),
        programs = emptyList(),
        movies = listOf(result(SearchResultType.MOVIE, 3)),
        series = listOf(result(SearchResultType.SERIES, 4)),
    )

    @Test
    fun `sections keep fixed order and drop empty ones`() {
        val sections = SearchSections.build(results, SearchFilter.ALL)

        assertThat(sections.map { it.type })
            .containsExactly(SearchResultType.CHANNEL, SearchResultType.MOVIE, SearchResultType.SERIES).inOrder()
    }

    @Test
    fun `filter restricts to one section`() {
        assertThat(SearchSections.build(results, SearchFilter.MOVIES).map { it.type }).containsExactly(SearchResultType.MOVIE)
        assertThat(SearchSections.build(results, SearchFilter.PROGRAMS)).isEmpty()
    }

    @Test
    fun `counts per filter with total for all`() {
        val counts = SearchSections.counts(results)

        assertThat(counts[SearchFilter.ALL]).isEqualTo(4)
        assertThat(counts[SearchFilter.CHANNELS]).isEqualTo(2)
        assertThat(counts[SearchFilter.PROGRAMS]).isEqualTo(0)
        assertThat(counts[SearchFilter.MOVIES]).isEqualTo(1)
        assertThat(counts[SearchFilter.SERIES]).isEqualTo(1)
    }

    private val hour = 60L * 60 * 1000
    private val now = 1_000L * hour

    @Test
    fun `running and upcoming programs open the live channel`() {
        assertThat(ProgramActions.decide(now - hour, now + hour, now, catchupDays = 0)).isEqualTo(ProgramAction.WATCH_LIVE)
        assertThat(ProgramActions.decide(now + hour, now + 2 * hour, now, catchupDays = 7)).isEqualTo(ProgramAction.WATCH_LIVE)
    }

    @Test
    fun `past programs use catch-up within the archive window`() {
        assertThat(ProgramActions.decide(now - 2 * hour, now - hour, now, catchupDays = 1)).isEqualTo(ProgramAction.CATCHUP)
        assertThat(ProgramActions.decide(now - hour, now, now, catchupDays = 1)).isEqualTo(ProgramAction.CATCHUP)
    }

    @Test
    fun `past programs outside the archive or without catch-up are unavailable`() {
        assertThat(ProgramActions.decide(now - 2 * hour, now - hour, now, catchupDays = 0)).isEqualTo(ProgramAction.UNAVAILABLE)
        assertThat(ProgramActions.decide(now - 30 * hour, now - 29 * hour, now, catchupDays = 1)).isEqualTo(ProgramAction.UNAVAILABLE)
    }
}
