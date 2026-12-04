package com.c0replayer.feature.playerui.gesture

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KidsChannelGuardTest {
    private val a = Channel(id = 1, sourceId = 1, categoryId = 10, remoteId = "a", name = "A", streamUrl = "http://x.invalid/a")
    private val b = Channel(id = 2, sourceId = 1, categoryId = 20, remoteId = "b", name = "B", streamUrl = "http://x.invalid/b")
    private val c = Channel(id = 3, sourceId = 1, categoryId = null, remoteId = "c", name = "C", streamUrl = "http://x.invalid/c")
    private val kids = Profile(id = 2, name = "Kids", isKids = true)
    private val adult = Profile(id = 1, name = "Default")

    @Test
    fun kidsProfileSkipsLockedCategories() {
        assertThat(KidsChannelGuard.filter(listOf(a, b, c), ProfileFilter.hiddenCategoryIds(setOf(20L), kids))).containsExactly(a, c).inOrder()
        assertThat(KidsChannelGuard.isBlocked(b, setOf(20L), kids)).isTrue()
        assertThat(KidsChannelGuard.isBlocked(c, setOf(20L), kids)).isFalse()
    }

    @Test
    fun otherProfilesAreUnaffected() {
        assertThat(KidsChannelGuard.filter(listOf(a, b), ProfileFilter.hiddenCategoryIds(setOf(20L), adult))).containsExactly(a, b).inOrder()
        assertThat(KidsChannelGuard.filter(listOf(a, b), ProfileFilter.hiddenCategoryIds(setOf(20L), null))).hasSize(2)
        assertThat(KidsChannelGuard.isBlocked(b, setOf(20L), adult)).isFalse()
    }
}
