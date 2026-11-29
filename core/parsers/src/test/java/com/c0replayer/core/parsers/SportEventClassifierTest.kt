package com.c0replayer.core.parsers

import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SportEventClassifierTest {
    private val classifier = SportEventClassifier()

    @Test
    fun detectsLiveMatches() {
        val result = classifier.classify("FC Bayern München vs. Borussia Dortmund", null, listOf("Fußball"), liveFlag = false)
        assertThat(result.isSport).isTrue()
        assertThat(result.isLive).isTrue()
        assertThat(classifier.classify("Formel 1: Großer Preis von Monaco", "Live", emptyList(), false).isSport).isTrue()
        assertThat(classifier.classify("Lakers @ Celtics", null, listOf("Basketball"), false).isSport).isTrue()
    }

    @Test
    fun rejectsNonSportAndHighlights() {
        assertThat(classifier.classify("Tatort", "Der Fall", listOf("Krimi"), false).isSport).isFalse()
        assertThat(classifier.classify("Bundesliga Highlights", null, listOf("Sport"), false).isSport).isFalse()
        assertThat(classifier.classify("Sportschau Nachrichten", null, listOf("News"), false).isSport).isFalse()
        // "f1" darf nicht in Wörtern wie "staffel1x" matchen
        assertThat(classifier.classify("Staffelf1nale", null, emptyList(), false).isSport).isFalse()
    }
}
