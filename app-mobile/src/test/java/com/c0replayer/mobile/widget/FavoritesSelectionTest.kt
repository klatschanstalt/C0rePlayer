package com.c0replayer.mobile.widget

import com.c0replayer.core.model.Channel
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FavoritesSelectionTest {
    private fun ch(id: Long, category: Long? = null, fav: Boolean = true, hidden: Boolean = false) =
        Channel(id = id, sourceId = 1, categoryId = category, remoteId = "r$id", name = "C$id", streamUrl = "x", isFavorite = fav, isHidden = hidden)

    @Test
    fun limitsToSixAndFiltersLockedHiddenAndNonFavorites() {
        val all = (1L..10L).map { ch(it) } + ch(20, category = 5) + ch(21, hidden = true) + ch(22, fav = false)
        assertThat(FavoritesSelection.select(all, emptySet()).map { it.id }).containsExactly(1L, 2L, 3L, 4L, 5L, 6L).inOrder()
        val filtered = listOf(ch(20, category = 5), ch(21, hidden = true), ch(22, fav = false), ch(23, category = 6))
        assertThat(FavoritesSelection.select(filtered, setOf(5L)).map { it.id }).containsExactly(23L)
    }

    @Test
    fun emptyStays() {
        assertThat(FavoritesSelection.select(emptyList(), emptySet())).isEmpty()
    }
}
