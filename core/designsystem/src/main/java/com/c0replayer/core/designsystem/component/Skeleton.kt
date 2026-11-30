package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Dauer eines Shimmer-Durchlaufs. */
private const val SHIMMER_DURATION_MS = 1300

/**
 * Platzhalter-Fläche während des Ladens. Bei [visible] = false bleibt der Inhalt unverändert.
 * [animated] = null folgt der Systemeinstellung: bei reduzierter Bewegung statisch (kein Shimmer).
 */
fun Modifier.skeleton(
    visible: Boolean = true,
    shape: Shape? = null,
    animated: Boolean? = null,
): Modifier = if (!visible) this else composed {
    val motion = C0reTheme.motion
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainerHighest
    // Blauer Glanz (Azure/Ice) statt neutralem Weiß.
    val highlight = if (C0reTheme.glass.isDark) C0reBrand.Azure.copy(alpha = 0.22f) else C0reBrand.Sky.copy(alpha = 0.45f)
    val core = if (C0reTheme.glass.isDark) C0reBrand.Ice.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.7f)
    val resolvedShape = shape ?: MaterialTheme.shapes.small
    val shimmer = animated ?: !motion.reducedMotion
    val progress: State<Float>? = if (shimmer) {
        rememberInfiniteTransition(label = "c0reSkeleton").animateFloat(
            initialValue = -1f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_DURATION_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "c0reSkeletonProgress",
        )
    } else {
        null
    }
    this
        .clearAndSetSemantics { }
        .clip(resolvedShape)
        .background(base)
        .drawWithCache {
            val bandWidth = size.width * SHIMMER_BAND_FRACTION
            val bandSize = Size(bandWidth, size.height)
            val width = size.width
            val brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, highlight, core, highlight, Color.Transparent),
                startX = 0f,
                endX = bandWidth,
            )
            onDrawWithContent {
                // Inhalt wird bewusst nicht gezeichnet: das Skeleton ersetzt ihn visuell.
                val p = progress?.value
                if (p != null) {
                    translate(left = width * p) { drawRect(brush, size = bandSize) }
                }
            }
        }
}

private const val SHIMMER_BAND_FRACTION = 0.6f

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
