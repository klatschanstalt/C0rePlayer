package com.c0replayer.core.designsystem.glass

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Stärke einer Glasfläche. */
enum class GlassThickness { Thin, Regular, Thick }

/**
 * Fertig aufgelöster Glas-Stil (Farben aus dem aktuellen Theme). Über [GlassDefaults.style] erzeugen.
 * Ohne Blur ([blurEnabled] = false) wird [fallbackColor] deckend gezeichnet – mit derselben Haarlinie.
 */
@Immutable
class GlassStyle internal constructor(
    val blurEnabled: Boolean,
    val blurRadius: Dp,
    val tint: Color,
    val fallbackColor: Color,
    val hairlineWidth: Dp,
    val hairline: Brush,
    val highlight: Brush,
    internal val blurSpec: BlurSpec,
)

private const val LIGHT_BLUE_MIX = 0.10f

object GlassDefaults {
    @Composable
    fun style(thickness: GlassThickness = GlassThickness.Regular): GlassStyle {
        val glass = C0reTheme.glass
        val colors = MaterialTheme.colorScheme
        val level = when (thickness) {
            GlassThickness.Thin -> glass.thin
            GlassThickness.Regular -> glass.regular
            GlassThickness.Thick -> glass.thick
        }
        val dark = glass.isDark
        val surface = colors.surface
        val container = if (glass.isDark) colors.surfaceContainer else colors.surfaceContainerLowest
        val outlineVariant = colors.outlineVariant
        return remember(glass, level, dark, surface, container, outlineVariant) {
            val tint = if (dark) {
                C0reBrand.Ice.copy(alpha = level.darkTintAlpha)
            } else {
                lerp(Color.White, C0reBrand.Azure, LIGHT_BLUE_MIX).copy(alpha = level.lightTintAlpha)
            }
            val fallback = (if (dark) container else lerp(container, C0reBrand.Azure, LIGHT_BLUE_MIX)).copy(alpha = glass.fallbackAlpha)
            // Lichtkante: oben heller, unten zurückhaltend (Light: unten leicht abgesetzt, damit die Fläche Kontur behält).
            val hairline = if (dark) {
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f)))
            } else {
                Brush.verticalGradient(listOf(outlineVariant.copy(alpha = 0.45f), outlineVariant))
            }
            val highlight = if (dark) {
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.07f),
                    0.5f to Color.Transparent,
                )
            } else {
                // Light: Innen-Highlight oben, weiche blaue Tiefe nach unten.
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.55f),
                    0.35f to Color.Transparent,
                    1f to C0reBrand.Azure.copy(alpha = 0.10f),
                )
            }
            GlassStyle(
                blurEnabled = glass.blurEnabled,
                blurRadius = level.blurRadius,
                tint = tint,
                fallbackColor = fallback,
                hairlineWidth = glass.hairlineWidth,
                hairline = hairline,
                highlight = highlight,
                blurSpec = createBlurSpec(level.blurRadius, tint, surface, fallback),
            )
        }
    }
}

/**
 * Zeichnet eine Glasfläche: Blur des über [glassSource] markierten Inhalts (falls verfügbar), Tönung,
 * Glanz-Verlauf und 1-dp-Lichtkante. Ohne [state] oder ohne Blur-Fähigkeit: deckende Fallback-Fläche.
 */
fun Modifier.glassEffect(
    state: GlassState?,
    style: GlassStyle,
    shape: Shape = RectangleShape,
): Modifier {
    val base = this
        .clip(shape)
        .border(width = style.hairlineWidth, brush = style.hairline, shape = shape)
    val filled = if (style.blurEnabled && state != null) {
        base.hazeGlassBlur(state, style.blurSpec)
    } else {
        base.background(style.fallbackColor)
    }
    return filled.drawBehind { drawRect(style.highlight) }
}

/** Container mit Glas-Hintergrund; Inhalt erhält [contentColor] als LocalContentColor. */
@Composable
fun GlassSurface(
    state: GlassState?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    thickness: GlassThickness = GlassThickness.Regular,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = GlassDefaults.style(thickness)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(modifier = modifier.glassEffect(state, style, shape), content = content)
    }
}

/**
 * Karte auf Glas. Mit [onClick] klickbar (Ripple, Fokusrahmen für D-Pad/TV, Rolle „Button“).
 * Ohne [state] wird die deckende Fallback-Fläche gezeichnet – geeignet für Karten in Listen.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    state: GlassState? = null,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    thickness: GlassThickness = GlassThickness.Regular,
    contentPadding: PaddingValues = PaddingValues(C0reTheme.spacing.l),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier
            .c0reFocusIndication(shape = shape)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    GlassSurface(
        state = state,
        modifier = modifier.then(clickModifier),
        shape = shape,
        thickness = thickness,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
