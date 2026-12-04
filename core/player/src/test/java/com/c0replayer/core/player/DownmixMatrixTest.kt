package com.c0replayer.core.player

import com.c0replayer.core.player.audio.DownmixMatrix
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownmixMatrixTest {
    @Test
    fun unsupportedChannelCounts_haveNoMatrix() {
        assertThat(DownmixMatrix.stereoCoefficients(2)).isNull()
        assertThat(DownmixMatrix.stereoCoefficients(5)).isNull()
    }

    @Test
    fun surround51_mapsSidesAndDropsLfe() {
        val m = DownmixMatrix.stereoCoefficients(6)!!
        assertThat(m).hasLength(2)
        assertThat(m[0][1]).isEqualTo(0f)
        assertThat(m[1][0]).isEqualTo(0f)
        assertThat(m[0][3]).isEqualTo(0f)
        assertThat(m[1][3]).isEqualTo(0f)
        assertThat(m[0][4]).isGreaterThan(0f)
        assertThat(m[1][5]).isGreaterThan(0f)
        assertThat(m[0][5]).isEqualTo(0f)
    }

    @Test
    fun surround71_hasNoClippingRisk() {
        val m = DownmixMatrix.stereoCoefficients(8)!!
        m.forEach { row -> assertThat(row.sum()).isAtMost(1.6f) }
    }
}
