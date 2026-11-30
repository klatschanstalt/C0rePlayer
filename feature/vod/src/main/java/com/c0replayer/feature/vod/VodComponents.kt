package com.c0replayer.feature.vod

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Bild (Backdrop, Episoden-Vorschau, Download-Poster) mit ruhigem Verlaufs-Platzhalter wie die Poster des
 * Designsystems, falls keine URL vorhanden ist oder das Laden fehlschlägt. Poster im Raster nutzen `PosterCard`.
 */
@Composable
internal fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    placeholderIcon: ImageVector? = Icons.Filled.Movie,
    bluePlaceholder: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val placeholder = if (bluePlaceholder) {
        Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.55f), colors.primary.copy(alpha = 0.18f)))
    } else {
        Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHighest))
    }
    Box(
        modifier = modifier.background(placeholder),
        contentAlignment = Alignment.Center,
    ) {
        if (placeholderIcon != null) Icon(
            imageVector = placeholderIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(32.dp),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Laufzeit in ganze Stunden und Minuten zerlegt (mindestens 1 Minute, sprachneutral und JVM-testbar). */
internal data class RuntimeParts(val hours: Int, val minutes: Int)

internal fun runtimeOf(durationSec: Long): RuntimeParts {
    val totalMinutes = (durationSec.coerceAtLeast(0) / 60).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours == 0) RuntimeParts(0, minutes.coerceAtLeast(1)) else RuntimeParts(hours, minutes)
}

/** Kurze Laufzeitangabe: 5_400 s → "1 h 30 min" bzw. "1 Std. 30 Min.", 2_700 s → "45 min". */
@Composable
@ReadOnlyComposable
internal fun runtimeLabel(durationSec: Long): String {
    val (hours, minutes) = runtimeOf(durationSec)
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.vod_runtime_hours_minutes, hours, minutes)
        hours > 0 -> stringResource(R.string.vod_runtime_hours, hours)
        else -> stringResource(R.string.vod_runtime_minutes, minutes)
    }
}

/** Bewertung mit einer Nachkommastelle im Zahlenformat der Locale ("7,5" bzw. "7.5"). */
internal fun formatRating(rating: Double, locale: Locale): String = String.format(locale, "%.1f", rating)

@Composable
@ReadOnlyComposable
internal fun ratingLabel(rating: Double): String = formatRating(rating, LocalConfiguration.current.locales[0])

/** Kurzes Bewertungs-Badge für Poster, z. B. „★ 7,5“; `null` ohne (positive) Bewertung. */
@Composable
@ReadOnlyComposable
internal fun ratingBadge(rating: Double?): String? =
    rating?.takeIf { it > 0 }?.let { stringResource(R.string.vod_rating_badge, ratingLabel(it)) }

@Composable
@ReadOnlyComposable
internal fun OfflineDownload.statusLabel(): String = when (state) {
    DownloadState.QUEUED -> stringResource(R.string.vod_download_queued)
    DownloadState.DOWNLOADING -> stringResource(R.string.vod_download_downloading, percent.roundToInt())
    DownloadState.PAUSED -> stringResource(R.string.vod_download_paused, percent.roundToInt())
    DownloadState.COMPLETED -> stringResource(R.string.vod_download_completed)
    DownloadState.FAILED -> stringResource(R.string.vod_download_failed)
    DownloadState.REMOVING -> stringResource(R.string.vod_download_removing)
}

/** Größenangabe über den lokalisierten System-Formatter ("1,5 MB" bzw. "1.5 MB"). */
@Composable
internal fun OfflineDownload.sizeLabel(): String {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
    return when {
        state == DownloadState.COMPLETED && totalBytes > 0 -> size(totalBytes)
        totalBytes > 0 -> "${size(bytesDownloaded)} / ${size(totalBytes)}"
        else -> size(bytesDownloaded)
    }
}

/** Ein fehlgeschlagener Download darf erneut angestoßen werden, alle anderen Zustände nicht. */
internal val OfflineDownload?.canEnqueue: Boolean get() = this == null || state == DownloadState.FAILED

/**
 * Zentriert einen Zustands-Hinweis (Leer/Fehler/Gesperrt) und macht ihn scrollbar, damit bei großer Schrift
 * oder niedrigen TV-Fenstern nichts abgeschnitten wird.
 */
@Composable
internal fun StateContainer(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}
