package com.c0replayer.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Farben für Overlays über Video (Player-Steuerung, Untertitel-Scrims). Unabhängig vom Light/Dark-Theme,
 * weil Videoinhalt beliebig hell oder dunkel ist: immer Weiß auf Schwarz-Scrims (neutral, kein Farbton).
 */
object OnVideoColors {
    val Content = Color.White
    val ContentSecondary = Color(0xB8FFFFFF)
    val ContentDisabled = Color(0x61FFFFFF)

    /** Flächen hinter Steuerelementen und Textpillen. */
    val ScrimLight = Color(0x66000000)
    val Scrim = Color(0x99000000)
    val ScrimStrong = Color(0xCC000000)

    /** Kreis-/Pillen-Fläche von Steuerknöpfen (Glas-Anmutung) und deren gedrückter Zustand. */
    val Control = Color(0x29FFFFFF)
    val ControlPressed = Color(0x47FFFFFF)

    /** Akzent auf Video (Fortschritt, aktiver Zustand): helles Blau. */
    val Accent = C0reBrand.Sky
    val ProgressTrack = Color(0x40FFFFFF)

    /** Verläufe oben/unten, damit weiße Bedienelemente auf hellem Video lesbar bleiben. */
    val TopGradient: List<Color> = listOf(Color(0xB3000000), Color.Transparent)
    val BottomGradient: List<Color> = listOf(Color.Transparent, Color(0xCC000000))
}
