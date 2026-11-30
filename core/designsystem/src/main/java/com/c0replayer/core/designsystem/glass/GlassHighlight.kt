package com.c0replayer.core.designsystem.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme

/**
 * Feine Licht-Reflexionskante: ein Gradient-Stroke, oben hell und nach unten ausblendend, plus optionaler
 * dezenter Blau-Glow ([glowAlpha] 0..1, z. B. bei Fokus oder Druck). Outline, Pinsel und Stroke entstehen
 * nur beim Größenwechsel (drawWithCache); die Draw-Phase selbst allokiert nicht.
 *
 * @param glowAlpha wird in der Draw-Phase gelesen (kein Recompose pro Animationsframe).
 */
fun Modifier.glassHighlight(
    shape: Shape = RectangleShape,
    strokeWidth: Dp = 1.dp,
    edgeAlpha: Float = 0.5f,
    glowColor: Color = C0reBrand.Azure,
    glowAlpha: () -> Float = ZeroGlow,
): Modifier = this.drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val edge = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = edgeAlpha), Color.White.copy(alpha = 0f)),
        startY = 0f,
        endY = size.height * EDGE_FADE_FRACTION,
    )
    val edgeStroke = Stroke(width = strokeWidth.toPx())
    val glowStroke = Stroke(width = strokeWidth.toPx() * GLOW_WIDTH_FACTOR)
    onDrawWithContent {
        drawContent()
        val glow = glowAlpha()
        if (glow > 0f) drawOutline(outline, color = glowColor, alpha = glow * GLOW_MAX_ALPHA, style = glowStroke)
        drawOutline(outline, brush = edge, style = edgeStroke)
    }
}

private val ZeroGlow: () -> Float = { 0f }
private const val EDGE_FADE_FRACTION = 0.6f
private const val GLOW_WIDTH_FACTOR = 3f
private const val GLOW_MAX_ALPHA = 0.55f

/**
 * Container mit Lichtkante und animiertem Blau-Glow bei [glowing] (Fokus, Auswahl, Hervorhebung).
 * Bei reduzierter Bewegung wechselt der Glow ohne Animation.
 */
@Composable
fun GlowBorder(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    glowing: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val glow by animateFloatAsState(
        targetValue = if (glowing) 1f else 0f,
        animationSpec = C0reTheme.motion.effects(),
        label = "c0reGlowBorder",
    )
    Box(modifier = modifier.glassHighlight(shape = shape, glowAlpha = { glow }), content = content)
}
