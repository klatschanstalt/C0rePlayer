package com.c0replayer.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Markenfarben „C0re Liquid Glass“: ausschließlich Blau, Schwarz, Weiß, deren Abstufungen und neutrale Grautöne.
 * Die Rohwerte sind bewusst nicht direkt als Textfarben gedacht – lesbare Paare liefern ausschließlich
 * die ColorSchemes unten (WCAG AA, geprüft in ColorContrastTest; Farbton geprüft im selben Test).
 */
object C0reBrand {
    val Abyss = Color(0xFF05070D)
    val Midnight = Color(0xFF0A1224)
    val DeepBlue = Color(0xFF0B3D91)
    val Royal = Color(0xFF1F6BFF)
    val Azure = Color(0xFF3D8BFF)
    val Sky = Color(0xFF7DB8FF)
    val Ice = Color(0xFFE8F2FF)
    val Frost = Color(0xFFF5F9FF)

    /** Neutrale Grautöne (Sättigung < 15 %). */
    val Gray100 = Color(0xFFEEF1F5)
    val Gray300 = Color(0xFFC5CAD3)
    val Gray500 = Color(0xFF8A92A0)
    val Gray700 = Color(0xFF4A505C)
    val Gray900 = Color(0xFF1A1D24)

    /** Diagonaler Marken-Verlauf (App-Icon, Banner, Akzentflächen) – nur Blautöne. */
    val Gradient: List<Color> = listOf(DeepBlue, Royal, Sky)

    // Alte Markennamen (v1): nur noch als Aliase auf Blautoene, damit bestehende Aufrufer kompilieren.
    @Deprecated("Farbregel Liquid Glass: nur Blau/Schwarz/Weiss", ReplaceWith("Royal"))
    val CoreIndigo: Color get() = Royal

    @Deprecated("Farbregel Liquid Glass: nur Blau/Schwarz/Weiss", ReplaceWith("Sky"))
    val Cyan: Color get() = Sky

    @Deprecated("Farbregel Liquid Glass: nur Blau/Schwarz/Weiss", ReplaceWith("Ice"))
    val Coral: Color get() = Ice

    @Deprecated("Farbregel Liquid Glass: nur Blau/Schwarz/Weiss", ReplaceWith("Azure"))
    val LiveRed: Color get() = Azure
}

/** Weiß/Eisblau-Flächen, dunkle Typografie (#0A1224). Fehler = Blau/Weiß (Kommunikation über Icon + Text). */
val C0reLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF1A5FE6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E8FF),
    onPrimaryContainer = Color(0xFF05204F),
    inversePrimary = Color(0xFF7DB8FF),
    secondary = Color(0xFF0B3D91),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE9FF),
    onSecondaryContainer = Color(0xFF0A1224),
    tertiary = Color(0xFF2468B8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFE4FF),
    onTertiaryContainer = Color(0xFF0A2A55),
    background = Color(0xFFF5F9FF),
    onBackground = Color(0xFF0A1224),
    surface = Color(0xFFFAFCFF),
    onSurface = Color(0xFF0A1224),
    surfaceVariant = Color(0xFFE3ECF8),
    onSurfaceVariant = Color(0xFF3A4658),
    surfaceTint = Color(0xFF1A5FE6),
    inverseSurface = Color(0xFF14213D),
    inverseOnSurface = Color(0xFFE8F2FF),
    error = Color(0xFF0B3D91),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFD6E6FF),
    onErrorContainer = Color(0xFF05204F),
    outline = Color(0xFF66768F),
    outlineVariant = Color(0xFFC5D3E6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFAFCFF),
    surfaceDim = Color(0xFFD5DEEA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6FE),
    surfaceContainer = Color(0xFFEBF1FA),
    surfaceContainerHigh = Color(0xFFE4ECF7),
    surfaceContainerHighest = Color(0xFFDCE6F3),
    primaryFixed = Color(0xFFD9E8FF),
    primaryFixedDim = Color(0xFF8FC1FF),
    onPrimaryFixed = Color(0xFF05204F),
    onPrimaryFixedVariant = Color(0xFF0B3D91),
    secondaryFixed = Color(0xFFDCE9FF),
    secondaryFixedDim = Color(0xFFB7D0F5),
    onSecondaryFixed = Color(0xFF0A1224),
    onSecondaryFixedVariant = Color(0xFF24406F),
    tertiaryFixed = Color(0xFFCFE4FF),
    tertiaryFixedDim = Color(0xFF7DB8FF),
    onTertiaryFixed = Color(0xFF0A2A55),
    onTertiaryFixedVariant = Color(0xFF1F4F8C),
)

/** Tiefes Schwarzblau, weiße Typografie; Akzente aufgehellt (nicht invertiert), Surfaces mit tonaler Elevation. */
val C0reDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF8FC1FF),
    onPrimary = Color(0xFF05204F),
    primaryContainer = Color(0xFF0B3D91),
    onPrimaryContainer = Color(0xFFE8F2FF),
    inversePrimary = Color(0xFF1A5FE6),
    secondary = Color(0xFFC5DCFA),
    onSecondary = Color(0xFF0A2A55),
    secondaryContainer = Color(0xFF1B3A6B),
    onSecondaryContainer = Color(0xFFD6E6FF),
    tertiary = Color(0xFF7DB8FF),
    onTertiary = Color(0xFF05204F),
    tertiaryContainer = Color(0xFF12467F),
    onTertiaryContainer = Color(0xFFD0E5FF),
    background = Color(0xFF060A14),
    onBackground = Color(0xFFE8F2FF),
    surface = Color(0xFF0A1224),
    onSurface = Color(0xFFE8F2FF),
    surfaceVariant = Color(0xFF1B2A47),
    onSurfaceVariant = Color(0xFFB4C4DC),
    surfaceTint = Color(0xFF8FC1FF),
    inverseSurface = Color(0xFFE8F2FF),
    inverseOnSurface = Color(0xFF0A1224),
    error = Color(0xFF9CC8FF),
    onError = Color(0xFF05204F),
    errorContainer = Color(0xFF0B3D91),
    onErrorContainer = Color(0xFFE8F2FF),
    outline = Color(0xFF7F93B3),
    outlineVariant = Color(0xFF2A3C5E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF25365A),
    surfaceDim = Color(0xFF060A14),
    surfaceContainerLowest = Color(0xFF03050A),
    surfaceContainerLow = Color(0xFF0B1424),
    surfaceContainer = Color(0xFF0F1A30),
    surfaceContainerHigh = Color(0xFF16233F),
    surfaceContainerHighest = Color(0xFF1E2D4D),
    primaryFixed = Color(0xFFD9E8FF),
    primaryFixedDim = Color(0xFF8FC1FF),
    onPrimaryFixed = Color(0xFF05204F),
    onPrimaryFixedVariant = Color(0xFF0B3D91),
    secondaryFixed = Color(0xFFDCE9FF),
    secondaryFixedDim = Color(0xFFB7D0F5),
    onSecondaryFixed = Color(0xFF0A1224),
    onSecondaryFixedVariant = Color(0xFF24406F),
    tertiaryFixed = Color(0xFFCFE4FF),
    tertiaryFixedDim = Color(0xFF7DB8FF),
    onTertiaryFixed = Color(0xFF0A2A55),
    onTertiaryFixedVariant = Color(0xFF1F4F8C),
)

/** OLED-Variante: wie DARK, aber reines Schwarz für Hintergrund/Surface und sehr dunkle, blau getönte Container. */
fun ColorScheme.withOledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF060A12),
    surfaceContainer = Color(0xFF0A1020),
    surfaceContainerHigh = Color(0xFF0F172B),
    surfaceContainerHighest = Color(0xFF15203A),
    surfaceBright = Color(0xFF1C2A48),
    surfaceVariant = Color(0xFF15203A),
)

val C0reOledColorScheme: ColorScheme = C0reDarkColorScheme.withOledBlack()

/** Rollen, die Material 3 nicht abdeckt (Live-Kennzeichnung, Marken-Verlauf). Live = leuchtendes Azure, kein Rot. */
@Immutable
data class C0reExtendedColors(
    /** Hintergrund des Live-Badges (leuchtendes Blau; weißer Text erreicht AA). */
    val live: Color,
    val onLive: Color,
    /** Leuchtender Live-Punkt (dekorativ, kein Text). */
    val liveIndicator: Color,
    val brandGradient: List<Color>,
    /** Spur hinter Fortschrittsbalken auf Postern/Kacheln. */
    val progressTrack: Color,
    /** Farbe des pulsierenden Live-Glows (dekorativ). */
    val liveGlow: Color = C0reBrand.Azure,
)

internal val LightExtendedColors = C0reExtendedColors(
    live = Color(0xFF1A5FE6),
    onLive = Color.White,
    liveIndicator = C0reBrand.Azure,
    brandGradient = C0reBrand.Gradient,
    progressTrack = Color(0x33000000),
)

internal val DarkExtendedColors = C0reExtendedColors(
    live = Color(0xFF1A5FE6),
    onLive = Color.White,
    liveIndicator = C0reBrand.Azure,
    brandGradient = C0reBrand.Gradient,
    progressTrack = Color(0x40FFFFFF),
)
