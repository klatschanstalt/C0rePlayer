package com.c0replayer.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Markenfarben „C0re Glass“. Die Rohwerte sind bewusst nicht direkt als Textfarben gedacht –
 * lesbare Paare liefern ausschließlich die ColorSchemes unten (WCAG AA, geprüft in ColorContrastTest).
 */
object C0reBrand {
    val CoreIndigo = Color(0xFF6D5EF5)
    val Cyan = Color(0xFF19C3E6)
    val Coral = Color(0xFFFF7A59)
    val LiveRed = Color(0xFFFF4D5E)

    /** Diagonaler Marken-Verlauf (App-Icon, Banner, Akzentflächen). */
    val Gradient: List<Color> = listOf(CoreIndigo, Cyan)
}

/** Kühles Off-White mit leichter Indigo-Tönung. */
val C0reLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF5546E0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4DFFF),
    onPrimaryContainer = Color(0xFF1A0B6E),
    inversePrimary = Color(0xFFBDB4FF),
    secondary = Color(0xFF006778),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB8EEFB),
    onSecondaryContainer = Color(0xFF001F26),
    tertiary = Color(0xFFA73C1B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBD0),
    onTertiaryContainer = Color(0xFF3B0B00),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF13141D),
    surface = Color(0xFFF9F9FE),
    onSurface = Color(0xFF13141D),
    surfaceVariant = Color(0xFFE3E1F1),
    onSurfaceVariant = Color(0xFF46455A),
    surfaceTint = Color(0xFF5546E0),
    inverseSurface = Color(0xFF2B2C38),
    inverseOnSurface = Color(0xFFF1F1FA),
    error = Color(0xFFC01834),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDADB),
    onErrorContainer = Color(0xFF40000A),
    outline = Color(0xFF76758A),
    outlineVariant = Color(0xFFC8C6DA),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF9F9FE),
    surfaceDim = Color(0xFFD9D9E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF6),
    surfaceContainerHigh = Color(0xFFE7E7F2),
    surfaceContainerHighest = Color(0xFFE1E1EE),
)

/** Tiefes Navy; Akzente entsättigt und heller (nicht invertiert), Surfaces mit tonaler Elevation. */
val C0reDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFBDB4FF),
    onPrimary = Color(0xFF24167D),
    primaryContainer = Color(0xFF4536C4),
    onPrimaryContainer = Color(0xFFE6E1FF),
    inversePrimary = Color(0xFF5546E0),
    secondary = Color(0xFF7FDBF0),
    onSecondary = Color(0xFF00363F),
    secondaryContainer = Color(0xFF004E5B),
    onSecondaryContainer = Color(0xFFB8EEFB),
    tertiary = Color(0xFFFFB59F),
    onTertiary = Color(0xFF5C1A06),
    tertiaryContainer = Color(0xFF7C2C12),
    onTertiaryContainer = Color(0xFFFFDBD0),
    background = Color(0xFF0B0D14),
    onBackground = Color(0xFFE4E5F0),
    surface = Color(0xFF0F1119),
    onSurface = Color(0xFFE4E5F0),
    surfaceVariant = Color(0xFF2E3040),
    onSurfaceVariant = Color(0xFFC6C5D9),
    surfaceTint = Color(0xFFBDB4FF),
    inverseSurface = Color(0xFFE4E5F0),
    inverseOnSurface = Color(0xFF2B2C38),
    error = Color(0xFFFF9AA2),
    onError = Color(0xFF5E0013),
    errorContainer = Color(0xFF930019),
    onErrorContainer = Color(0xFFFFDADB),
    outline = Color(0xFF8F8EA4),
    outlineVariant = Color(0xFF44455A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF31343F),
    surfaceDim = Color(0xFF0B0D14),
    surfaceContainerLowest = Color(0xFF07080D),
    surfaceContainerLow = Color(0xFF141621),
    surfaceContainer = Color(0xFF181B27),
    surfaceContainerHigh = Color(0xFF20232F),
    surfaceContainerHighest = Color(0xFF2A2D3A),
)

/** OLED-Variante: wie DARK, aber reines Schwarz für Hintergrund/Surface und sehr dunkle Container. */
fun ColorScheme.withOledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF08090E),
    surfaceContainer = Color(0xFF0E1017),
    surfaceContainerHigh = Color(0xFF151821),
    surfaceContainerHighest = Color(0xFF1D202B),
    surfaceBright = Color(0xFF262934),
    surfaceVariant = Color(0xFF1D202B),
)

val C0reOledColorScheme: ColorScheme = C0reDarkColorScheme.withOledBlack()

/** Rollen, die Material 3 nicht abdeckt (Live-Kennzeichnung, Marken-Verlauf). */
@Immutable
data class C0reExtendedColors(
    /** Hintergrund des Live-Badges (dunkler als [C0reBrand.LiveRed], damit weißer Text AA erreicht). */
    val live: Color,
    val onLive: Color,
    /** Leuchtender Live-Punkt (dekorativ, kein Text). */
    val liveIndicator: Color,
    val brandGradient: List<Color>,
    /** Spur hinter Fortschrittsbalken auf Postern/Kacheln. */
    val progressTrack: Color,
)

internal val LightExtendedColors = C0reExtendedColors(
    live = Color(0xFFD3203A),
    onLive = Color.White,
    liveIndicator = C0reBrand.LiveRed,
    brandGradient = C0reBrand.Gradient,
    progressTrack = Color(0x33000000),
)

internal val DarkExtendedColors = C0reExtendedColors(
    live = Color(0xFFD3203A),
    onLive = Color.White,
    liveIndicator = C0reBrand.LiveRed,
    brandGradient = C0reBrand.Gradient,
    progressTrack = Color(0x40FFFFFF),
)
