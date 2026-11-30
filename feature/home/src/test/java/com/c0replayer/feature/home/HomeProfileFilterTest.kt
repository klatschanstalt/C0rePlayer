package com.c0replayer.feature.home

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class HomeProfileFilterTest {
    private val kids = Profile(id = 2, name = "Kids", isKids = true)
    private val hidden = ProfileFilter.hiddenCategoryIds(setOf(2L), kids)

    private fun channel(id: Long, categoryId: Long?) =
        Channel(id = id, sourceId = 1, categoryId = categoryId, remoteId = "r$id", name = "Ch $id", streamUrl = "http://x/$id")

    private fun movie(id: Long, categoryId: Long?) =
        VodItem(id = id, sourceId = 1, categoryId = categoryId, remoteId = "m$id", kind = ContentKind.MOVIE, title = "M $id")

    @Test
    fun `Kinderprofil blendet gesperrte Kategorie aus`() = runTest {
        val channels = listOf(channel(1, 1), channel(2, 2))
        assertThat(HomeProfileFilter.channels(channels, hidden).map { it.id }).containsExactly(1L)

        val events = channels.map {
            ChannelProgram(it, EpgProgram(sourceId = 1, epgChannelId = "e", startMs = 0, endMs = 1, title = "T"))
        }
        assertThat(HomeProfileFilter.events(events, hidden).map { it.channel.id }).containsExactly(1L)

        assertThat(HomeProfileFilter.vod(listOf(movie(1, 1), movie(2, 2), movie(3, null)), hidden).map { it.id })
            .containsExactly(1L, 3L)

        val progress = listOf(1L, 2L).map {
            WatchProgress("movie:$it", ProgressType.MOVIE, it, "P$it", null, "http://x", 0, 100, 0)
        }
        val visible = HomeProfileFilter.progress(progress, hidden) { if (it.itemId == 2L) 2L else 1L }
        assertThat(visible.map { it.itemId }).containsExactly(1L)
    }
}
