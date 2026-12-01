package com.c0replayer.feature.playerui

import com.c0replayer.core.player.pip.PlaybackTarget
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MiniPlayerLayoutTest {
    @Test
    fun cardWidth_phoneIs42Percent_tabletCappedAt360() {
        assertThat(MiniPlayerLayout.cardWidthDp(400f)).isWithin(0.01f).of(168f)
        assertThat(MiniPlayerLayout.cardWidthDp(1200f)).isEqualTo(360f)
    }

    @Test
    fun nearestCorner_snapsToQuadrant() {
        assertThat(MiniPlayerLayout.nearestCorner(10f, 10f, 100f, 100f)).isEqualTo(0)
        assertThat(MiniPlayerLayout.nearestCorner(90f, 10f, 100f, 100f)).isEqualTo(1)
        assertThat(MiniPlayerLayout.nearestCorner(10f, 90f, 100f, 100f)).isEqualTo(2)
        assertThat(MiniPlayerLayout.nearestCorner(90f, 90f, 100f, 100f)).isEqualTo(3)
    }

    @Test
    fun target_mapsZeroToNull() {
        val t = PlaybackTarget(channelId = 7, progressKey = "k").toMiniTarget()
        assertThat(t).isEqualTo(MiniPlayerTarget(7L, null, null, null, "k"))
    }
}
