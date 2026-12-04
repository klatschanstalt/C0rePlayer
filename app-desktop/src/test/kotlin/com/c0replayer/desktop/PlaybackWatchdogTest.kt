package com.c0replayer.desktop

import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlaybackWatchdog
import com.c0replayer.desktop.mpv.PlayerRegistry
import com.c0replayer.desktop.mpv.WatchdogAction
import com.c0replayer.desktop.mpv.WatchdogInput
import com.c0replayer.desktop.mpv.reconnectDelayMs
import com.c0replayer.desktop.mpv.toMpvOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackWatchdogTest {
    private fun input(
        now: Long,
        pos: Double = 1.0,
        paused: Boolean = false,
        cache: Boolean = false,
        loaded: Boolean = true,
        eof: Boolean = false,
        error: Boolean = false,
        live: Boolean = true,
    ) = WatchdogInput(now, pos, paused, cache, loaded, eof, error, live)

    @Test
    fun backoffDoublesUpTo16Seconds() {
        assertEquals(listOf(500L, 1000L, 2000L, 4000L, 8000L, 16000L, 16000L), (1..7).map { reconnectDelayMs(it) })
    }

    @Test
    fun errorTriggersReconnectWithBackoffAndThenGivesUp() {
        val dog = PlaybackWatchdog(enabled = true, maxAttempts = 2)
        dog.onLoadStarted(0)
        assertEquals(WatchdogAction.Reconnect(1, 2, 500), dog.onTick(input(1_000, error = true)))
        // Waehrend der Backoff-Pause passiert nichts.
        assertEquals(WatchdogAction.None, dog.onTick(input(1_200)))
        assertEquals(WatchdogAction.Reconnect(2, 2, 1000), dog.onTick(input(3_000, error = true)))
        assertEquals(WatchdogAction.GiveUp, dog.onTick(input(6_000, error = true)))
    }

    @Test
    fun liveStallAfter15Seconds() {
        val dog = PlaybackWatchdog(true, 5)
        dog.onLoadStarted(0)
        assertEquals(WatchdogAction.None, dog.onTick(input(1_000, pos = 5.0)))
        assertEquals(WatchdogAction.None, dog.onTick(input(10_000, pos = 5.0)))
        assertTrue(dog.onTick(input(17_000, pos = 5.0)) is WatchdogAction.Reconnect)
    }

    @Test
    fun cachePauseAfter20Seconds() {
        val dog = PlaybackWatchdog(true, 5)
        dog.onLoadStarted(0)
        assertEquals(WatchdogAction.None, dog.onTick(input(1_000, cache = true)))
        assertEquals(WatchdogAction.None, dog.onTick(input(20_000, cache = true)))
        assertTrue(dog.onTick(input(22_000, cache = true, live = false)) is WatchdogAction.Reconnect)
    }

    @Test
    fun vodEndWithoutErrorAndUserPauseAreNoFailures() {
        val dog = PlaybackWatchdog(true, 5)
        dog.onLoadStarted(0)
        assertEquals(WatchdogAction.None, dog.onTick(input(100_000, pos = 3000.0, eof = true, live = false)))
        assertEquals(WatchdogAction.None, dog.onTick(input(200_000, pos = 3000.0, paused = true)))
        assertEquals(WatchdogAction.None, dog.onTick(input(300_000, pos = 3000.0, paused = true)))
    }

    @Test
    fun movingPositionResetsCounterAfter30Seconds() {
        val dog = PlaybackWatchdog(true, 3)
        dog.onLoadStarted(0)
        assertTrue(dog.onTick(input(1_000, error = true)) is WatchdogAction.Reconnect)
        assertEquals(1, dog.attempts)
        var t = 5_000L
        var pos = 1.0
        while (t <= 40_000) {
            dog.onTick(input(t, pos = pos))
            t += 1_000
            pos += 1.0
        }
        assertEquals(0, dog.attempts)
    }

    @Test
    fun disabledWatchdogDoesNothing() {
        val dog = PlaybackWatchdog(false, 5)
        assertEquals(WatchdogAction.None, dog.onTick(input(1_000, error = true)))
    }

    @Test
    fun audioOnlyWithAdvancingPositionIsHealthy() {
        val dog = PlaybackWatchdog(true, 5)
        dog.onLoadStarted(0)
        for (s in 1..60) {
            val i = WatchdogInput(s * 1000L, s.toDouble(), false, false, true, false, false, true, hasVideo = false)
            assertEquals(WatchdogAction.None, dog.onTick(i))
        }
    }
}

class PlayerRegistryTest {
    @Test
    fun enforcesLimitAndReleases() {
        PlayerRegistry.resetForTest()
        repeat(PlayerRegistry.MAX_PLAYERS) { PlayerRegistry.register() }
        val e = assertFailsWith<IllegalStateException> { PlayerRegistry.register() }
        assertTrue("players" in (e.message ?: ""))
        PlayerRegistry.unregister()
        PlayerRegistry.register()
        assertEquals(PlayerRegistry.MAX_PLAYERS, PlayerRegistry.activeCount)
        PlayerRegistry.resetForTest()
        assertEquals(0, PlayerRegistry.activeCount)
    }
}

class MpvRedactionAndDelayTest {
    @Test
    fun errorTextsLoseCredentials() {
        val text = MpvPlayer.sanitize("Failed to open http://host:8080/live/alice/secret/42.ts?token=abc123")
        assertFalse("alice" in text)
        assertFalse("secret" in text)
        assertFalse("abc123" in text)
    }

    @Test
    fun audioDelayIsMappedToSeconds() {
        assertEquals("0.000", PlayerSettings().toMpvOptions()["audio-delay"])
        assertEquals("-0.250", PlayerSettings(audioDelayMs = -250).toMpvOptions()["audio-delay"])
        assertEquals("1.500", PlayerSettings(audioDelayMs = 1500).toMpvOptions()["audio-delay"])
    }
}
