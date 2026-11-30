package com.c0replayer.feature.search

import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResults

/** Profil-Filter für Suchergebnisse (reine Funktion, JVM-testbar). */
object SearchProfileFilter {
    /**
     * Entfernt Treffer, deren Kategorie in [hiddenCategoryIds] liegt. [categoryOf] liefert die Kategorie
     * eines Treffers (null = unbekannt, bleibt sichtbar). Ohne versteckte Kategorien unverändert und ohne Lookups.
     */
    suspend fun apply(
        results: SearchResults,
        hiddenCategoryIds: Set<Long>,
        categoryOf: suspend (SearchResult) -> Long?,
    ): SearchResults {
        if (hiddenCategoryIds.isEmpty()) return results
        suspend fun List<SearchResult>.visible() = filter { categoryOf(it) !in hiddenCategoryIds }
        return results.copy(
            channels = results.channels.visible(),
            programs = results.programs.visible(),
            movies = results.movies.visible(),
            series = results.series.visible(),
        )
    }
}
