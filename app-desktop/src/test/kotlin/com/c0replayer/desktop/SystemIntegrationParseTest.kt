package com.c0replayer.desktop

import androidx.compose.ui.graphics.Color
import com.c0replayer.desktop.app.SystemAccent
import com.c0replayer.desktop.app.parseNmcliMetered
import com.c0replayer.desktop.app.parseWindowsCost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SystemIntegrationParseTest {
    @Test
    fun windowsAccentIsAbgr() {
        val out = "\r\nHKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\DWM\r\n    AccentColor    REG_DWORD    0xffd77800\r\n"
        assertEquals(Color(0x00, 0x78, 0xD7), SystemAccent.parseWindowsAccent(out))
        assertNull(SystemAccent.parseWindowsAccent("nothing"))
    }

    @Test
    fun gnomeAccentNames() {
        assertEquals(Color(0xFF3584E4), SystemAccent.parseGnomeAccent("'blue'\n"))
        assertEquals(Color(0xFF9141AC), SystemAccent.parseGnomeAccent("'purple'"))
        assertNull(SystemAccent.parseGnomeAccent("'unknown'"))
    }

    @Test
    fun kdeAccentOnlyFromGeneral() {
        val text = "[Colors:View]\nAccentColor=1,2,3\n[General]\nAccentColor=61,174,233\n"
        assertEquals(Color(61, 174, 233), SystemAccent.parseKdeAccent(text))
        assertNull(SystemAccent.parseKdeAccent("[Colors:View]\nAccentColor=1,2,3\n"))
    }

    @Test
    fun meteredParsing() {
        assertTrue(parseNmcliMetered("GENERAL.METERED:no\nGENERAL.METERED:yes\n"))
        assertTrue(parseNmcliMetered("GENERAL.METERED:guess-yes"))
        assertFalse(parseNmcliMetered("GENERAL.METERED:no\nGENERAL.METERED:unknown"))
        assertTrue(parseWindowsCost("Variable\r\n"))
        assertTrue(parseWindowsCost("Fixed"))
        assertFalse(parseWindowsCost("Unrestricted"))
        assertFalse(parseWindowsCost(""))
    }
}
