package com.c0replayer.feature.vod

import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import com.c0replayer.core.database.repository.VodPageQuery
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VodBrowserLogicTest {

    private val category = Category(id = 5, sourceId = 1, remoteId = "c5", name = "Action", kind = ContentKind.MOVIE)
    private val loaded = VodBrowserUiState(categories = listOf(category), isLoading = false)
    private val idle = LoadState.NotLoading(endOfPaginationReached = true)

    @Test
    fun `page query for New excludes restricted categories`() {
        val query = VodBrowserFilter.pageQuery(ContentKind.SERIES, VodSelection.New, restrictedIds = setOf(2, 3), lockedIds = setOf(3))

        assertThat(query).isEqualTo(VodPageQuery.RecentlyAdded(ContentKind.SERIES, setOf(2, 3)))
    }

    @Test
    fun `page query for a category loads that category`() {
        val query = VodBrowserFilter.pageQuery(ContentKind.MOVIE, VodSelection.InCategory(5), emptySet(), emptySet())

        assertThat(query).isEqualTo(VodPageQuery.InCategory(5))
    }

    @Test
    fun `locked category loads nothing`() {
        val query = VodBrowserFilter.pageQuery(ContentKind.MOVIE, VodSelection.InCategory(5), setOf(5), lockedIds = setOf(5))

        assertThat(query).isNull()
    }

    @Test
    fun `status while categories load is loading`() {
        assertThat(VodGridStatuses.of(VodBrowserUiState(), itemCount = 0, refresh = idle)).isEqualTo(VodGridStatus.LOADING)
    }

    @Test
    fun `status shows locked before anything else`() {
        val state = loaded.copy(selection = VodSelection.InCategory(5), lockedCategoryIds = setOf(5), unlocked = false)

        assertThat(VodGridStatuses.of(state, itemCount = 0, refresh = LoadState.Loading)).isEqualTo(VodGridStatus.LOCKED)
    }

    @Test
    fun `unlocked vault shows content of a locked category`() {
        val state = loaded.copy(selection = VodSelection.InCategory(5), lockedCategoryIds = setOf(5), unlocked = true)

        assertThat(VodGridStatuses.of(state, itemCount = 3, refresh = idle)).isEqualTo(VodGridStatus.CONTENT)
    }

    @Test
    fun `existing items stay visible during refresh or after a refresh error`() {
        assertThat(VodGridStatuses.of(loaded, itemCount = 10, refresh = LoadState.Loading)).isEqualTo(VodGridStatus.CONTENT)
        assertThat(VodGridStatuses.of(loaded, itemCount = 10, refresh = LoadState.Error(IllegalStateException())))
            .isEqualTo(VodGridStatus.CONTENT)
    }

    @Test
    fun `first page loading and errors without items`() {
        assertThat(VodGridStatuses.of(loaded, itemCount = 0, refresh = LoadState.Loading)).isEqualTo(VodGridStatus.LOADING)
        assertThat(VodGridStatuses.of(loaded, itemCount = 0, refresh = LoadState.Error(IllegalStateException())))
            .isEqualTo(VodGridStatus.ERROR)
    }

    @Test
    fun `no categories and no titles means no source content yet`() {
        val state = VodBrowserUiState(isLoading = false)

        assertThat(VodGridStatuses.of(state, itemCount = 0, refresh = idle)).isEqualTo(VodGridStatus.NO_CONTENT)
    }

    @Test
    fun `empty category is empty, not no content`() {
        val state = loaded.copy(selection = VodSelection.InCategory(5))

        assertThat(VodGridStatuses.of(state, itemCount = 0, refresh = idle)).isEqualTo(VodGridStatus.EMPTY)
        assertThat(VodGridStatuses.of(loaded, itemCount = 0, refresh = idle)).isEqualTo(VodGridStatus.EMPTY)
    }

    @Test
    fun `two pane starts at the expanded breakpoint`() {
        assertThat(VodLayout.isTwoPane(839.dp)).isFalse()
        assertThat(VodLayout.isTwoPane(840.dp)).isTrue()
        assertThat(VodLayout.isTwoPane(1_200.dp)).isTrue()
    }
}
