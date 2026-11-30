package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.theme.C0reTheme

/**
 * „LIVE“-Kennzeichnung in leuchtendem Azure. Der Punkt pulsiert und ein weicher Glow atmet um die Pille;
 * bei reduzierter Bewegung oder [pulsing] = false bleibt alles statisch.
 */
@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.c0re_live),
    pulsing: Boolean = true,
) {
    val extended = C0reTheme.extendedColors
    val animate = pulsing && !C0reTheme.motion.reducedMotion
    val pulse: State<Float> = if (animate) {
        rememberInfiniteTransition(label = "c0reLivePulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(LIVE_PULSE_MS), RepeatMode.Reverse),
            label = "c0reLivePulseAlpha",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val glowColor = extended.liveGlow
    Row(
        modifier = modifier
            .drawBehind {
                val a = if (animate) (1.35f - pulse.value) * GLOW_PEAK else GLOW_STATIC
                val h = size.height
                for (i in 1..GLOW_RINGS) {
                    val g = i * GLOW_RING_STEP_DP.dp.toPx()
                    drawRoundRect(
                        color = glowColor,
                        topLeft = Offset(-g, -g),
                        size = Size(size.width + 2f * g, h + 2f * g),
                        cornerRadius = CornerRadius(h / 2f + g),
                        alpha = a / (i * GLOW_FALLOFF),
                    )
                }
            }
            .clip(CircleShape)
            .background(extended.live)
            .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .graphicsLayer { alpha = pulse.value }
                .clip(CircleShape)
                .background(extended.onLive),
        )
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = extended.onLive, maxLines = 1)
    }
}

private const val GLOW_RINGS = 3
private const val GLOW_RING_STEP_DP = 3
private const val GLOW_FALLOFF = 2.2f
private const val GLOW_PEAK = 0.5f
private const val GLOW_STATIC = 0.3f
private const val LIVE_PULSE_MS = 900

/** Kleines Text-Badge (z. B. „4K“, „NEU“, Episodenzahl) auf Postern und Kacheln. */
@Composable
fun InfoBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(containerColor)
            .padding(horizontal = C0reTheme.spacing.s - C0reTheme.spacing.xxs, vertical = C0reTheme.spacing.xxs),
    )
}

/**
 * Schlanker Fortschrittsbalken (Weiterschauen, laufende Sendung). [progress] wird auf 0..1 begrenzt.
 * Bewusst eigene Zeichnung statt LinearProgressIndicator: keine Stop-Markierung, feste Höhe, Spur aus dem Theme.
 */
@Composable
fun ProgressStrip(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = C0reTheme.extendedColors.progressTrack,
) {
    val value = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxWidth(value)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color),
        )
    }
}
