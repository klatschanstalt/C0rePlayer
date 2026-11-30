package com.c0replayer.core.designsystem.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/*
 * Einzige Datei mit Haze-Bezug (Haze 2.x: Kern `haze` + Blur in `haze-blur`).
 * Wechselt die Haze-API, muss nur diese Datei angepasst werden.
 */

/** Verbindet Glas-Quelle (Inhalt) und Glasflächen, die diesen Inhalt unscharf zeigen. */
@Stable
class GlassState internal constructor(internal val haze: HazeState)

@Composable
fun rememberGlassState(): GlassState {
    val haze = rememberHazeState()
    return remember(haze) { GlassState(haze) }
}

/**
 * Markiert den Inhalt, der hinter Glasflächen (Navigationsleiste, Top-Bar, Player-Overlay) unscharf
 * erscheinen soll. Die Glasfläche selbst darf nicht innerhalb dieser Quelle liegen (Geschwister im Box-Layout).
 */
fun Modifier.glassSource(state: GlassState): Modifier = this.hazeSource(state.haze)

/** Vorbereiteter Blur-Stil; wird in [GlassDefaults.style] gemerkt, damit er nicht bei jeder Komposition neu entsteht. */
internal class BlurSpec(val style: HazeBlurStyle)

internal fun createBlurSpec(radius: Dp, tintColor: Color, surfaceColor: Color, fallbackColor: Color): BlurSpec = BlurSpec(
    HazeBlurStyle {
        blurRadius(radius)
        backgroundColor(surfaceColor)
        colorEffects(listOf(HazeColorEffect.tint(tintColor)))
        // Greift, wenn Haze selbst keinen Blur zeichnen kann: deckende Fläche statt durchscheinendem Inhalt.
        fallbackColorEffect(HazeColorEffect.tint(fallbackColor))
        noiseFactor(GLASS_NOISE)
    },
)

internal fun Modifier.hazeGlassBlur(state: GlassState, spec: BlurSpec): Modifier =
    this.hazeBlur(input = HazeInput.Sources(state.haze), style = spec.style)

/** Dezente Körnung gegen Banding in großen, weichen Verläufen. */
private const val GLASS_NOISE = 0.08f
