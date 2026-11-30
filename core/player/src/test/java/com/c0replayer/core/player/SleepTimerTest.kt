package com.c0replayer.core.player

import com.c0replayer.core.player.sleep.SleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    @Test
    fun inactiveByDefault() {
        val t = SleepTimer()
        assertFalse(t.isActive)
        assertNull(t.remainingMs(0))
        assertEquals(1f, t.fadeVolumeFactor(0), 0f)
    }

    @Test
    fun remainingAndExpiry() {
        val t = SleepTimer()
        t.startIn(15, 1_000)
        assertEquals(15 * 60_000L, t.remainingMs(1_000))
        assertFalse(t.isExpired(1_000 + 15 * 60_000L - 1))
        assertTrue(t.isExpired(1_000 + 15 * 60_000L))
        assertEquals(0L, t.remainingMs(10_000_000))
    }

    @Test
    fun fadesLinearlyOverLastTenSeconds() {
        val t = SleepTimer()
        t.startIn(1, 0)
        assertEquals(1f, t.fadeVolumeFactor(50_000), 0f)
        assertFalse(t.isFading(50_000))
        assertEquals(0.5f, t.fadeVolumeFactor(55_000), 0.001f)
        assertTrue(t.isFading(55_000))
        assertEquals(0f, t.fadeVolumeFactor(60_000), 0f)
    }

    @Test
    fun endOfItemAndCancel() {
        val t = SleepTimer()
        t.startAtEndOfItem()
        assertTrue(t.isActive)
        assertTrue(t.atEndOfItem)
        assertNull(t.endsAtMs)
        t.startIn(5, 0)
        assertFalse(t.atEndOfItem)
        t.cancel()
        assertFalse(t.isActive)
    }
}
