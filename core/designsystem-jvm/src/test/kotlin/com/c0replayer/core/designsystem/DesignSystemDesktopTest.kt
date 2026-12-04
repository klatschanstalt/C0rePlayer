package com.c0replayer.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.DesktopStrings
import androidx.compose.ui.unit.Density
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DesignSystemDesktopTest {
    @Test
    fun rendersComponentsWithoutCrash() {
        val scene = ImageComposeScene(width = 600, height = 500, density = Density(1f)) {
            C0reTheme(themeMode = C0reThemeMode.DARK) {
                Column {
                    SectionHeader(title = "Titel")
                    GlassButton(onClick = {}) { Text("Los") }
                    EmptyState(title = "Leer", message = "Nichts da")
                }
            }
        }
        try {
            assertNotNull(scene.render(0))
        } finally {
            scene.close()
        }
    }

    @Test
    fun stringResourceResolvesGermanAndEnglish() {
        val previous = DesktopStrings.locale
        try {
            DesktopStrings.locale = Locale.GERMAN
            assertEquals("Standard", DesktopStrings.get(R.string.c0re_profile_default_name))
            assertEquals("Aktives Profil: Anna", DesktopStrings.get(R.string.c0re_profile_active, "Anna"))
            DesktopStrings.locale = Locale.ENGLISH
            assertEquals("Default", DesktopStrings.get(R.string.c0re_profile_default_name))
        } finally {
            DesktopStrings.locale = previous
        }
    }

    @Test
    fun stringResourceComposableIsAvailable() {
        DesktopStrings.locale = Locale.ENGLISH
        var text = ""
        val scene = ImageComposeScene(width = 100, height = 50) { text = stringResource(R.string.c0re_retry) }
        try {
            scene.render(0)
        } finally {
            scene.close()
        }
        assertEquals("Try again", text)
    }
}
