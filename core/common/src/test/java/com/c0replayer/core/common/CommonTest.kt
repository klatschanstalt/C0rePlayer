package com.c0replayer.core.common

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.common.text.TextNormalizer
import com.c0replayer.core.common.time.TimeFormat
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import org.junit.Test

class CommonTest {
    @Test
    fun appResult_mapsAndCatches() {
        val ok = appRunCatching { 21 }.map { it * 2 }
        assertThat(ok.getOrNull()).isEqualTo(42)

        val failed = appRunCatching<Int> { throw IOException("offline") }
        assertThat(failed).isInstanceOf(AppResult.Error::class.java)
        assertThat((failed as AppResult.Error).error).isInstanceOf(AppError.Network::class.java)
    }

    @Test
    fun stableId_isDeterministicAndSeparatesParts() {
        assertThat(StableId.of(1L, "abc")).isEqualTo(StableId.of(1L, "abc"))
        assertThat(StableId.of("ab", "c")).isNotEqualTo(StableId.of("a", "bc"))
        assertThat(StableId.of(1L, "x")).isGreaterThan(0L)
        val ids = (0 until 100_000).map { StableId.of(7L, "live", it) }.toSet()
        assertThat(ids).hasSize(100_000)
    }

    @Test
    fun timeFormat_formatsDurations() {
        assertThat(TimeFormat.formatDuration(3_725_000)).isEqualTo("1:02:05")
        assertThat(TimeFormat.formatDuration(65_000)).isEqualTo("1:05")
        assertThat(TimeFormat.formatDuration(-5)).isEqualTo("0:00")
        assertThat(TimeFormat.formatSignedMillis(150)).isEqualTo("+150 ms")
        assertThat(TimeFormat.formatBytes(1536)).isEqualTo("1.5 KB")
        assertThat(TimeFormat.floorToSlot(45 * 60_000L, 30)).isEqualTo(30 * 60_000L)
        assertThat(TimeFormat.progress(0, 100, 50)).isEqualTo(0.5f)
    }

    @Test
    fun ftsQuery_isSanitized() {
        assertThat(TextNormalizer.toFtsQuery("Sky Sport")).isEqualTo("sky* sport*")
        assertThat(TextNormalizer.toFtsQuery("  \"; DROP OR --")).isEqualTo("drop* or*")
        assertThat(TextNormalizer.toFtsQuery("   ")).isNull()
        assertThat(TextNormalizer.fold("Café ÜBER")).isEqualTo("cafe uber")
        assertThat(TextNormalizer.fold("Fußball")).isEqualTo("fussball")
    }
}
