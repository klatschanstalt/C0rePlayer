package com.c0replayer.core.data.recommendation

import com.c0replayer.core.model.VodItem

/**
 * Lokale Empfehlungen (rein on-device, keine Netzwerkaufrufe): gewichtet Genres und Kategorien der bereits
 * angeschauten Titel und schlägt ungesehene Titel mit den höchsten Übereinstimmungen vor.
 */
object Recommender {
    /** Das Home-Carousel erscheint erst ab dieser Trefferzahl. */
    const val MIN_RESULTS = 3
    const val DEFAULT_LIMIT = 20
    private const val CATEGORY_WEIGHT = 1.0
    private val GENRE_SEPARATORS = Regex("[,/;|]")

    /** Genres eines Titels, normalisiert (klein, getrimmt, ohne Leerwerte). */
    fun genresOf(item: VodItem): List<String> =
        item.genre.orEmpty().split(GENRE_SEPARATORS).map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()

    /** Kategorie-IDs der meistgesehenen Kategorien (für gezieltes Nachladen von Kandidaten). */
    fun topCategories(watched: List<VodItem>, count: Int = 3): List<Long> =
        watched.mapNotNull { it.categoryId }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })
            .take(count).map { it.key }

    /**
     * @param watched Titel, die das aktive Profil begonnen/gesehen hat (Serien: die Serie).
     * @param candidates mögliche Vorschläge (dürfen Duplikate und bereits gesehene Titel enthalten).
     * @param hiddenCategoryIds für das Profil unsichtbare Kategorien (Kinderprofil).
     */
    fun recommend(
        watched: List<VodItem>,
        candidates: List<VodItem>,
        hiddenCategoryIds: Set<Long> = emptySet(),
        limit: Int = DEFAULT_LIMIT,
    ): List<VodItem> {
        if (watched.isEmpty() || limit <= 0) return emptyList()
        val genreWeights = HashMap<String, Int>()
        val categoryWeights = HashMap<Long, Int>()
        watched.forEach { w ->
            genresOf(w).forEach { g -> genreWeights.merge(g, 1, Int::plus) }
            w.categoryId?.let { categoryWeights.merge(it, 1, Int::plus) }
        }
        val seen = watched.mapTo(HashSet()) { it.id }
        return candidates.asSequence()
            .distinctBy { it.id }
            .filter { it.id !in seen && it.categoryId !in hiddenCategoryIds }
            .map { it to score(it, genreWeights, categoryWeights) }
            .filter { it.second > 0.0 }
            .sortedWith(
                compareByDescending<Pair<VodItem, Double>> { it.second }
                    .thenByDescending { it.first.rating ?: 0.0 }
                    .thenByDescending { it.first.addedAt }
                    .thenBy { it.first.id },
            )
            .take(limit)
            .map { it.first }
            .toList()
    }

    private fun score(item: VodItem, genres: Map<String, Int>, categories: Map<Long, Int>): Double {
        val genreScore = genresOf(item).sumOf { (genres[it] ?: 0).toDouble() }
        val categoryScore = (item.categoryId?.let { categories[it] } ?: 0) * CATEGORY_WEIGHT
        return genreScore + categoryScore
    }
}
