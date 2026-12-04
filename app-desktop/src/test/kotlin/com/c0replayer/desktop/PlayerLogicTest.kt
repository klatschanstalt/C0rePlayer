package com.c0replayer.desktop

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.desktop.ui.player.AudioDelayLogic
import com.c0replayer.desktop.ui.player.ChannelNav
import com.c0replayer.desktop.ui.player.NowNext
import com.c0replayer.desktop.ui.player.SleepTimerState
import com.c0replayer.desktop.ui.player.SpeedLogic
import com.c0replayer.desktop.ui.player.VideoVariants
import com.c0replayer.desktop.ui.player.ZapHistory
import com.c0replayer.desktop.ui.player.ZoomMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerLogicTest {
    @Test
    fun audioDelayIsClampedAndFormatted() {
        assertEquals(2000, AudioDelayLogic.clamp(5000))
        assertEquals(-2000, AudioDelayLogic.clamp(-5000))
        assertEquals(2000, AudioDelayLogic.step(1980, 50))
        assertEquals(-50, AudioDelayLogic.step(0, -AudioDelayLogic.STEP_MS))
        assertEquals("0.250", AudioDelayLogic.toMpvSeconds(250))
        assertEquals("-2.000", AudioDelayLogic.toMpvSeconds(-9999))
        assertEquals(-300, AudioDelayLogic.fromMpvSeconds("-0.3"))
        assertEquals(0, AudioDelayLogic.fromMpvSeconds(null))
        assertEquals("+50 ms", AudioDelayLogic.label(50))
    }

    @Test
    fun speedStepsStayInRange() {
        assertEquals(0.5, SpeedLogic.STEPS.first())
        assertEquals(2.0, SpeedLogic.STEPS.last())
        assertEquals(1.25, SpeedLogic.step(1.0, 1))
        assertEquals(0.75, SpeedLogic.step(1.0, -1))
        assertEquals(2.0, SpeedLogic.step(2.0, 1))
        assertEquals(0.5, SpeedLogic.step(0.5, -1))
        assertEquals(1.25, SpeedLogic.step(1.1, 1)) // unbekannter Wert: ab 1.0 gerechnet
        assertEquals("1.50", SpeedLogic.toMpv(1.5))
        assertEquals("2.00", SpeedLogic.toMpv(9.0))
    }

    @Test
    fun zoomModesMapToMpvOptions() {
        assertEquals(
            listOf("keepaspect" to "yes", "panscan" to "0.0", "video-aspect-override" to "-1"),
            ZoomMode.FIT.mpvOptions(),
        )
        assertEquals("no", ZoomMode.FILL.mpvOptions().first { it.first == "keepaspect" }.second)
        assertEquals("1.0", ZoomMode.ZOOM.mpvOptions().first { it.first == "panscan" }.second)
        assertEquals("16:9", ZoomMode.RATIO_16_9.mpvOptions().first { it.first == "video-aspect-override" }.second)
        assertEquals("4:3", ZoomMode.RATIO_4_3.mpvOptions().first { it.first == "video-aspect-override" }.second)
        assertEquals(ZoomMode.FIT, ZoomMode.RATIO_4_3.next())
        assertEquals(ZoomMode.FILL, ZoomMode.FIT.next())
    }

    @Test
    fun sleepTimerLifecycle() {
        val off = SleepTimerState()
        assertFalse(off.active)
        val running = off.startMinutes(15, 1_000)
        assertTrue(running.active)
        assertEquals(15 * 60_000L, running.remainingMs(1_000))
        assertEquals(0L, running.remainingMs(10_000_000))
        assertFalse(running.isExpired(1_000 + 15 * 60_000L - 1))
        assertTrue(running.isExpired(1_000 + 15 * 60_000L))
        assertFalse(running.cancel().active)
        assertTrue(off.endOfItem().atEndOfItem)
        assertNull(off.endOfItem().remainingMs(0))
    }

    @Test
    fun sleepTimerCyclesThroughSteps() {
        var s = SleepTimerState()
        val seen = mutableListOf<Int?>()
        repeat(SleepTimerState.MINUTES.size) {
            s = s.cycle(0, allowEndOfItem = true)
            seen += SleepTimerState.MINUTES[s.step]
        }
        assertEquals<List<Int?>>(SleepTimerState.MINUTES.toList(), seen)
        s = s.cycle(0, allowEndOfItem = true)
        assertTrue(s.atEndOfItem)
        assertFalse(s.cycle(0, allowEndOfItem = true).active)
        // Live: kein „Ende der Folge“, nach der letzten Minutenstufe aus.
        var live = SleepTimerState()
        repeat(SleepTimerState.MINUTES.size) { live = live.cycle(0, allowEndOfItem = false) }
        assertFalse(live.cycle(0, allowEndOfItem = false).active)
    }

    private fun channel(id: Long) = Channel(id = id, sourceId = 1, remoteId = "r$id", name = "C$id", streamUrl = "x")

    @Test
    fun channelNavigationWrapsAndRecalls() {
        val list = listOf(channel(1), channel(2), channel(3))
        assertEquals(2L, ChannelNav.neighbor(list, 1, 1)?.id)
        assertEquals(3L, ChannelNav.neighbor(list, 1, -1)?.id)
        assertEquals(1L, ChannelNav.neighbor(list, 3, 1)?.id)
        assertEquals(1L, ChannelNav.neighbor(list, 99, 1)?.id)
        assertNull(ChannelNav.neighbor(listOf(channel(1)), 1, 1))
        val history = ZapHistory()
        assertNull(history.previousId)
        history.onPlayed(1)
        history.onPlayed(2)
        assertEquals(1L, history.previousId)
        history.onPlayed(2)
        assertEquals(1L, history.previousId)
        history.onPlayed(1)
        assertEquals(2L, history.previousId)
    }

    @Test
    fun nowNextPicksCurrentAndFollowingProgram() {
        fun p(start: Long, end: Long, title: String) = EpgProgram(sourceId = 1, epgChannelId = "e", startMs = start, endMs = end, title = title)
        val programs = listOf(p(200, 300, "B"), p(0, 100, "A0"), p(100, 200, "A"), p(300, 400, "C"))
        val (now, next) = NowNext.pick(programs, 150)
        assertEquals("A", now?.title)
        assertEquals("B", next?.title)
        val (gapNow, gapNext) = NowNext.pick(listOf(p(500, 600, "X")), 150)
        assertNull(gapNow)
        assertEquals("X", gapNext?.title)
    }

    @Test
    fun videoVariantsAreParsedAndSortedByHeight() {
        val json = """[{"id":1,"type":"video","selected":true,"demux-w":1280,"demux-h":720,"hls-bitrate":2000000,"codec":"h264"},
            {"id":2,"type":"video","demux-h":1080,"hls-bitrate":5000000},{"id":3,"type":"audio"}]"""
        val variants = VideoVariants.parse(json)
        assertEquals(listOf(2, 1), variants.map { it.id })
        assertEquals("1080p · 5.0 Mbit/s", variants[0].label)
        assertEquals("720p · 2.0 Mbit/s · h264", variants[1].label)
        assertTrue(variants[1].selected)
        assertTrue(VideoVariants.parse("kaputt").isEmpty())
        assertTrue(VideoVariants.parse(null).isEmpty())
    }
}
