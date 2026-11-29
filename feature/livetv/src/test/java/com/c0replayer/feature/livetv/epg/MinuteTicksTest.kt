package com.c0replayer.feature.livetv.epg

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MinuteTicksTest {
    private val minute = 60_000L

    @Test
    fun emitsImmediatelyThenAlignedToFullMinutes() = runTest {
        // 10:00:30.000 (beliebiger Tag) – 30 s nach einer vollen Minute.
        val start = 1_700_000_000_000L - Math.floorMod(1_700_000_000_000L, minute) + 30_000L
        val ticks = mutableListOf<Long>()
        backgroundScope.launch { minuteTicks { start + testScheduler.currentTime }.collect { ticks += it } }

        runCurrent()
        assertThat(ticks).containsExactly(start)

        advanceTimeBy(29_999)
        runCurrent()
        assertThat(ticks).hasSize(1)

        advanceTimeBy(1)
        runCurrent()
        assertThat(ticks).hasSize(2)
        assertThat(Math.floorMod(ticks[1], minute)).isEqualTo(0L)
        assertThat(ticks[1]).isEqualTo(start + 30_000L)

        advanceTimeBy(minute)
        runCurrent()
        assertThat(ticks).hasSize(3)
        assertThat(ticks[2] - ticks[1]).isEqualTo(minute)
    }

    @Test
    fun startingExactlyOnBoundaryWaitsOneFullMinute() = runTest {
        val start = 1_700_000_040_000L - Math.floorMod(1_700_000_040_000L, minute)
        val ticks = mutableListOf<Long>()
        backgroundScope.launch { minuteTicks { start + testScheduler.currentTime }.collect { ticks += it } }

        runCurrent()
        advanceTimeBy(minute - 1)
        runCurrent()
        assertThat(ticks).containsExactly(start)

        advanceTimeBy(1)
        runCurrent()
        assertThat(ticks).containsExactly(start, start + minute).inOrder()
    }
}
