package com.c0replayer.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Abstände im 4-dp-Raster (xxs = 2 dp als einzige Halbstufe für Haarlinien-nahe Abstände). */
@Immutable
data class C0reSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
)

/** Eckradien; werden über [SmoothCornerShape] als kontinuierliche Ecken gezeichnet. */
@Immutable
data class C0reRadii(
    val xs: Dp = 8.dp,
    val s: Dp = 12.dp,
    val m: Dp = 16.dp,
    val l: Dp = 24.dp,
    val xl: Dp = 32.dp,
) {
    companion object {
        val Default = C0reRadii()
    }
}

/** Tonale Elevation (Material 3) für Flächen ohne Glas. */
@Immutable
data class C0reElevation(
    val level0: Dp = 0.dp,
    val level1: Dp = 1.dp,
    val level2: Dp = 3.dp,
    val level3: Dp = 6.dp,
    val level4: Dp = 8.dp,
    val level5: Dp = 12.dp,
)

/**
 * Bewegung: Springs statt fester Kurven, damit Unterbrechungen natürlich wirken.
 * Bei [reducedMotion] (Systemeinstellung „Animationen entfernen“) liefern alle Specs `snap()`.
 */
@Immutable
data class C0reMotion(
    val reducedMotion: Boolean = false,
    /** Standard: ruhig, kaum Überschwingen. */
    val standardDampingRatio: Float = 0.85f,
    val standardStiffness: Float = Spring.StiffnessMediumLow,
    /** Betont: sichtbares, kurzes Nachfedern für Hero-Übergänge und Fokus. */
    val emphasizedDampingRatio: Float = 0.7f,
    val emphasizedStiffness: Float = 300f,
    val durationShortMs: Int = 150,
    val durationMediumMs: Int = 250,
    val durationLongMs: Int = 400,
    val durationExtraLongMs: Int = 600,
    /** Skalierung gedrückter Elemente ([pressScale]). */
    val pressedScale: Float = 0.96f,
) {
    /** Räumliche Bewegung (Position, Größe, Indikatoren): leichtes, schnelles Nachfedern. */
    fun <T> spatial(): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = SPATIAL_DAMPING, stiffness = SPATIAL_STIFFNESS)

    /** Effekte (Farbe, Alpha, Glow): kein Überschwingen, damit Werte im gültigen Bereich bleiben. */
    fun <T> effects(): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = EFFECTS_STIFFNESS)

    /** Sehr kurzes Überblenden als Ersatz für Bewegung bei reduzierter Animation (statt snap, damit nichts „ploppt“). */
    fun <T> shortFade(): FiniteAnimationSpec<T> = tween(durationMillis = if (reducedMotion) REDUCED_FADE_MS else durationShortMs)

    fun <T> standard(): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = standardDampingRatio, stiffness = standardStiffness)

    fun <T> emphasized(): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = emphasizedDampingRatio, stiffness = emphasizedStiffness)

    /** Für Ein-/Ausblenden, wo eine feste Dauer besser passt als eine Feder. */
    fun <T> fade(durationMs: Int = durationMediumMs): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else tween(durationMillis = durationMs)
}

private const val SPATIAL_DAMPING = 0.78f
private const val SPATIAL_STIFFNESS = 380f
private const val EFFECTS_STIFFNESS = 800f
private const val REDUCED_FADE_MS = 90

/** Easing-Kurven (Material-3-Expressive-nah). */
object C0reEasing {
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

/** Eine Glas-Stufe: Stärke der Unschärfe und Deckkraft der Tönung je Farbschema. */
@Immutable
data class GlassLevel(
    val blurRadius: Dp,
    /** Weiß-Anteil der Tönung im Dark Mode (8–12 %). */
    val darkTintAlpha: Float,
    /** Weiß-Anteil der Tönung im Light Mode (60–72 %). */
    val lightTintAlpha: Float,
)

/**
 * Glas-Konfiguration des aktuellen Themes. [blurEnabled] ist bereits aufgelöst
 * (Gerätefähigkeit × Nutzeroption × reduzierte Bewegung); ohne Blur zeichnen alle Glasflächen
 * die deckende Fallback-Fläche mit [fallbackAlpha].
 */
@Immutable
data class C0reGlass(
    val blurEnabled: Boolean,
    val isDark: Boolean,
    val thin: GlassLevel = GlassLevel(blurRadius = 16.dp, darkTintAlpha = 0.08f, lightTintAlpha = 0.60f),
    val regular: GlassLevel = GlassLevel(blurRadius = 24.dp, darkTintAlpha = 0.10f, lightTintAlpha = 0.66f),
    val thick: GlassLevel = GlassLevel(blurRadius = 36.dp, darkTintAlpha = 0.12f, lightTintAlpha = 0.72f),
    val fallbackAlpha: Float = 0.94f,
    val hairlineWidth: Dp = 1.dp,
)
