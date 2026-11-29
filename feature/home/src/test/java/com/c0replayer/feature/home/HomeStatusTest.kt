package com.c0replayer.feature.home

import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HomeStatusTest {

    private val movie = VodItem(id = 1, sourceId = 1, remoteId = "m1", kind = ContentKind.MOVIE, title = "Sample")

    @Test
    fun `initial state is loading`() {
        assertThat(HomeUiState().status).isEqualTo(HomeStatus.LOADING)
    }

    @Test
    fun `error wins over everything else`() {
        assertThat(HomeUiState(isLoading = false, isError = true, hasSources = true, newMovies = listOf(movie)).status)
            .isEqualTo(HomeStatus.ERROR)
    }

    @Test
    fun `no sources shows the welcome state`() {
        assertThat(HomeUiState(isLoading = false, hasSources = false).status).isEqualTo(HomeStatus.NO_SOURCES)
    }

    @Test
    fun `sources without synced content is empty`() {
        assertThat(HomeUiState(isLoading = false, hasSources = true).status).isEqualTo(HomeStatus.EMPTY)
    }

    @Test
    fun `any section with items shows content`() {
        assertThat(HomeUiState(isLoading = false, hasSources = true, newMovies = listOf(movie)).status)
            .isEqualTo(HomeStatus.CONTENT)
    }
}
