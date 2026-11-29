package com.c0replayer.feature.playerui.gesture

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GestureMathTest {

    @Test
    fun `detectAxis bleibt offen unterhalb der Schwelle`() {
        assertThat(GestureMath.detectAxis(dx = 5f, dy = -4f, slop = 8f)).isEqualTo(GestureAxis.NONE)
    }

    @Test
    fun `detectAxis erkennt horizontale und vertikale Wischrichtung`() {
        assertThat(GestureMath.detectAxis(dx = 40f, dy = 10f, slop = 8f)).isEqualTo(GestureAxis.HORIZONTAL)
        assertThat(GestureMath.detectAxis(dx = -40f, dy = 10f, slop = 8f)).isEqualTo(GestureAxis.HORIZONTAL)
        assertThat(GestureMath.detectAxis(dx = 10f, dy = -40f, slop = 8f)).isEqualTo(GestureAxis.VERTICAL)
        // Gleichstand zählt als vertikal (Helligkeit/Lautstärke hat Vorrang vor versehentlichem Spulen).
        assertThat(GestureMath.detectAxis(dx = 20f, dy = 20f, slop = 8f)).isEqualTo(GestureAxis.VERTICAL)
    }

    @Test
    fun `zoneFor teilt den Bildschirm in linke und rechte Haelfte`() {
        assertThat(GestureMath.zoneFor(x = 100f, width = 1000f)).isEqualTo(GestureZone.LEFT)
        assertThat(GestureMath.zoneFor(x = 499f, width = 1000f)).isEqualTo(GestureZone.LEFT)
        assertThat(GestureMath.zoneFor(x = 500f, width = 1000f)).isEqualTo(GestureZone.RIGHT)
        assertThat(GestureMath.zoneFor(x = 900f, width = 1000f)).isEqualTo(GestureZone.RIGHT)
    }

    @Test
    fun `adjustLevel erhoeht beim Wischen nach oben und senkt beim Wischen nach unten`() {
        assertThat(GestureMath.adjustLevel(start = 0.5f, dragDy = -500f, height = 2000f)).isWithin(1e-4f).of(0.75f)
        assertThat(GestureMath.adjustLevel(start = 0.5f, dragDy = 1000f, height = 2000f)).isWithin(1e-4f).of(0.0f)
    }

    @Test
    fun `adjustLevel klemmt auf Minimum und Maximum`() {
        assertThat(GestureMath.adjustLevel(start = 0.9f, dragDy = -5000f, height = 2000f)).isEqualTo(1f)
        assertThat(GestureMath.adjustLevel(start = 0.1f, dragDy = 5000f, height = 2000f, min = 0.01f)).isEqualTo(0.01f)
        assertThat(GestureMath.adjustLevel(start = 0.4f, dragDy = 100f, height = 0f)).isEqualTo(0.4f)
    }

    @Test
    fun `volumeIndex und volumeLevel rechnen zwischen Pegel und Lautstaerkestufe um`() {
        assertThat(GestureMath.volumeIndex(level = 0.5f, maxVolume = 15)).isEqualTo(8)
        assertThat(GestureMath.volumeIndex(level = 1.5f, maxVolume = 15)).isEqualTo(15)
        assertThat(GestureMath.volumeIndex(level = -1f, maxVolume = 15)).isEqualTo(0)
        assertThat(GestureMath.volumeIndex(level = 0.7f, maxVolume = 0)).isEqualTo(0)
        assertThat(GestureMath.volumeLevel(index = 5, maxVolume = 10)).isWithin(1e-4f).of(0.5f)
        assertThat(GestureMath.percent(0.456f)).isEqualTo(46)
    }

    @Test
    fun `seekTarget rechnet Wischstrecke in Spulweg um und klemmt auf Dauer`() {
        // Halbe Breite nach rechts = 60 s
        assertThat(GestureMath.seekTarget(startPositionMs = 100_000, dragDx = 500f, width = 1000f, durationMs = 600_000))
            .isEqualTo(160_000)
        // Viertel Breite nach links = -30 s
        assertThat(GestureMath.seekTarget(startPositionMs = 100_000, dragDx = -250f, width = 1000f, durationMs = 600_000))
            .isEqualTo(70_000)
        // Klemmung am Anfang und Ende
        assertThat(GestureMath.seekTarget(startPositionMs = 10_000, dragDx = -1000f, width = 1000f, durationMs = 600_000))
            .isEqualTo(0)
        assertThat(GestureMath.seekTarget(startPositionMs = 590_000, dragDx = 1000f, width = 1000f, durationMs = 600_000))
            .isEqualTo(600_000)
        // Unbekannte Dauer: nur untere Grenze
        assertThat(GestureMath.seekTarget(startPositionMs = 0, dragDx = 1000f, width = 1000f, durationMs = 0))
            .isEqualTo(GestureMath.SEEK_FULL_WIDTH_MS)
    }

    @Test
    fun `initialBrightness bevorzugt Fensterwert, dann Systemwert, sonst Mitte`() {
        assertThat(GestureMath.initialBrightness(windowBrightness = 0.3f, systemBrightness = 255)).isEqualTo(0.3f)
        assertThat(GestureMath.initialBrightness(windowBrightness = -1f, systemBrightness = 51)).isWithin(1e-4f).of(0.2f)
        assertThat(GestureMath.initialBrightness(windowBrightness = -1f, systemBrightness = null)).isEqualTo(0.5f)
        assertThat(GestureMath.initialBrightness(windowBrightness = 0f, systemBrightness = null)).isEqualTo(GestureMath.MIN_BRIGHTNESS)
    }
}

class ChannelZapTest {
    private fun ch(id: Long, number: Int? = null) =
        com.c0replayer.core.model.Channel(id = id, sourceId = 1, remoteId = "$id", name = "Sender $id", number = number, streamUrl = "u")

    @org.junit.Test
    fun zapStep_requiresThresholdAndMapsDirection() {
        com.google.common.truth.Truth.assertThat(GestureMath.zapStep(-50f, 1000f)).isEqualTo(0)
        com.google.common.truth.Truth.assertThat(GestureMath.zapStep(-300f, 1000f)).isEqualTo(1)
        com.google.common.truth.Truth.assertThat(GestureMath.zapStep(300f, 1000f)).isEqualTo(-1)
        com.google.common.truth.Truth.assertThat(GestureMath.zapStep(300f, 0f)).isEqualTo(0)
    }

    @org.junit.Test
    fun neighbor_wrapsAroundAndHandlesEdgeCases() {
        val list = listOf(ch(1, 1), ch(2), ch(3))
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(list, 1, 1)?.id).isEqualTo(2)
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(list, 1, -1)?.id).isEqualTo(3)
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(list, 3, 1)?.id).isEqualTo(1)
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(list, 99, 1)?.id).isEqualTo(1)
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(listOf(ch(1)), 1, 1)).isNull()
        com.google.common.truth.Truth.assertThat(ChannelZap.neighbor(list, 1, 0)).isNull()
        com.google.common.truth.Truth.assertThat(ChannelZap.label(list.first())).isEqualTo("1  Sender 1")
    }
}
