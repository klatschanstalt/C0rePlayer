package com.c0replayer.mobile.widget

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FavoritesLoaderTest {
    private fun ch(id: Long, category: Long? = null) =
        Channel(id = id, sourceId = 1, categoryId = category, remoteId = "r$id", name = "C$id", streamUrl = "x", isFavorite = true)

    private fun loader(favs: List<Channel>, locked: Set<Long>, profile: Profile) =
        FavoritesLoader(flowOf(favs), flowOf(locked), flowOf(profile))

    @Test
    fun coldProcessRendersFromDataSource() = runTest {
        val result = loader(listOf(ch(1), ch(2, 7)), emptySet(), Profile(1, "A")).load()
        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun emptyFavoritesYieldEmptyList() = runTest {
        assertThat(loader(emptyList(), emptySet(), Profile(1, "A")).load()).isEmpty()
    }

    @Test
    fun lockedCategoriesAreExcluded() = runTest {
        val result = loader(listOf(ch(1), ch(2, 7)), setOf(7L), Profile(2, "Kids", isKids = true)).load()
        assertThat(result.map { it.id }).containsExactly(1L)
    }
}
