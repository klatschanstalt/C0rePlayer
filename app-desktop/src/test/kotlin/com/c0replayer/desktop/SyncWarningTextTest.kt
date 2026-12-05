package com.c0replayer.desktop

import com.c0replayer.core.data.R
import com.c0replayer.core.data.sync.SyncArea
import com.c0replayer.core.data.sync.SyncFailureKind
import com.c0replayer.core.data.sync.SyncWarning
import com.c0replayer.core.data.sync.SyncWarningCode
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.ui.text
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncWarningTextTest {

    @Test
    fun everyWarningCodeResolvesToFormattedTextInBothLanguages() {
        for (locale in listOf(Locale.ENGLISH, Locale.GERMAN)) {
            val strings = AndroidStrings(R.names, R.RESOURCE_DIR, locale)
            for (code in SyncWarningCode.entries) {
                val warning = SyncWarning(code, area = SyncArea.LIVE, count = 3, failure = SyncFailureKind.entries.first(), detail = "x")
                val text = warning.text(strings)
                assertTrue(text.isNotBlank(), "$code/$locale leer")
                assertFalse(text.startsWith("#"), "$code/$locale: Ressource fehlt ($text)")
                assertFalse(text.contains('%'), "$code/$locale: Platzhalter nicht ersetzt ($text)")
            }
        }
    }
}
