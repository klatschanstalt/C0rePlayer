package com.c0replayer.feature.livetv

import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LiveTvProfileFilterTest {
    private val kids = Profile(id = 2, name = "Kids", isKids = true)
    private val adult = Profile(id = Profile.DEFAULT_ID, name = Profile.DEFAULT_NAME)

    private fun category(id: Long, locked: Boolean) =
        Category(id = id, sourceId = 1, remoteId = "c$id", name = "Cat $id", kind = ContentKind.LIVE, isLocked = locked)

    private fun channel(id: Long, categoryId: Long?) =
        Channel(id = id, sourceId = 1, categoryId = categoryId, remoteId = "r$id", name = "Ch $id", streamUrl = "http://x/$id")

    @Test
    fun `Kinderprofil blendet gesperrte Kategorie aus`() {
        val cats = listOf(category(1, locked = false), category(2, locked = true))
        assertThat(ProfileFilter.visibleCategories(cats, kids).map { it.id }).containsExactly(1L)
        assertThat(ProfileFilter.visibleCategories(cats, adult).map { it.id }).containsExactly(1L, 2L)

        val hidden = ProfileFilter.hiddenCategoryIds(setOf(2L), kids)
        val channels = listOf(channel(10, 1), channel(11, 2), channel(12, null))
        assertThat(LiveTvProfileFilter.channels(channels, hidden).map { it.id }).containsExactly(10L, 12L)
        assertThat(LiveTvProfileFilter.channels(channels, ProfileFilter.hiddenCategoryIds(setOf(2L), adult))).hasSize(3)
    }
}
