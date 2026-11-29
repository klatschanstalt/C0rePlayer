package com.c0replayer.feature.vod

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class VodFormatTest {

    @Test
    fun `runtimeOf zerlegt in Stunden und Minuten`() {
        assertThat(runtimeOf(5_400)).isEqualTo(RuntimeParts(1, 30))
        assertThat(runtimeOf(7_200)).isEqualTo(RuntimeParts(2, 0))
        assertThat(runtimeOf(2_700)).isEqualTo(RuntimeParts(0, 45))
    }

    @Test
    fun `runtimeOf zeigt mindestens eine Minute`() {
        assertThat(runtimeOf(10)).isEqualTo(RuntimeParts(0, 1))
        assertThat(runtimeOf(-5)).isEqualTo(RuntimeParts(0, 1))
    }

    @Test
    fun `formatRating folgt dem Dezimaltrenner der Locale`() {
        assertThat(formatRating(7.46, Locale.GERMANY)).isEqualTo("7,5")
        assertThat(formatRating(7.46, Locale.US)).isEqualTo("7.5")
    }
}
