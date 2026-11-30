package com.c0replayer.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Type-Scale „C0re Glass“ auf Basis der Systemschrift (keine eingebetteten Fonts: kleinere APK,
 * perfekte Sprach-/Schriftabdeckung, respektiert Nutzer-Schriftgrößen). Große Stufen sind enger
 * gesetzt und kräftiger, Labels etwas gesperrt für Lesbarkeit auf Glasflächen.
 * Komponenten verwenden ausschließlich diese Stufen – keine freien sp-Werte.
 */
private fun style(weight: FontWeight, size: TextUnit, lineHeight: TextUnit, tracking: TextUnit) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = tracking,
)

/** Tabellarische Ziffern (gleich breit) – für Uhrzeiten, Zähler und Fortschrittsangaben, damit nichts springt. */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Fertige Zeit-Stile auf Basis der Typografie-Skala. */
object C0reTextStyles {
    val timeLarge: TextStyle = C0reTypography.titleMedium.tabularNumbers()
    val timeMedium: TextStyle = C0reTypography.labelLarge.tabularNumbers()
    val timeSmall: TextStyle = C0reTypography.labelSmall.tabularNumbers()
}

val C0reTypography: Typography = Typography(
    displayLarge = style(FontWeight.SemiBold, 56.sp, 64.sp, (-1.0).sp),
    displayMedium = style(FontWeight.SemiBold, 44.sp, 52.sp, (-0.75).sp),
    displaySmall = style(FontWeight.SemiBold, 36.sp, 44.sp, (-0.5).sp),
    headlineLarge = style(FontWeight.Bold, 32.sp, 40.sp, (-0.5).sp),
    headlineMedium = style(FontWeight.SemiBold, 28.sp, 36.sp, (-0.25).sp),
    headlineSmall = style(FontWeight.SemiBold, 24.sp, 32.sp, (-0.15).sp),
    titleLarge = style(FontWeight.SemiBold, 22.sp, 28.sp, 0.sp),
    titleMedium = style(FontWeight.SemiBold, 16.sp, 24.sp, 0.1.sp),
    titleSmall = style(FontWeight.Medium, 14.sp, 20.sp, 0.1.sp),
    bodyLarge = style(FontWeight.Normal, 16.sp, 24.sp, 0.15.sp),
    bodyMedium = style(FontWeight.Normal, 14.sp, 20.sp, 0.2.sp),
    bodySmall = style(FontWeight.Normal, 12.sp, 16.sp, 0.3.sp),
    labelLarge = style(FontWeight.SemiBold, 14.sp, 20.sp, 0.1.sp),
    labelMedium = style(FontWeight.SemiBold, 12.sp, 16.sp, 0.4.sp),
    labelSmall = style(FontWeight.Medium, 11.sp, 16.sp, 0.5.sp),
)
