package com.c0replayer.core.common.text

import java.text.Normalizer

object TextNormalizer {
    private val diacritics = "\\p{InCombiningDiacriticalMarks}+".toRegex()
    private val ftsUnsafe = "[^\\p{L}\\p{N}]+".toRegex()

    /** Entfernt Akzente und vereinheitlicht Groß-/Kleinschreibung ("Café" → "cafe", "Fußball" → "fussball"). */
    fun fold(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD).replace(diacritics, "").lowercase().replace("ß", "ss")

    /**
     * Baut aus Benutzereingaben eine sichere FTS-MATCH-Abfrage mit Präfixsuche, die sowohl
     * mit FTS5 als auch mit dem FTS4-Fallback kompatibel ist: "Sky Sport" → "sky* sport*".
     * Es bleiben nur Buchstaben/Ziffern übrig und alles wird kleingeschrieben, damit keine
     * FTS-Operatoren (AND/OR/NOT/NEAR) oder Sonderzeichen injiziert werden können.
     */
    fun toFtsQuery(raw: String, maxTokens: Int = 8): String? {
        val tokens = raw.split(ftsUnsafe)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .take(maxTokens)
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }
}
