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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
 * „LIVE“-Kennzeichnung. Hintergrund ist ein abgedunkeltes Rot (AA mit weißem Text); der Punkt
 * pulsiert, außer bei reduzierter Bewegung oder [pulsing] = false.
 */
@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.c0re_live),
    pulsing: Boolean = true,
) {
    val extended = C0reTheme.extendedColors
    val animate = pulsing && !C0reTheme.motion.reducedMotion
    val dotAlpha = if (animate) {
        rememberInfiniteTransition(label = "c0reLivePulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(LIVE_PULSE_MS), RepeatMode.Reverse),
            label = "c0reLivePulseAlpha",
        ).value
    } else {
        1f
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(extended.live)
            .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(extended.onLive),
        )
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = extended.onLive, maxLines = 1)
    }
}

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
