package com.c0replayer.feature.playerui

import androidx.media3.common.MimeTypes
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.AspectMode
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.feature.playerui.components.snapAudioDelay
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlayerTextTest {

    @Test
    fun `episodeTitle formatiert Serie, Code und Titel`() {
        assertThat(PlayerText.episodeTitle("Serie", 1, 2, "Titel")).isEqualTo("Serie · S01E02 Titel")
        assertThat(PlayerText.episodeTitle("Serie", 12, 105, null)).isEqualTo("Serie · S12E105")
        assertThat(PlayerText.episodeTitle(null, 3, 4, "Pilot")).isEqualTo("S03E04 Pilot")
        assertThat(PlayerText.episodeTitle("  ", 1, 1, "  ")).isEqualTo("S01E01")
    }

    @Test
    fun `subtitleMimeType erkennt die Dateiendung`() {
        assertThat(PlayerText.subtitleMimeType("film.de.srt")).isEqualTo(MimeTypes.APPLICATION_SUBRIP)
        assertThat(PlayerText.subtitleMimeType("film.VTT")).isEqualTo(MimeTypes.TEXT_VTT)
        assertThat(PlayerText.subtitleMimeType("anime.ass")).isEqualTo(MimeTypes.TEXT_SSA)
        assertThat(PlayerText.subtitleMimeType("alt.ssa")).isEqualTo(MimeTypes.TEXT_SSA)
        assertThat(PlayerText.subtitleMimeType("doku.ttml")).isEqualTo(MimeTypes.APPLICATION_TTML)
    }

    @Test
    fun `subtitleMimeType ignoriert Query und faellt auf SubRip zurueck`() {
        assertThat(PlayerText.subtitleMimeType("https://example.invalid/dl/abc.vtt?token=x#frag")).isEqualTo(MimeTypes.TEXT_VTT)
        assertThat(PlayerText.subtitleMimeType("https://example.invalid/dl/abc")).isEqualTo(MimeTypes.APPLICATION_SUBRIP)
        assertThat(PlayerText.subtitleMimeType(null)).isEqualTo(MimeTypes.APPLICATION_SUBRIP)
    }

    @Test
    fun `nextAspect rotiert durch alle Modi`() {
        assertThat(PlayerText.nextAspect(AspectMode.FIT)).isEqualTo(AspectMode.FILL)
        assertThat(PlayerText.nextAspect(AspectMode.FILL)).isEqualTo(AspectMode.ZOOM)
        assertThat(PlayerText.nextAspect(AspectMode.ZOOM)).isEqualTo(AspectMode.FIT)
    }

    @Test
    fun `aspectLabelRes liefert je Modus eine eigene String-Ressource`() {
        assertThat(PlayerText.aspectLabelRes(AspectMode.FIT)).isEqualTo(R.string.playerui_aspect_fit)
        assertThat(AspectMode.entries.map(PlayerText::aspectLabelRes).toSet()).hasSize(AspectMode.entries.size)
    }

    @Test
    fun `subtitleSearchLanguage nutzt Praeferenz oder Geraetesprache`() {
        assertThat(PlayerText.subtitleSearchLanguage("DE", "en")).isEqualTo("de")
        assertThat(PlayerText.subtitleSearchLanguage(null, "pt-BR")).isEqualTo("pt")
        assertThat(PlayerText.subtitleSearchLanguage(" ", "")).isEqualTo("en")
    }

    @Test
    fun `seekPreview zeigt Vorzeichen und Zielzeit`() {
        assertThat(PlayerText.seekPreview(30_000, 754_000, TimeFormat::formatDuration)).isEqualTo("+0:30 · 12:34")
        assertThat(PlayerText.seekPreview(-65_000, 190_000, TimeFormat::formatDuration)).isEqualTo("-1:05 · 3:10")
    }

    @Test
    fun `snapAudioDelay rastet auf 50 ms und klemmt auf den Bereich`() {
        assertThat(snapAudioDelay(123f)).isEqualTo(100)
        assertThat(snapAudioDelay(-126f)).isEqualTo(-150)
        assertThat(snapAudioDelay(5000f)).isEqualTo(2000)
        assertThat(snapAudioDelay(-5000f)).isEqualTo(-2000)
    }

    @Test
    fun `parseProgressKey zerlegt Schluessel aus WatchProgress keyFor`() {
        assertThat(PlayerText.parseProgressKey("movie:123")).isEqualTo(ProgressType.MOVIE to 123L)
        assertThat(PlayerText.parseProgressKey("episode:456")).isEqualTo(ProgressType.EPISODE to 456L)
        assertThat(PlayerText.parseProgressKey(WatchProgress.keyFor(ProgressType.CATCHUP, 9)))
            .isEqualTo(ProgressType.CATCHUP to 9L)
    }

    @Test
    fun `parseProgressKey verwirft ungueltige Schluessel`() {
        assertThat(PlayerText.parseProgressKey(null)).isNull()
        assertThat(PlayerText.parseProgressKey("movie")).isNull()
        assertThat(PlayerText.parseProgressKey("serie:12")).isNull()
        assertThat(PlayerText.parseProgressKey("movie:abc")).isNull()
        assertThat(PlayerText.parseProgressKey(":5")).isNull()
        assertThat(PlayerText.parseProgressKey("episode:0")).isNull()
    }
}
