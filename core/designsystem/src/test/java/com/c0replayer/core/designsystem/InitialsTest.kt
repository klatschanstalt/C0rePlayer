package com.c0replayer.core.designsystem

import com.c0replayer.core.designsystem.component.initialsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test
    fun takesFirstLetterOfFirstTwoWords() {
        assertEquals("DE", initialsOf("Das Erste HD"))
        assertEquals("S", initialsOf("sport"))
        assertEquals("N2", initialsOf("news-24"))
    }

    @Test
    fun fallsBackToQuestionMark() {
        assertEquals("?", initialsOf(""))
        assertEquals("?", initialsOf(" -- "))
    }
}
