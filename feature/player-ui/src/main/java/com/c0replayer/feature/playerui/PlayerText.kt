package com.c0replayer.feature.playerui

import androidx.annotation.StringRes
import androidx.media3.common.MimeTypes
import com.c0replayer.core.model.AspectMode
import com.c0replayer.core.model.ProgressType
import java.util.Locale

/** Reine Text- und Format-Helfer der Player-Oberfläche (JVM-testbar). */
object PlayerText {
    /**
     * Zerlegt einen Fortschritts-Schlüssel im Format von `WatchProgress.keyFor` (`"{type}:{id}"`, z. B.
     * `"movie:123"`) in Typ und ID. Liefert `null` bei unbekanntem Typ oder ungültiger ID.
     */
    fun parseProgressKey(key: String?): Pair<ProgressType, Long>? {
        val trimmed = key?.trim().orEmpty()
        val separator = trimmed.indexOf(':')
        if (separator <= 0) return null
        val typeName = trimmed.substring(0, separator)
        val type = ProgressType.entries.firstOrNull { it.name.equals(typeName, ignoreCase = true) } ?: return null
        val id = trimmed.substring(separator + 1).toLongOrNull()?.takeIf { it > 0 } ?: return null
        return type to id
    }

    /** 1, 2 → "S01E02". */
    fun episodeCode(season: Int, episode: Int): String =
        String.format(Locale.ROOT, "S%02dE%02d", season.coerceAtLeast(0), episode.coerceAtLeast(0))

    /** "Serie · S01E02 Titel"; fehlende Teile werden weggelassen. */
    fun episodeTitle(seriesTitle: String?, season: Int, episode: Int, episodeTitle: String?): String {
        val code = episodeCode(season, episode)
        val right = episodeTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { "$code $it" } ?: code
        val series = seriesTitle?.trim()?.takeIf { it.isNotEmpty() }
        return if (series == null) right else "$series · $right"
    }

    /**
     * MIME-Typ einer Untertiteldatei anhand ihrer Endung (Dateiname oder URL, Query/Fragment wird ignoriert).
     * Unbekannte Endungen werden als SubRip behandelt – das Format, das OpenSubtitles standardmäßig liefert.
     */
    fun subtitleMimeType(fileNameOrUrl: String?): String {
        val path = fileNameOrUrl.orEmpty().substringBefore('?').substringBefore('#')
        val extension = path.substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (extension) {
            "vtt", "webvtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml", "dfxp", "xml" -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    /** Reihenfolge beim Umschalten des Seitenverhältnisses: Einpassen → Füllen → Zoom → Einpassen. */
    fun nextAspect(mode: AspectMode): AspectMode = when (mode) {
        AspectMode.FIT -> AspectMode.FILL
        AspectMode.FILL -> AspectMode.ZOOM
        AspectMode.ZOOM -> AspectMode.FIT
    }

    /** String-Ressource der Beschriftung eines Seitenverhältnis-Modus (Auflösung in der UI). */
    @StringRes
    fun aspectLabelRes(mode: AspectMode): Int = when (mode) {
        AspectMode.FIT -> R.string.playerui_aspect_fit
        AspectMode.FILL -> R.string.playerui_aspect_fill
        AspectMode.ZOOM -> R.string.playerui_aspect_zoom
    }

    /** Sprache für die OpenSubtitles-Suche: bevorzugte Untertitelsprache, sonst Gerätesprache (ISO-639-1). */
    fun subtitleSearchLanguage(preferred: String?, deviceLanguage: String): String =
        (preferred?.trim()?.takeIf { it.isNotEmpty() } ?: deviceLanguage.trim().ifEmpty { "en" })
            .substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)

    /** Spul-Vorschau im HUD: "+0:30 · 12:34" bzw. "-1:05 · 3:10". */
    fun seekPreview(deltaMs: Long, targetMs: Long, format: (Long) -> String): String {
        val sign = if (deltaMs < 0) "-" else "+"
        return "$sign${format(kotlin.math.abs(deltaMs))} · ${format(targetMs)}"
    }
}
