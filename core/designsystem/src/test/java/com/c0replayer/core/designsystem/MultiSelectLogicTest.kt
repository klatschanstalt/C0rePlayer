package com.c0replayer.core.designsystem

import com.c0replayer.core.designsystem.component.MultiSelectLogic
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MultiSelectLogicTest {
    @Test
    fun toggleAddsAtEndRemovesAndRespectsLimit() {
        assertThat(MultiSelectLogic.toggle(listOf("a"), "b", 3)).containsExactly("a", "b").inOrder()
        assertThat(MultiSelectLogic.toggle(listOf("a", "b"), "a", 3)).containsExactly("b")
        assertThat(MultiSelectLogic.toggle(listOf("a", "b"), "c", 2)).containsExactly("a", "b").inOrder()
    }

    @Test
    fun moveSwapsNeighboursAndIgnoresOutOfRange() {
        val list = listOf("a", "b", "c")
        assertThat(MultiSelectLogic.move(list, 2, -1)).containsExactly("a", "c", "b").inOrder()
        assertThat(MultiSelectLogic.move(list, 0, -1)).containsExactly("a", "b", "c").inOrder()
        assertThat(MultiSelectLogic.move(list, 2, 1)).containsExactly("a", "b", "c").inOrder()
    }

    @Test
    fun addCustomSanitizesDeduplicatesAndRespectsLimit() {
        val sanitize: (String) -> String? = { it.trim().ifEmpty { null } }
        assertThat(MultiSelectLogic.addCustom(listOf("a"), " Mine/1 ", sanitize, 3)).containsExactly("a", "Mine/1").inOrder()
        assertThat(MultiSelectLogic.addCustom(listOf("a"), "a", sanitize, 3)).containsExactly("a")
        assertThat(MultiSelectLogic.addCustom(listOf("a"), "  ", sanitize, 3)).containsExactly("a")
        assertThat(MultiSelectLogic.addCustom(listOf("a"), "b", sanitize, 1)).containsExactly("a")
    }
}
