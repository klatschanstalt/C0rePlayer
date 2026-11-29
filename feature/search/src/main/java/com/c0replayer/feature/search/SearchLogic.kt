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

enum class SearchFilter(val label: String) {
    ALL("Alle"),
    CHANNELS("Sender"),
    PROGRAMS("Sendungen"),
    MOVIES("Filme"),
    SERIES("Serien"),
}

data class SearchSection(
    val type: SearchResultType,
    val title: String,
    val results: List<SearchResult>,
)

object SearchSections {
    private fun sectionsOf(results: SearchResults): List<SearchSection> = listOf(
        SearchSection(SearchResultType.CHANNEL, "Sender", results.channels),
        SearchSection(SearchResultType.PROGRAM, "Sendungen", results.programs),
        SearchSection(SearchResultType.MOVIE, "Filme", results.movies),
        SearchSection(SearchResultType.SERIES, "Serien", results.series),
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
