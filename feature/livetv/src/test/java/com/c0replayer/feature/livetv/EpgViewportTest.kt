package com.c0replayer.feature.livetv

import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.epg.EpgViewport
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EpgViewportTest {
    private val hour = 3_600_000L
    private val viewport = EpgViewport(timelineStartMs = 0, timelineEndMs = 24 * hour, pxPerMinute = 4f, viewportWidthPx = 960f)

    private fun program(start: Long, end: Long) = EpgProgram(id = start, sourceId = 1, epgChannelId = "c", startMs = start, endMs = end, title = "P$start")

    @Test
    fun scrollIsClampedToTimeline() {
        assertThat(viewport.totalWidthPx).isEqualTo(24 * 60 * 4f)
        assertThat(viewport.clampScroll(-50f)).isEqualTo(0f)
        assertThat(viewport.clampScroll(1e9f)).isEqualTo(viewport.totalWidthPx - 960f)
    }

    @Test
    fun chunkIndexChangesOnlyEvery30Minutes() {
        assertThat(viewport.chunkIndex(0f)).isEqualTo(0)
        assertThat(viewport.chunkIndex(119f)).isEqualTo(0) // 30 min * 4 px = 120 px
        assertThat(viewport.chunkIndex(120f)).isEqualTo(1)
    }

    @Test
    fun windowIncludesBufferAndViewport() {
        val window = viewport.windowForChunk(10) // 5 h
        // 2 Chunks Puffer links (= 1 h), Viewport 960 px = 4 h (+1 Chunk), 2 Chunks rechts
        assertThat(window.first).isEqualTo(4 * hour)
        assertThat(window.last + 1).isEqualTo(5 * hour + (8 + 1 + 2) * 30 * 60_000L)
    }

    @Test
    fun visibleProgramsCullsOutsideWindow() {
        val programs = (0 until 48).map { program(it * hour / 2, (it + 1) * hour / 2) }
        val visible = viewport.visiblePrograms(programs, (3 * hour) until (5 * hour))
        assertThat(visible.map { it.startMs }).containsExactly(3 * hour, 7 * hour / 2, 4 * hour, 9 * hour / 2).inOrder()
        assertThat(viewport.visiblePrograms(emptyList(), 0L until hour)).isEmpty()
        // Sendung, die vor dem Fenster beginnt und hineinragt, bleibt sichtbar
        val long = listOf(program(0, 10 * hour))
        assertThat(viewport.visiblePrograms(long, (3 * hour) until (4 * hour))).hasSize(1)
    }
}
