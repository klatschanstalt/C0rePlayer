package com.c0replayer.mobile.widget

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DebouncedWidgetUpdaterTest {
    @Test
    fun dataChangeWithoutActivityTriggersSingleDebouncedUpdate() = runTest {
        var updates = 0
        val updater = DebouncedWidgetUpdater(this, debounceMs = 100) { updates++ }
        updater.favoritesChanged()
        updater.favoritesChanged()
        updater.favoritesChanged()
        advanceTimeBy(99)
        assertThat(updates).isEqualTo(0)
        advanceUntilIdle()
        assertThat(updates).isEqualTo(1)
    }

    @Test
    fun refreshRunsImmediatelyAndCancelsPending() = runTest {
        var updates = 0
        val updater = DebouncedWidgetUpdater(this, debounceMs = 100) { updates++ }
        updater.favoritesChanged()
        updater.refresh()
        assertThat(updates).isEqualTo(1)
        advanceUntilIdle()
        assertThat(updates).isEqualTo(1)
    }

    @Test
    fun failingActionDoesNotPropagate() = runTest {
        val updater = DebouncedWidgetUpdater(this, debounceMs = 10) { error("kein Widget") }
        updater.favoritesChanged()
        advanceUntilIdle()
        updater.refresh()
    }
}
