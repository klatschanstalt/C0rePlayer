package com.c0replayer.mobile.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshRatePolicyTest {
    private val m60 = RefreshMode(1, 1080, 2400, 60f)
    private val m120 = RefreshMode(2, 1080, 2400, 120f)
    private val other = RefreshMode(3, 720, 1600, 144f)
    private val modes = listOf(m60, m120, other)

    @Test
    fun picksHighestWithSameResolution() {
        assertEquals(2, RefreshRatePolicy.pickHighest(modes, m60, powerSave = false, playbackActive = false))
    }

    @Test
    fun nullWhenAlreadyHighest() {
        assertNull(RefreshRatePolicy.pickHighest(modes, m120, powerSave = false, playbackActive = false))
    }

    @Test
    fun nullInPowerSaveOrPlayback() {
        assertNull(RefreshRatePolicy.pickHighest(modes, m60, powerSave = true, playbackActive = false))
        assertNull(RefreshRatePolicy.pickHighest(modes, m60, powerSave = false, playbackActive = true))
    }
}
