package com.c0replayer.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.c0replayer.core.designsystem.component.INDICATOR_ALPHA
import com.c0replayer.core.designsystem.component.selectedOnIndicator
import com.c0replayer.core.designsystem.theme.C0reBrand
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
        Triple("error/background", s.error, s.background),
        Triple("tertiary/surface", s.tertiary, s.surface),
        Triple("onSurface/surfaceContainerLow", s.onSurface, s.surfaceContainerLow),
        Triple("onSurface/surfaceContainerHigh", s.onSurface, s.surfaceContainerHigh),
        Triple("onSurfaceVariant/surfaceContainer", s.onSurfaceVariant, s.surfaceContainer),
        Triple("onSurfaceVariant/surfaceContainerHigh", s.onSurfaceVariant, s.surfaceContainerHigh),
        Triple("onSurface/surfaceBright", s.onSurface, s.surfaceBright),
        Triple("primary/surfaceContainerHigh", s.primary, s.surfaceContainerHigh),
    )

    /** Große Elemente/Grafiken (Indikatoren, Schalter-Thumb, Rahmen): mindestens 3:1. */
    private fun largeElementPairs(s: ColorScheme): List<Triple<String, Color, Color>> = listOf(
        Triple("outline/surface", s.outline, s.surface),
        Triple("outline/surfaceContainerHighest", s.outline, s.surfaceContainerHighest),
        Triple("primary/surface", s.primary, s.surface),
        Triple("primary/surfaceContainerHighest", s.primary, s.surfaceContainerHighest),
        Triple("error/surface", s.error, s.surface),
    )

    /** Alle explizit gesetzten Rollen eines Schemas (für die Farbton-Prüfung). */
    private fun allColors(s: ColorScheme): Map<String, Color> = mapOf(
        "primary" to s.primary, "onPrimary" to s.onPrimary, "primaryContainer" to s.primaryContainer,
        "onPrimaryContainer" to s.onPrimaryContainer, "inversePrimary" to s.inversePrimary,
        "secondary" to s.secondary, "onSecondary" to s.onSecondary, "secondaryContainer" to s.secondaryContainer,
        "onSecondaryContainer" to s.onSecondaryContainer, "tertiary" to s.tertiary, "onTertiary" to s.onTertiary,
        "tertiaryContainer" to s.tertiaryContainer, "onTertiaryContainer" to s.onTertiaryContainer,
        "background" to s.background, "onBackground" to s.onBackground, "surface" to s.surface,
        "onSurface" to s.onSurface, "surfaceVariant" to s.surfaceVariant, "onSurfaceVariant" to s.onSurfaceVariant,
        "surfaceTint" to s.surfaceTint, "inverseSurface" to s.inverseSurface, "inverseOnSurface" to s.inverseOnSurface,
        "error" to s.error, "onError" to s.onError, "errorContainer" to s.errorContainer,
        "onErrorContainer" to s.onErrorContainer, "outline" to s.outline, "outlineVariant" to s.outlineVariant,
        "scrim" to s.scrim, "surfaceBright" to s.surfaceBright, "surfaceDim" to s.surfaceDim,
        "surfaceContainerLowest" to s.surfaceContainerLowest, "surfaceContainerLow" to s.surfaceContainerLow,
        "surfaceContainer" to s.surfaceContainer, "surfaceContainerHigh" to s.surfaceContainerHigh,
        "surfaceContainerHighest" to s.surfaceContainerHighest,
        "primaryFixed" to s.primaryFixed, "primaryFixedDim" to s.primaryFixedDim,
        "onPrimaryFixed" to s.onPrimaryFixed, "onPrimaryFixedVariant" to s.onPrimaryFixedVariant,
        "secondaryFixed" to s.secondaryFixed, "secondaryFixedDim" to s.secondaryFixedDim,
        "onSecondaryFixed" to s.onSecondaryFixed, "onSecondaryFixedVariant" to s.onSecondaryFixedVariant,
        "tertiaryFixed" to s.tertiaryFixed, "tertiaryFixedDim" to s.tertiaryFixedDim,
        "onTertiaryFixed" to s.onTertiaryFixed, "onTertiaryFixedVariant" to s.onTertiaryFixedVariant,
    )

    private fun brandColors(): Map<String, Color> = mapOf(
        "Abyss" to C0reBrand.Abyss, "Midnight" to C0reBrand.Midnight, "DeepBlue" to C0reBrand.DeepBlue,
        "Royal" to C0reBrand.Royal, "Azure" to C0reBrand.Azure, "Sky" to C0reBrand.Sky, "Ice" to C0reBrand.Ice,
        "Frost" to C0reBrand.Frost, "Gray100" to C0reBrand.Gray100, "Gray300" to C0reBrand.Gray300,
        "Gray500" to C0reBrand.Gray500, "Gray700" to C0reBrand.Gray700, "Gray900" to C0reBrand.Gray900,
    ) + C0reBrand.Gradient.mapIndexed { i, c -> "Gradient$i" to c }

    private fun extendedColors(): Map<String, Color> = listOf(LightExtendedColors, DarkExtendedColors).flatMapIndexed { i, e ->
        listOf("live$i" to e.live, "onLive$i" to e.onLive, "liveIndicator$i" to e.liveIndicator, "liveGlow$i" to e.liveGlow)
    }.toMap()

    /** HSV-Farbton in Grad (0..360) und Sättigung (0..1). */
    private fun hueAndSaturation(c: Color): Pair<Double, Double> {
        val r = c.red.toDouble()
        val g = c.green.toDouble()
        val b = c.blue.toDouble()
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val saturation = if (max == 0.0) 0.0 else delta / max
        if (delta == 0.0) return 0.0 to saturation
        val sector = when (max) {
            r -> ((g - b) / delta) % 6.0
            g -> (b - r) / delta + 2.0
            else -> (r - g) / delta + 4.0
        }
        val hue = (sector * 60.0).let { if (it < 0) it + 360.0 else it }
        return hue to saturation
    }

    @Test
    fun noColorLeavesTheBlueRange() {
        val sources = schemes.mapValues { allColors(it.value) } + mapOf("BRAND" to brandColors(), "EXTENDED" to extendedColors())
        val offenders = sources.flatMap { (name, colors) ->
            colors.mapNotNull { (role, color) ->
                val (hue, saturation) = hueAndSaturation(color)
                if (saturation > MAX_NEUTRAL_SATURATION && hue !in BLUE_HUE_MIN..BLUE_HUE_MAX) {
                    "$name $role hue=${hue.toInt()} sat=${"%.2f".format(saturation)}"
                } else {
                    null
                }
            }
        }
        assertTrue("Farben ausserhalb Blau/Grau: $offenders", offenders.isEmpty())
    }

    @Test
    fun hueHelperClassifiesReferenceColors() {
        assertEquals(0.0, hueAndSaturation(Color.Red).first, 0.5)
        assertEquals(120.0, hueAndSaturation(Color.Green).first, 0.5)
        assertEquals(240.0, hueAndSaturation(Color.Blue).first, 0.5)
        assertEquals(0.0, hueAndSaturation(Color(0xFF808080)).second, 0.0001)
        // Violett (Alt-Marke #6D5EF5) liegt ausserhalb des erlaubten Bereichs.
        assertTrue(hueAndSaturation(Color(0xFF6D5EF5)).first > BLUE_HUE_MAX)
    }

    @Test
    fun largeElementsMeetNonTextContrast() {
        val failures = schemes.flatMap { (name, scheme) ->
            largeElementPairs(scheme).mapNotNull { (pair, fg, bg) ->
                val ratio = contrast(fg, bg)
                if (ratio < AA_NON_TEXT) "$name $pair = ${"%.2f".format(ratio)}" else null
            }
        }
        assertTrue("Kontrast unter 3:1: $failures", failures.isEmpty())
    }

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

    /** Ausgewählter Nav-/Tab-Text auf dem Glas-Indikator (primary 22 % über den hellsten/dunkelsten Glasflächen). */
    @Test
    fun selectedTextOnSlidingIndicatorMeetsWcagAa() {
        val failures = schemes.flatMap { (name, s) ->
            listOf(s.surface, s.surfaceContainerLow, s.surfaceContainerHighest).mapNotNull { glass ->
                val indicator = s.primary.copy(alpha = INDICATOR_ALPHA).compositeOver(glass)
                val ratio = contrast(s.selectedOnIndicator(), indicator)
                if (ratio < AA_NORMAL_TEXT) "$name ${"%.2f".format(ratio)}" else null
            }
        }
        assertTrue("Kontrast unter 4.5:1: $failures", failures.isEmpty())
    }

    /** „Alle anzeigen“ über dem stärksten Ambient-Fleck (hell: Azure 35 %, Sky 44 %; dunkel: Royal 30 %). */
    @Test
    fun accentTextOnAmbientBackgroundMeetsWcagAa() {
        val light = listOf(C0reBrand.Azure.copy(alpha = 0.44f * 0.8f), C0reBrand.Sky.copy(alpha = 0.44f))
            .map { it.compositeOver(C0reLightColorScheme.background) }
        val dark = listOf(C0reBrand.Royal.copy(alpha = 0.30f), C0reBrand.DeepBlue.copy(alpha = 0.30f * 0.8f))
            .map { it.compositeOver(C0reDarkColorScheme.background) }
        val failures = light.map { "LIGHT" to contrast(C0reLightColorScheme.selectedOnIndicator(), it) } +
            dark.map { "DARK" to contrast(C0reDarkColorScheme.selectedOnIndicator(), it) }
        assertTrue("Kontrast unter 4.5:1: $failures", failures.all { it.second >= AA_NORMAL_TEXT })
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
        const val MAX_NEUTRAL_SATURATION = 0.15
        const val BLUE_HUE_MIN = 190.0
        const val BLUE_HUE_MAX = 235.0
    }
}
