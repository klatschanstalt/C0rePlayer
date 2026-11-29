package com.c0replayer.core.designsystem.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Kontinuierliche Ecken (Superellipsen-Annäherung): Jede Ecke ist eine kubische Bézier-Kurve, die
 * um den Faktor `1 + smoothing` früher auf der Kante beginnt als ein Kreisbogen gleichen Radius.
 * Dadurch steigt die Krümmung sanft an statt sprunghaft – die Fläche wirkt „gegossen“ statt gestanzt.
 *
 * Erbt von [CornerBasedShape], damit Material-3-[Shapes] direkt darauf abgebildet werden können.
 * Bei `smoothing = 0` entspricht die Form praktisch einer [androidx.compose.foundation.shape.RoundedCornerShape].
 * Reicht der Platz für die verlängerte Ecke nicht (z. B. Pillen-Form), fällt die Kurve automatisch
 * auf die Kreis-Annäherung zurück.
 */
class SmoothCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    val smoothing: Float = DEFAULT_SMOOTHING,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp, smoothing: Float = DEFAULT_SMOOTHING) :
        this(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius), smoothing)

    constructor(
        topStart: Dp,
        topEnd: Dp,
        bottomEnd: Dp,
        bottomStart: Dp,
        smoothing: Float = DEFAULT_SMOOTHING,
    ) : this(CornerSize(topStart), CornerSize(topEnd), CornerSize(bottomEnd), CornerSize(bottomStart), smoothing)

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = SmoothCornerShape(topStart, topEnd, bottomEnd, bottomStart, smoothing)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) {
            return Outline.Rectangle(size.toRect())
        }
        val ltr = layoutDirection == LayoutDirection.Ltr
        val path = smoothRectPath(
            width = size.width,
            height = size.height,
            topLeft = if (ltr) topStart else topEnd,
            topRight = if (ltr) topEnd else topStart,
            bottomRight = if (ltr) bottomEnd else bottomStart,
            bottomLeft = if (ltr) bottomStart else bottomEnd,
            smoothing = smoothing.coerceIn(0f, 1f),
        )
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SmoothCornerShape) return false
        return topStart == other.topStart && topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd && bottomStart == other.bottomStart && smoothing == other.smoothing
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + smoothing.hashCode()
        return result
    }

    override fun toString(): String =
        "SmoothCornerShape(topStart=$topStart, topEnd=$topEnd, bottomEnd=$bottomEnd, bottomStart=$bottomStart, smoothing=$smoothing)"

    companion object {
        /** Ähnlich wahrgenommen wie die „kontinuierlichen Ecken“ aktueller Systemoberflächen. */
        const val DEFAULT_SMOOTHING = 0.6f
    }
}

private fun Size.toRect() = androidx.compose.ui.geometry.Rect(0f, 0f, width, height)

/** Bézier-Tension für einen Viertelkreis (Standard-Annäherung 4/3·(√2−1)). */
private const val CIRCLE_TENSION = 0.5523f

/** Zusätzliche Tension pro Smoothing-Einheit: hält die Kurve länger an der Kante. */
private const val SMOOTH_TENSION_GAIN = 0.15f

/** Ecken-Geometrie: Ausdehnung entlang der Kante und Anteil, der als gerader Kontrollarm verbleibt. */
private class Corner(radius: Float, smoothing: Float, maxExtent: Float) {
    val extent: Float
    val arm: Float

    init {
        val r = radius.coerceAtLeast(0f)
        extent = (r * (1f + smoothing)).coerceAtMost(maxExtent)
        val effectiveSmoothing = if (r > 0f) (extent / r - 1f).coerceIn(0f, smoothing) else 0f
        val tension = CIRCLE_TENSION + SMOOTH_TENSION_GAIN * effectiveSmoothing
        arm = extent * (1f - tension)
    }
}

internal fun smoothRectPath(
    width: Float,
    height: Float,
    topLeft: Float,
    topRight: Float,
    bottomRight: Float,
    bottomLeft: Float,
    smoothing: Float,
): Path {
    val maxExtent = minOf(width, height) / 2f
    val tl = Corner(topLeft, smoothing, maxExtent)
    val tr = Corner(topRight, smoothing, maxExtent)
    val br = Corner(bottomRight, smoothing, maxExtent)
    val bl = Corner(bottomLeft, smoothing, maxExtent)
    return Path().apply {
        moveTo(tl.extent, 0f)
        lineTo(width - tr.extent, 0f)
        cubicTo(width - tr.arm, 0f, width, tr.arm, width, tr.extent)
        lineTo(width, height - br.extent)
        cubicTo(width, height - br.arm, width - br.arm, height, width - br.extent, height)
        lineTo(bl.extent, height)
        cubicTo(bl.arm, height, 0f, height - bl.arm, 0f, height - bl.extent)
        lineTo(0f, tl.extent)
        cubicTo(0f, tl.arm, tl.arm, 0f, tl.extent, 0f)
        close()
    }
}

/** Material-3-Formen auf die Radius-Tokens abgebildet – alle mit kontinuierlichen Ecken. */
val C0reShapes: Shapes = Shapes(
    extraSmall = SmoothCornerShape(C0reRadii.Default.xs),
    small = SmoothCornerShape(C0reRadii.Default.s),
    medium = SmoothCornerShape(C0reRadii.Default.m),
    large = SmoothCornerShape(C0reRadii.Default.l),
    extraLarge = SmoothCornerShape(C0reRadii.Default.xl),
)
