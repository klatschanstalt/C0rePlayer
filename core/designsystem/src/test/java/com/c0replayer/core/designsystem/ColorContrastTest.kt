package com.c0replayer.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.c0replayer.core.designsystem.theme.C0reDarkColorScheme
import com.c0replayer.core.designsystem.theme.C0reLightColorScheme
import com.c0replayer.core.designsystem.theme.C0reOledColorScheme
import com.c0replayer.core.designsystem.theme.DarkExtendedColors
import com.c0replayer.core.designsystem.theme.LightExtendedColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** Prüft WCAG-2.x-Kontraste (relative Luminanz) aller wichtigen Text/Hintergrund-Paare. */
class ColorContrastTest {

    private val schemes = mapOf(
        "LIGHT" to C0reLightColorScheme,
        "DARK" to C0reDarkColorScheme,
        "OLED" to C0reOledColorScheme,
    )

    /** Paare für normalen Text: mindestens 4.5:1 (AA). */
    private fun textPairs(s: ColorScheme): List<Triple<String, Color, Color>> = listOf(
        Triple("onBackground/background", s.onBackground, s.background),
        Triple("onSurface/surface", s.onSurface, s.surface),
        Triple("onSurfaceVariant/surface", s.onSurfaceVariant, s.surface),
        Triple("onSurfaceVariant/surfaceVariant", s.onSurfaceVariant, s.surfaceVariant),
        Triple("onSurface/surfaceContainerLowest", s.onSurface, s.surfaceContainerLowest),
        Triple("onSurface/surfaceContainer", s.onSurface, s.surfaceContainer),
        Triple("onSurface/surfaceContainerHighest", s.onSurface, s.surfaceContainerHighest),
        Triple("onSurfaceVariant/surfaceContainerHighest", s.onSurfaceVariant, s.surfaceContainerHighest),
        Triple("onPrimary/primary", s.onPrimary, s.primary),
        Triple("onPrimaryContainer/primaryContainer", s.onPrimaryContainer, s.primaryContainer),
        Triple("onSecondary/secondary", s.onSecondary, s.secondary),
        Triple("onSecondaryContainer/secondaryContainer", s.onSecondaryContainer, s.secondaryContainer),
        Triple("onTertiary/tertiary", s.onTertiary, s.tertiary),
        Triple("onTertiaryContainer/tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer),
        Triple("onError/error", s.onError, s.error),
        Triple("onErrorContainer/errorContainer", s.onErrorContainer, s.errorContainer),
        Triple("inverseOnSurface/inverseSurface", s.inverseOnSurface, s.inverseSurface),
        // Akzentfarbe als Text (TextButton, Links) auf Hintergrund und Surface.
        Triple("primary/background", s.primary, s.background),
        Triple("primary/surface", s.primary, s.surface),
        Triple("error/surface", s.error, s.surface),
    )

    @Test
    fun allTextPairsMeetWcagAa() {
        val failures = schemes.flatMap { (name, scheme) ->
            textPairs(scheme).mapNotNull { (pair, fg, bg) ->
                val ratio = contrast(fg, bg)
                if (ratio < AA_NORMAL_TEXT) "$name $pair = ${"%.2f".format(ratio)}" else null
            }
        }
        assertTrue("Kontrast unter 4.5:1: $failures", failures.isEmpty())
    }

    @Test
    fun outlineMeetsNonTextContrast() {
        schemes.forEach { (name, s) ->
            val ratio = contrast(s.outline, s.surface)
            assertTrue("$name outline/surface = $ratio", ratio >= AA_NON_TEXT)
        }
    }

    @Test
    fun liveBadgeIsReadable() {
        listOf(LightExtendedColors, DarkExtendedColors).forEach {
            val ratio = contrast(it.onLive, it.live)
            assertTrue("onLive/live = $ratio", ratio >= AA_NORMAL_TEXT)
        }
    }

    @Test
    fun oledUsesPureBlackSurfaces() {
        assertEquals(Color.Black, C0reOledColorScheme.background)
        assertEquals(Color.Black, C0reOledColorScheme.surface)
        assertEquals(C0reDarkColorScheme.primary, C0reOledColorScheme.primary)
    }

    @Test
    fun contrastFormulaMatchesReferenceValues() {
        // Referenzwerte aus WCAG: Schwarz/Weiß = 21:1, identische Farben = 1:1.
        assertEquals(21.0, contrast(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrast(Color(0xFF777777), Color(0xFF777777)), 0.0001)
        // #777777 auf Weiß ≈ 4.48:1 (bekannter Grenzfall knapp unter AA).
        assertEquals(4.48, contrast(Color(0xFF777777), Color.White), 0.01)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /** Relative Luminanz nach WCAG 2.x (sRGB, Kanäle linearisiert). */
    private fun luminance(c: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }

    private companion object {
        const val AA_NORMAL_TEXT = 4.5
        const val AA_NON_TEXT = 3.0
    }
}
