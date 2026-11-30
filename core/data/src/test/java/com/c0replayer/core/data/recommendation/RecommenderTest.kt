package com.c0replayer.core.data.recommendation

import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecommenderTest {
    private fun vod(id: Long, genre: String?, category: Long? = null, rating: Double? = null) = VodItem(
        id = id, sourceId = 1, categoryId = category, remoteId = "r$id", kind = ContentKind.MOVIE,
        title = "T$id", genre = genre, rating = rating,
    )

    @Test
    fun emptyHistoryYieldsNothing() {
        assertThat(Recommender.recommend(emptyList(), listOf(vod(1, "Action")))).isEmpty()
    }

    @Test
    fun excludesWatchedAndDuplicatesAndUnrelated() {
        val watched = listOf(vod(1, "Action, Thriller"))
        val candidates = listOf(vod(1, "Action"), vod(2, "action"), vod(2, "action"), vod(3, "Komödie"), vod(4, null))
        assertThat(Recommender.recommend(watched, candidates).map { it.id }).containsExactly(2L)
    }

    @Test
    fun ranksByWeightedGenresThenRating() {
        val watched = listOf(vod(1, "Action"), vod(2, "Action/Krimi"), vod(3, "Drama"))
        val candidates = listOf(vod(10, "Drama", rating = 9.0), vod(11, "Action", rating = 5.0), vod(12, "Action", rating = 7.0), vod(13, "Action, Krimi"))
        assertThat(Recommender.recommend(watched, candidates).map { it.id }).containsExactly(13L, 12L, 11L, 10L).inOrder()
    }

    @Test
    fun categoryCountsEvenWithoutGenre() {
        val watched = listOf(vod(1, null, category = 5), vod(2, null, category = 5))
        val result = Recommender.recommend(watched, listOf(vod(3, null, category = 5), vod(4, null, category = 6)))
        assertThat(result.map { it.id }).containsExactly(3L)
    }

    @Test
    fun hiddenCategoriesAreFilteredForKidsProfile() {
        val watched = listOf(vod(1, "Action", category = 1))
        val candidates = listOf(vod(2, "Action", category = 99), vod(3, "Action", category = 1))
        assertThat(Recommender.recommend(watched, candidates, hiddenCategoryIds = setOf(99L)).map { it.id }).containsExactly(3L)
    }

    @Test
    fun respectsLimitAndTopCategories() {
        val watched = listOf(vod(1, "A", 2), vod(2, "A", 2), vod(3, "A", 1))
        assertThat(Recommender.topCategories(watched, 1)).containsExactly(2L)
        val candidates = (10L..20L).map { vod(it, "A") }
        assertThat(Recommender.recommend(watched, candidates, limit = 4)).hasSize(4)
    }
}
