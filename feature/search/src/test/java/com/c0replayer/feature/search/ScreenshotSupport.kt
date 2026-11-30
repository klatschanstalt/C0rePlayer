package com.c0replayer.feature.search

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.github.takahirom.roborazzi.captureRoboImage

/** Geräte-Qualifier der Screenshot-Tests (Robolectric-Reihenfolge: Breite, Höhe, UI-Modus, Dichte). */
internal object ScreenSizes {
    const val PHONE = "w411dp-h891dp-xxhdpi"
    const val TABLET = "w1280dp-h800dp-xhdpi"
    const val TV = "w960dp-h540dp-television-xhdpi"
}

internal enum class ShotTheme { LIGHT, DARK }

/**
 * Rendert [content] im C0re-Theme (Glas im deterministischen Fallback, keine dynamischen Farben) und speichert
 * nach build/outputs/roborazzi/<modul>_<screen>_<größe>_<theme>.png. Bilder entstehen nur mit
 * `recordRoborazziDebug`; im normalen testDebugUnitTest wird nur gerendert.
 */
internal fun ComposeContentTestRule.captureScreen(
    screen: String,
    size: String,
    theme: ShotTheme,
    content: @Composable () -> Unit,
) {
    setContent {
        C0reTheme(
            themeMode = if (theme == ShotTheme.LIGHT) C0reThemeMode.LIGHT else C0reThemeMode.DARK,
            dynamicColor = false,
            oledBlack = false,
            glassEnabled = false,
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
        }
    }
    onRoot().captureRoboImage("build/outputs/roborazzi/search_${screen}_${size}_${theme.name.lowercase()}.png")
}
