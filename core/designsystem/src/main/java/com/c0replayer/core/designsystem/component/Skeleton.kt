package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.LocalC0reColorScheme
import com.c0replayer.core.designsystem.theme.LocalC0reGlass
import com.c0replayer.core.designsystem.theme.LocalC0reMotion
import com.c0replayer.core.designsystem.theme.LocalC0reShapes
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Dauer eines Shimmer-Durchlaufs. */
private const val SHIMMER_DURATION_MS = 1300

/** Breite des Glanzbands relativ zur Platzhalterbreite. */
private const val SHIMMER_BAND_FRACTION = 0.6f
private const val SHIMMER_START = -1f
private const val SHIMMER_END = 1.6f

/**
 * Platzhalter-Fläche während des Ladens. Bei [visible] = false bleibt der Inhalt unverändert.
 * [animated] = null folgt der Systemeinstellung: bei reduzierter Bewegung statisch (kein Shimmer).
 * Der Inhalt wird nicht gezeichnet und seine Semantik entfällt (`clearAndSetSemantics`).
 *
 * Umgesetzt als `Modifier.Node`; der Shimmer-Fortschritt läuft als Endlos-Animation mit reiner Neuzeichnung.
 */
fun Modifier.skeleton(
    visible: Boolean = true,
    shape: Shape? = null,
    animated: Boolean? = null,
): Modifier = if (!visible) this else this then SkeletonElement(shape, animated)

internal data class SkeletonElement(
    val shape: Shape?,
    val animated: Boolean?,
) : ModifierNodeElement<SkeletonNode>() {
    override fun create() = SkeletonNode(shape, animated)

    override fun update(node: SkeletonNode) {
        node.update(shape, animated)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "skeleton"
        properties["shape"] = shape
        properties["animated"] = animated
    }
}

internal class SkeletonNode(
    private var shape: Shape?,
    private var animated: Boolean?,
) : Modifier.Node(), DrawModifierNode, SemanticsModifierNode, CompositionLocalConsumerModifierNode {

    private var progress = SHIMMER_START
    private var shimmerJob: Job? = null

    override val shouldClearDescendantSemantics: Boolean get() = true

    override fun SemanticsPropertyReceiver.applySemantics() = Unit

    override fun onAttach() {
        restartShimmer()
    }

    override fun onDetach() {
        shimmerJob?.cancel()
        shimmerJob = null
    }

    fun update(shape: Shape?, animated: Boolean?) {
        val animationChanged = this.animated != animated
        this.shape = shape
        this.animated = animated
        if (animationChanged) restartShimmer()
        invalidateDraw()
    }

    private fun isShimmering(): Boolean = animated ?: !currentValueOf(LocalC0reMotion).reducedMotion

    private fun restartShimmer() {
        shimmerJob?.cancel()
        shimmerJob = null
        progress = SHIMMER_START
        if (!isShimmering()) return
        shimmerJob = coroutineScope.launch {
            var startMs = -1L
            while (true) {
                withInfiniteAnimationFrameMillis { frameMs ->
                    if (startMs < 0L) startMs = frameMs
                    val fraction = ((frameMs - startMs) % SHIMMER_DURATION_MS).toFloat() / SHIMMER_DURATION_MS
                    progress = SHIMMER_START + (SHIMMER_END - SHIMMER_START) * fraction
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        // Inhalt wird bewusst nicht gezeichnet: das Skeleton ersetzt ihn visuell.
        val base = currentValueOf(LocalC0reColorScheme).surfaceContainerHighest
        val dark = currentValueOf(LocalC0reGlass).isDark
        // Blauer Glanz (Azure/Ice) statt neutralem Weiß.
        val highlight = if (dark) C0reBrand.Azure.copy(alpha = 0.22f) else C0reBrand.Sky.copy(alpha = 0.45f)
        val core = if (dark) C0reBrand.Ice.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.7f)
        val resolvedShape = shape ?: currentValueOf(LocalC0reShapes).small
        val outline = resolvedShape.createOutline(size, layoutDirection, this)
        drawOutline(outline, color = base)
        if (shimmerVisible()) {
            val bandWidth = size.width * SHIMMER_BAND_FRACTION
            val left = size.width * progress
            // Das Band ist außerhalb transparent (Clamp) und wird so von der Form begrenzt.
            val brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, highlight, core, highlight, Color.Transparent),
                startX = left,
                endX = left + bandWidth,
            )
            drawOutline(outline, brush = brush)
        }
    }

    private fun shimmerVisible(): Boolean = shimmerJob != null
}

/** Freistehender Skeleton-Block (Größe über [modifier]). */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    animated: Boolean? = null,
) {
    Box(modifier = modifier.skeleton(shape = shape, animated = animated))
}

/** Shimmer-Platzhalter mit blauem Glanz (Alias für [SkeletonBox] im Glas-Vokabular). */
@Composable
fun ShimmerSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    animated: Boolean? = null,
) = SkeletonBox(modifier = modifier, shape = shape, animated = animated)

/** Zeile aus Poster-Platzhaltern mit Titelzeile (Weiterschauen, Karussells). */
@Composable
fun SkeletonRow(
    modifier: Modifier = Modifier,
    count: Int = 4,
    itemWidth: Dp = 112.dp,
    itemHeight: Dp = 168.dp,
    animated: Boolean? = null,
) {
    Row(
        modifier = modifier.padding(horizontal = C0reTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        repeat(count) {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                SkeletonBox(Modifier.size(width = itemWidth, height = itemHeight), shape = MaterialTheme.shapes.medium, animated = animated)
                SkeletonBox(Modifier.size(width = itemWidth * 0.7f, height = 12.dp), animated = animated)
            }
        }
    }
}

/** Raster aus Poster-Platzhaltern ([columns] x [rows]) für VOD-/Suchlisten. */
@Composable
fun SkeletonGrid(
    modifier: Modifier = Modifier,
    columns: Int = 3,
    rows: Int = 2,
    itemAspectRatio: Float = 2f / 3f,
    animated: Boolean? = null,
) {
    Column(
        modifier = modifier.padding(horizontal = C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                repeat(columns) {
                    SkeletonBox(
                        modifier = Modifier.weight(1f).aspectRatio(itemAspectRatio),
                        shape = MaterialTheme.shapes.medium,
                        animated = animated,
                    )
                }
            }
        }
    }
}
