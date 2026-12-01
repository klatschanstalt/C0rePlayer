package com.c0replayer.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.c0replayer.core.designsystem.glass.rememberGlassCapability

/**
 * Hell/Dunkel-Auswahl des Designsystems. Bewusst unabhängig vom gespeicherten Präferenz-Enum
 * (`core:datastore`), damit das Designsystem keine Datenschicht kennt; die App bildet die Werte ab.
 */
enum class C0reThemeMode { SYSTEM, LIGHT, DARK }

val LocalC0reSpacing = staticCompositionLocalOf { C0reSpacing() }
val LocalC0reRadii = staticCompositionLocalOf { C0reRadii() }
val LocalC0reElevation = staticCompositionLocalOf { C0reElevation() }
val LocalC0reMotion = staticCompositionLocalOf { C0reMotion() }
val LocalC0reGlass = staticCompositionLocalOf { C0reGlass(blurEnabled = false, isDark = false) }
val LocalC0reExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/**
 * Spiegel des tatsächlich an `MaterialTheme` übergebenen Farbschemas, damit Modifier.Node-Implementierungen
 * (`CompositionLocalConsumerModifierNode`) es lesen können (Material3 `LocalColorScheme` ist `internal`).
 * Bewusst nicht statisch: während des animierten Theme-Wechsels entstehen pro Frame neue Instanzen; nur Nodes
 * (Draw-Phase) lesen den Wert, es wird nichts rekomponiert.
 */
val LocalC0reColorScheme = compositionLocalOf { C0reLightColorScheme }

/** Spiegel der an `MaterialTheme` übergebenen Shapes (siehe [LocalC0reColorScheme]). */
val LocalC0reShapes = staticCompositionLocalOf { C0reShapes }

/**
 * Wurzel-Theme „C0re Liquid Glass“ (Farbschema wechselt animiert).
 *
 * @param dynamicColor Material You (API 31+); Markenfarben werden dann durch Systemfarben ersetzt.
 * @param oledBlack im Dark Mode reines Schwarz für Hintergrund/Surface (auch mit Dynamic Color).
 * @param glassEnabled Nutzeroption; `false` erzwingt den deckenden Fallback ohne Blur. Auch bei `true`
 *   entscheidet die Geräteprüfung ([rememberGlassCapability]), ob tatsächlich geblurrt wird.
 */
@Composable
fun C0reTheme(
    themeMode: C0reThemeMode = C0reThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    oledBlack: Boolean = false,
    glassEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        C0reThemeMode.SYSTEM -> isSystemInDarkTheme()
        C0reThemeMode.LIGHT -> false
        C0reThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = remember(isDark, useDynamic, oledBlack, context) {
        val base = when {
            useDynamic && isDark -> dynamicDarkColorScheme(context)
            useDynamic -> dynamicLightColorScheme(context)
            isDark -> C0reDarkColorScheme
            else -> C0reLightColorScheme
        }
        if (isDark && oledBlack) base.withOledBlack() else base
    }
    val capability = rememberGlassCapability()
    val glass = remember(isDark, glassEnabled, capability) {
        C0reGlass(blurEnabled = glassEnabled && capability.blurSupported, isDark = isDark)
    }
    val motion = remember(capability.reducedMotion) { C0reMotion(reducedMotion = capability.reducedMotion) }

    val animatedScheme = animateC0reColorScheme(colorScheme, motion.fade(THEME_FADE_MS))

    CompositionLocalProvider(
        LocalC0reSpacing provides C0reSpacing(),
        LocalC0reRadii provides C0reRadii.Default,
        LocalC0reElevation provides C0reElevation(),
        LocalC0reMotion provides motion,
        LocalC0reGlass provides glass,
        LocalC0reExtendedColors provides if (isDark) DarkExtendedColors else LightExtendedColors,
        LocalC0reColorScheme provides animatedScheme,
        LocalC0reShapes provides C0reShapes,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = C0reTypography,
            shapes = C0reShapes,
            content = content,
        )
    }
}

/** Dauer des animierten Light/Dark-Wechsels. */
private const val THEME_FADE_MS = 350

/** Zugriff auf alle Tokens: `C0reTheme.spacing.l`, `C0reTheme.radii.m`, `C0reTheme.motion.standard()` … */
object C0reTheme {
    val colors: ColorScheme
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme
    val extendedColors: C0reExtendedColors
        @Composable @ReadOnlyComposable get() = LocalC0reExtendedColors.current
    val typography: Typography
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography
    val shapes: Shapes
        @Composable @ReadOnlyComposable get() = MaterialTheme.shapes
    val spacing: C0reSpacing
        @Composable @ReadOnlyComposable get() = LocalC0reSpacing.current
    val radii: C0reRadii
        @Composable @ReadOnlyComposable get() = LocalC0reRadii.current
    val elevation: C0reElevation
        @Composable @ReadOnlyComposable get() = LocalC0reElevation.current
    val motion: C0reMotion
        @Composable @ReadOnlyComposable get() = LocalC0reMotion.current
    val glass: C0reGlass
        @Composable @ReadOnlyComposable get() = LocalC0reGlass.current
}
