package com.c0replayer.core.parsers.xmltv

import com.c0replayer.core.common.text.TextNormalizer
import javax.inject.Inject

/**
 * Heuristische Erkennung von Live-Sport-Events in EPG-Daten (für die Event-Carousels auf dem Startbildschirm).
 *
 * Bewertet XMLTV-Kategorien, Titel-Schlüsselwörter, Begegnungsmuster ("A vs. B", "A - B") und das
 * `<live/>`-Flag. Wiederholungen/Highlights/Magazine werden abgewertet.
 */
class SportEventClassifier @Inject constructor() {

    data class Classification(val isSport: Boolean, val isLive: Boolean, val score: Int)

    fun classify(programme: XmltvProgramme): Classification =
        classify(programme.title, programme.subtitle, programme.categories, programme.isLiveFlag)

    fun classify(title: String, subtitle: String?, categories: List<String>, liveFlag: Boolean): Classification {
        val foldedTitle = TextNormalizer.fold(title)
        val foldedAll = buildString {
            append(foldedTitle)
            subtitle?.let { append(' ').append(TextNormalizer.fold(it)) }
        }
        val foldedCategories = categories.map(TextNormalizer::fold)

        var score = 0
        if (foldedCategories.any { cat -> SPORT_CATEGORIES.any { it in cat } }) score += 3
        if (SPORT_KEYWORDS.any { containsWord(foldedAll, it) }) score += 2
        val matchup = MATCHUP.containsMatchIn(title)
        if (matchup) score += 2
        val liveMarker = liveFlag || LIVE_MARKERS.any { containsWord(foldedAll, it) }
        if (liveMarker && score > 0) score += 1
        if (NEGATIVE_KEYWORDS.any { containsWord(foldedAll, it) }) score -= 3

        val isSport = score >= 3
        return Classification(isSport = isSport, isLive = isSport && (liveMarker || matchup), score = score)
    }

    private fun containsWord(text: String, word: String): Boolean {
        var index = text.indexOf(word)
        while (index >= 0) {
            val before = index == 0 || !text[index - 1].isLetterOrDigit()
            val afterIndex = index + word.length
            val after = afterIndex >= text.length || !text[afterIndex].isLetterOrDigit()
            if (before && after) return true
            index = text.indexOf(word, index + 1)
        }
        return false
    }

    private companion object {
        val SPORT_CATEGORIES = listOf("sport", "football", "fussball", "soccer", "basketball", "tennis", "motorsport", "boxing", "boxen")

        val SPORT_KEYWORDS = listOf(
            "bundesliga", "2. bundesliga", "champions league", "europa league", "conference league", "premier league",
            "la liga", "serie a", "ligue 1", "dfb-pokal", "dfb pokal", "fa cup", "world cup", "weltmeisterschaft", "em-qualifikation",
            "nba", "nfl", "nhl", "mlb", "ufc", "wwe", "formel 1", "formula 1", "f1", "motogp", "grand prix",
            "atp", "wta", "wimbledon", "us open", "french open", "australian open", "darts", "snooker", "handball",
            "eishockey", "ice hockey", "biathlon", "ski alpin", "skispringen", "radsport", "tour de france", "boxkampf",
            "fussball", "football", "soccer", "basketball", "tennis", "golf", "rugby", "cricket", "volleyball",
        )

        val LIVE_MARKERS = listOf("live", "livestream", "direkt", "en vivo", "en direct", "in diretta")

        val NEGATIVE_KEYWORDS = listOf(
            "highlights", "zusammenfassung", "wiederholung", "replay", "magazin", "magazine", "news", "nachrichten",
            "dokumentation", "documentary", "talk", "classics", "klassiker", "rewind", "recap",
        )

        /** "Bayern vs. Dortmund", "Bayern v Dortmund", "Bayern - Dortmund", "Bayern – Dortmund", "Lakers @ Celtics". */
        val MATCHUP = Regex("""\p{L}[\p{L}\d.'\s]{1,40}\s(?:vs\.?|v\.?|-|–|@)\s\p{L}[\p{L}\d.'\s]{1,40}""", RegexOption.IGNORE_CASE)
    }
}
