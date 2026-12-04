package com.c0replayer.desktop.ui

import com.c0replayer.core.model.SourceConfig

/** Erkennt unverschlüsselte http://-Adressen (SEC-01), für die der Quellen-Editor einen Warnhinweis zeigt (wie Android). */
object CleartextWarning {
    fun isCleartext(url: String): Boolean = url.trim().startsWith("http://", ignoreCase = true)
}

/** Bestand einer Quelle für die Quellenliste. */
data class SourceStats(val channels: Int, val movies: Int, val series: Int, val programs: Int)

/** Reine Eingaberegeln des Quellen-Editors (JVM-testbar). */
object SourceRules {
    const val MIN_EPG_OFFSET = -720
    const val MAX_EPG_OFFSET = 720

    /** Erlaubt Zwischenstände der Eingabe: leer, nur „-“ oder eine ganze Zahl. */
    fun isOffsetInput(value: String): Boolean = value.isEmpty() || value == "-" || value.toIntOrNull() != null

    /** Zeitversatz in Minuten, auf −720…720 begrenzt; ungültig/leer ergibt 0. */
    fun parseOffset(value: String): Int = value.toIntOrNull()?.coerceIn(MIN_EPG_OFFSET, MAX_EPG_OFFSET) ?: 0
}
