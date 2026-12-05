package com.c0replayer.core.data

import com.c0replayer.core.model.UserAgentPresets
import com.c0replayer.core.model.UserAgents
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UserAgentsTest {
    @Test
    fun singleValueIsLegacyFormat() {
        assertThat(UserAgents.parse("VLC/3.0.21 LibVLC/3.0.21")).containsExactly("VLC/3.0.21 LibVLC/3.0.21")
        assertThat(UserAgents.format(listOf("A/1"))).isEqualTo("A/1")
    }

    @Test
    fun listKeepsOrderAndDropsDuplicatesAndBlanks() {
        assertThat(UserAgents.parse("A/1\n\n  B/2 \nA/1\r\nC/3")).containsExactly("A/1", "B/2", "C/3").inOrder()
        assertThat(UserAgents.format(listOf("B", "A", "B"))).isEqualTo("B\nA")
    }

    @Test
    fun emptyInputsGiveEmptyListAndNull() {
        assertThat(UserAgents.parse(null)).isEmpty()
        assertThat(UserAgents.parse("  \n ")).isEmpty()
        assertThat(UserAgents.format(emptyList())).isNull()
    }

    @Test
    fun controlCharactersAreRemovedAgainstHeaderInjection() {
        assertThat(UserAgents.sanitize("Evil/1\u0000\u0007\tX")).isEqualTo("Evil/1X")
        assertThat(UserAgents.parse("Good/1\nEvil\u0001/2")).containsExactly("Good/1", "Evil/2").inOrder()
        assertThat(UserAgents.sanitize("\u0001\u0002")).isNull()
        assertThat(UserAgents.parse("Safe").single().any { it.isISOControl() }).isFalse()
    }

    @Test
    fun lengthAndEntryCountAreLimited() {
        assertThat(UserAgents.sanitize("x".repeat(UserAgents.MAX_LENGTH + 50))!!.length).isEqualTo(UserAgents.MAX_LENGTH)
        val many = (1..20).joinToString("\n") { "UA/$it" }
        assertThat(UserAgents.parse(many)).hasSize(UserAgents.MAX_ENTRIES)
    }

    @Test
    fun effectiveUsesSourceListBeforeGlobalDefault() {
        assertThat(UserAgents.effective("S/1", listOf("G/1"))).containsExactly("S/1")
        assertThat(UserAgents.effective(null, listOf("G/1", "G/2"))).containsExactly("G/1", "G/2").inOrder()
        assertThat(UserAgents.effective("  ", emptyList())).isEmpty()
    }

    @Test
    fun summaryShowsFirstEntryAndRemainingCount() {
        val vlc = UserAgentPresets.VLC.userAgent
        assertThat(UserAgents.summary(emptyList(), "Standard")).isEqualTo("Standard")
        assertThat(UserAgents.summary(listOf(vlc), "x")).isEqualTo("VLC")
        assertThat(UserAgents.summary(listOf(vlc, "A", "B"), "x")).isEqualTo("VLC +2")
    }

    @Test
    fun presetsHaveUniqueIdsAndHeaderSafeStrings() {
        val all = UserAgentPresets.all
        assertThat(all.map { it.id }.toSet()).hasSize(all.size)
        assertThat(all.map { it.userAgent }.toSet()).hasSize(all.size)
        all.forEach {
            assertThat(UserAgents.sanitize(it.userAgent)).isEqualTo(it.userAgent)
            assertThat(UserAgentPresets.byId(it.id)).isEqualTo(it)
        }
    }
}
