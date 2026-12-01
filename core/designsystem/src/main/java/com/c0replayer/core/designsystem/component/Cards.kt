package com.c0replayer.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import kotlin.math.roundToInt

/** Seitenverhältnis von Film-/Serien-Postern. */
const val POSTER_ASPECT_RATIO = 2f / 3f

/**
 * Poster im Format 2:3 mit Titel darunter. Ohne Bild (BYOC-Quellen liefern oft keins) erscheint
 * eine ruhige Verlaufsfläche mit dem Titel – nie ein kaputtes Bild-Symbol.
 *
 * @param imageModel alles, was Coil laden kann (URL, Uri, Datei); `null` = Platzhalter.
 * @param progress Weiterschauen-Fortschritt 0..1 oder `null`.
 * @param badge kurzer Text oben links (z. B. „4K“).
 */
@Composable
fun PosterCard(
    title: String,
    imageModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
    badge: String? = null,
    width: Dp = 128.dp,
) {
    val shape = MaterialTheme.shapes.medium
    val progressText = progress?.let { stringResource(R.string.c0re_progress_watched, (it.coerceIn(0f, 1f) * 100).roundToInt()) }
    Column(
        modifier = modifier
            .width(width)
            .c0reFocusIndication(shape = shape)
            // Clip vor clickable: Fokus-/Ripple-Fläche folgt der Kartenform (sonst eckiges Overlay bei D-Pad-Fokus).
            // Der Textblock hält dafür Abstand zu den abgerundeten Ecken und zum Fokusrahmen.
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (progressText != null) stateDescription = progressText },
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(POSTER_ASPECT_RATIO)
                .clip(shape)
                .background(posterPlaceholderBrush()),
        ) {
            Icon(
                imageVector = com.c0replayer.core.designsystem.icons.C0reIcons.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.Center).size(40.dp),
            )
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (badge != null) {
                InfoBadge(
                    text = badge,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(C0reTheme.spacing.s),
                )
            }
            if (progress != null) {
                ProgressStrip(
                    progress = progress,
                    trackColor = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.s),
                )
            }
        }
        Column(
            modifier = Modifier.padding(start = C0reTheme.spacing.s, end = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Sender-Kachel: Logo, Name, optional „Jetzt läuft“ mit Fortschritt und Live-Badge.
 * Ohne Logo erscheinen die Initialen des Sendernamens.
 */
@Composable
fun ChannelTile(
    name: String,
    logoModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowPlaying: String? = null,
    progress: Float? = null,
    isLive: Boolean = false,
    liveLabel: String? = null,
) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .c0reFocusIndication(shape = shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initialsOf(name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (logoModel != null) {
                AsyncImage(
                    model = logoModel,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(C0reTheme.spacing.s - C0reTheme.spacing.xxs),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xxs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isLive) {
                    if (liveLabel != null) LiveBadge(text = liveLabel, pulsing = false) else LiveBadge(pulsing = false)
                }
            }
            if (nowPlaying != null) {
                Text(
                    text = nowPlaying,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (progress != null) {
                ProgressStrip(progress = progress, modifier = Modifier.padding(top = C0reTheme.spacing.xs))
            }
        }
    }
}

/** Abschnittstitel mit optionaler Aktion (z. B. „Alle anzeigen“). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (onAction != null) {
            TextButton(onClick = onAction) {
                // Liegt oft über dem Ambient-Verlauf: abgedunkelte Akzentfarbe hält WCAG AA (reines primary ~3,6:1).
                Text(
                    text = actionLabel ?: stringResource(R.string.c0re_show_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.selectedOnIndicator(),
                )
            }
        }
    }
}

@Composable
private fun posterPlaceholderBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(colors.primaryContainer, colors.surfaceContainerHigh))
}

@Composable
private fun placeholderBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHighest))
}

/** Bis zu zwei Initialen aus Wörtern des Namens (Ziffern/Buchstaben), z. B. „Das Erste HD“ → „DE“. */
internal fun initialsOf(name: String): String {
    val words = name.split(' ', '-', '_', '.').filter { word -> word.any { it.isLetterOrDigit() } }
    return words.take(2)
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "?" }
}

/** Gemeinsamer Glas-Container (Tönung/Rand wie GlassCard) für Listenzeilen; Trenner via [GlassListDivider]. */
@Composable
fun GlassListGroup(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    com.c0replayer.core.designsystem.glass.GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        content = content,
    )
}

/** Dezenter Trenner zwischen Zeilen einer [GlassListGroup]. */
@Composable
fun GlassListDivider(modifier: Modifier = Modifier) {
    androidx.compose.material3.HorizontalDivider(
        modifier = modifier.padding(horizontal = C0reTheme.spacing.l),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
