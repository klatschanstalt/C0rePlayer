package com.c0replayer.core.player

import com.c0replayer.core.player.engine.StallWatchdog
import com.c0replayer.core.player.engine.StallWatchdog.Kind
import com.c0replayer.core.player.engine.StallWatchdog.Phase
import com.c0replayer.core.player.engine.StallWatchdog.Sample
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StallWatchdogTest {

    private var now = 0L
    private fun watchdog(maxAttempts: Int = 3) = StallWatchdog({ now }, StallWatchdog.Config(maxAttempts = maxAttempts))

    private fun buffering(live: Boolean) = Sample(Phase.BUFFERING, playWhenReady = true, isLive = live, positionMs = 0)
    private fun ready(live: Boolean, pos: Long, frames: Long = 0, video: Boolean = false) =
        Sample(Phase.READY, playWhenReady = true, isLive = live, positionMs = pos, renderedFrames = frames, videoActive = video)

    @Test
    fun liveBuffering_triggersAfter15s() {
        val w = watchdog()
        assertThat(w.check(buffering(true))).isNull()
        now = 14_900
        assertThat(w.check(buffering(true))).isNull()
        now = 15_000
        val verdict = w.check(buffering(true))!!
        assertThat(verdict.kind).isEqualTo(Kind.BUFFERING)
        assertThat(verdict.attempt).isEqualTo(1)
        assertThat(verdict.delayMs).isEqualTo(500)
        assertThat(verdict.exhausted).isFalse()
    }

    @Test
    fun vodBuffering_needs20s() {
        val w = watchdog()
        w.check(buffering(false))
        now = 19_999
        assertThat(w.check(buffering(false))).isNull()
        now = 20_000
        assertThat(w.check(buffering(false))!!.kind).isEqualTo(Kind.BUFFERING)
    }

    @Test
    fun pause_resetsWindow() {
        val w = watchdog()
        w.check(buffering(true))
        now = 10_000
        assertThat(w.check(buffering(true).copy(playWhenReady = false))).isNull()
        now = 20_000
        assertThat(w.check(buffering(true))).isNull() // Fenster beginnt neu
        now = 35_000
        assertThat(w.check(buffering(true))).isNotNull()
    }

    @Test
    fun liveFrozenPosition_triggers_butVodDoesNot() {
        val live = watchdog()
        live.check(ready(true, 1_000))
        now = 10_000
        assertThat(live.check(ready(true, 1_000))!!.kind).isEqualTo(Kind.POSITION_FROZEN)

        now = 0
        val vod = watchdog()
        vod.check(ready(false, 1_000))
        now = 60_000
        assertThat(vod.check(ready(false, 1_000))).isNull()
    }

    @Test
    fun advancingPosition_isHealthy() {
        val w = watchdog()
        var pos = 0L
        repeat(60) {
            now += 500
            pos += 500
            assertThat(w.check(ready(true, pos))).isNull()
        }
    }

    @Test
    fun frozenFrames_triggerEvenWhenPositionAdvances() {
        val w = watchdog()
        var pos = 0L
        var verdict: StallWatchdog.Verdict? = null
        while (verdict == null && now < 30_000) {
            verdict = w.check(ready(false, pos, frames = 100, video = true))
            now += 500
            pos += 500
        }
        assertThat(verdict!!.kind).isEqualTo(Kind.FRAMES_FROZEN)
    }

    @Test
    fun framesIgnoredWithoutActiveVideo() {
        val w = watchdog()
        var pos = 0L
        repeat(80) {
            assertThat(w.check(ready(false, pos, frames = 5, video = false))).isNull()
            now += 500
            pos += 500
        }
    }

    @Test
    fun backoffDoublesAndExhausts() {
        val w = watchdog(maxAttempts = 2)
        val delays = mutableListOf<Long>()
        var last: StallWatchdog.Verdict? = null
        repeat(3) {
            w.check(buffering(true))
            now += 15_000
            last = w.check(buffering(true))!!
            delays += last!!.delayMs
        }
        assertThat(delays).containsExactly(500L, 1_000L, 2_000L).inOrder()
        assertThat(last!!.exhausted).isTrue()
    }

    @Test
    fun healthyPlayback_resetsAttempts() {
        val w = watchdog()
        w.check(buffering(true))
        now += 15_000
        assertThat(w.check(buffering(true))!!.attempt).isEqualTo(1)
        var pos = 0L
        repeat(25) {
            now += 500
            pos += 500
            w.check(ready(true, pos))
        }
        assertThat(w.attempts).isEqualTo(0)
    }

    @Test
    fun backoffIsCappedAt16s() {
        val w = watchdog(maxAttempts = 50)
        var delay = 0L
        repeat(10) {
            w.check(buffering(true))
            now += 15_000
            delay = w.check(buffering(true))!!.delayMs
        }
        assertThat(delay).isEqualTo(16_000)
    }
}
