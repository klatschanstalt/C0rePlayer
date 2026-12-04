package com.c0replayer.core.data.profile

import com.c0replayer.core.model.Profile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class HiddenCategoriesTest {
    private val locked = setOf(2L, 5L)
    private val adult = Profile(id = 1L, name = "Erwachsene", isKids = false)
    private val kids = Profile(id = 2L, name = "Kinder", isKids = true)

    private suspend fun ids(profile: Profile, hide: Boolean, open: Boolean): Set<Long> =
        HiddenCategories.Inputs(
            lockedIds = MutableStateFlow(locked),
            profile = MutableStateFlow(profile),
            hideLocked = MutableStateFlow(hide),
            unlocked = MutableStateFlow(open),
        ).hiddenIds().first()

    @Test
    fun hideLockedOff_adultSeesEverything() = runTest {
        assertThat(ids(adult, hide = false, open = false)).isEmpty()
        assertThat(ids(adult, hide = false, open = true)).isEmpty()
    }

    @Test
    fun hideLockedOn_hidesUntilUnlocked() = runTest {
        assertThat(ids(adult, hide = true, open = false)).isEqualTo(locked)
        assertThat(ids(adult, hide = true, open = true)).isEmpty()
    }

    @Test
    fun kidsProfile_alwaysHidesLocked() = runTest {
        assertThat(ids(kids, hide = false, open = true)).isEqualTo(locked)
        assertThat(ids(kids, hide = true, open = true)).isEqualTo(locked)
    }

    @Test
    fun reactsToSessionChanges() = runTest {
        val open = MutableStateFlow(false)
        val flow = HiddenCategories.Inputs(MutableStateFlow(locked), MutableStateFlow(adult), MutableStateFlow(true), open).hiddenIds()
        assertThat(flow.first()).isEqualTo(locked)
        open.value = true
        assertThat(flow.first()).isEmpty()
    }
}
