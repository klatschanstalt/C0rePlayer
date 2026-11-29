package com.c0replayer.feature.search

import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults

/** Reine, JVM-testbare Logik der Suche: Normalisierung, Mindestlänge, Sektionen und Sendungs-Aktionen. */
object SearchQuery {
    const val MIN_LENGTH = 2
    const val DEBOUNCE_MS = 250L

    private val whitespace = "\\s+".toRegex()

    /**
     * Trimmt und fasst Leerraum zusammen. Liefert `null`, wenn die Eingabe weniger als [MIN_LENGTH]
     * Buchstaben/Ziffern enthält, denn reine Satzzeichen ergeben keine sinnvolle FTS-Abfrage.
     */
    fun normalize(raw: String): String? {
        val collapsed = raw.trim().replace(whitespace, " ")
        val significant = collapsed.count { it.isLetterOrDigit() }
        return collapsed.takeIf { significant >= MIN_LENGTH }
    }
}

/** Filter-Chips der Suche. Beschriftungen liefert die UI über String-Ressourcen (siehe SearchScreen). */
enum class SearchFilter {
    ALL,
    CHANNELS,
    PROGRAMS,
    MOVIES,
    SERIES,
}

/** Eine Trefferliste je Typ; die Überschrift wird in der UI aus [type] abgeleitet (sprachneutral). */
data class SearchSection(
    val type: SearchResultType,
    val results: List<SearchResult>,
)

object SearchSections {
    private fun sectionsOf(results: SearchResults): List<SearchSection> = listOf(
        SearchSection(SearchResultType.CHANNEL, results.channels),
        SearchSection(SearchResultType.PROGRAM, results.programs),
        SearchSection(SearchResultType.MOVIE, results.movies),
        SearchSection(SearchResultType.SERIES, results.series),
    )

    private fun SearchFilter.matches(type: SearchResultType): Boolean = when (this) {
        SearchFilter.ALL -> true
        SearchFilter.CHANNELS -> type == SearchResultType.CHANNEL
        SearchFilter.PROGRAMS -> type == SearchResultType.PROGRAM
        SearchFilter.MOVIES -> type == SearchResultType.MOVIE
        SearchFilter.SERIES -> type == SearchResultType.SERIES
    }

    /** Nicht leere Sektionen in fester Reihenfolge, eingeschränkt auf [filter]. */
    fun build(results: SearchResults, filter: SearchFilter): List<SearchSection> =
        sectionsOf(results).filter { it.results.isNotEmpty() && filter.matches(it.type) }

    /** Trefferanzahl pro Filter-Chip; „Alle“ ist die Summe. */
    fun counts(results: SearchResults): Map<SearchFilter, Int> {
        val channels = results.channels.size
        val programs = results.programs.size
        val movies = results.movies.size
        val series = results.series.size
        return mapOf(
            SearchFilter.ALL to channels + programs + movies + series,
            SearchFilter.CHANNELS to channels,
            SearchFilter.PROGRAMS to programs,
            SearchFilter.MOVIES to movies,
            SearchFilter.SERIES to series,
        )
    }
}

enum class ProgramAction { WATCH_LIVE, CATCHUP, UNAVAILABLE }

object ProgramActions {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /**
     * Laufende oder zukünftige Sendungen öffnen den Live-Sender, vergangene den Catch-up-Abruf –
     * sofern der Sender ein Archiv anbietet und die Sendung innerhalb von [catchupDays] Tagen begann.
     */
    fun decide(startMs: Long, endMs: Long, nowMs: Long, catchupDays: Int): ProgramAction = when {
        endMs > nowMs -> ProgramAction.WATCH_LIVE
        catchupDays > 0 && startMs >= nowMs - catchupDays * DAY_MS -> ProgramAction.CATCHUP
        else -> ProgramAction.UNAVAILABLE
    }
}

/** Was der Inhaltsbereich der Suche zeigt; reine Ableitung aus [SearchUiState]. */
enum class SearchContentStatus { INTRO, HISTORY, LOADING, ERROR, NO_RESULTS, NO_RESULTS_IN_FILTER, RESULTS }

object SearchContentStatuses {
    fun of(state: SearchUiState): SearchContentStatus {
        val loading = state.status == SearchStatus.Loading
        return when {
            state.showHistory -> if (state.history.isEmpty()) SearchContentStatus.INTRO else SearchContentStatus.HISTORY
            state.status == SearchStatus.Error -> SearchContentStatus.ERROR
            state.lastResults == null -> SearchContentStatus.LOADING
            state.sections.isNotEmpty() -> SearchContentStatus.RESULTS
            loading -> SearchContentStatus.LOADING
            state.counts[SearchFilter.ALL] == 0 -> SearchContentStatus.NO_RESULTS
            else -> SearchContentStatus.NO_RESULTS_IN_FILTER
        }
    }
}
