package com.c0replayer.feature.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import java.util.Locale
import kotlin.math.roundToInt

/** Bild mit neutralem Platzhalter, falls keine URL vorhanden ist oder das Laden fehlschlägt. */
@Composable
internal fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    placeholderIcon: ImageVector = Icons.Filled.Movie,
) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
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

@Composable
internal fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Kurze Laufzeitangabe: 5_400 s → "1 Std. 30 Min.", 2_700 s → "45 Min.". */
internal fun formatRuntime(durationSec: Long): String {
    val totalMinutes = (durationSec.coerceAtLeast(0) / 60).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours Std. $minutes Min."
        hours > 0 -> "$hours Std."
        else -> "${minutes.coerceAtLeast(1)} Min."
    }
}

internal fun formatRating(rating: Double): String = String.format(Locale.GERMANY, "%.1f", rating)

internal fun OfflineDownload.statusLabel(): String = when (state) {
    DownloadState.QUEUED -> "In Warteschlange"
    DownloadState.DOWNLOADING -> "Wird geladen · ${percent.roundToInt()} %"
    DownloadState.PAUSED -> "Pausiert · ${percent.roundToInt()} %"
    DownloadState.COMPLETED -> "Heruntergeladen"
    DownloadState.FAILED -> "Fehlgeschlagen"
    DownloadState.REMOVING -> "Wird entfernt"
}

internal fun OfflineDownload.sizeLabel(): String = when {
    state == DownloadState.COMPLETED && totalBytes > 0 -> TimeFormat.formatBytes(totalBytes)
    totalBytes > 0 -> "${TimeFormat.formatBytes(bytesDownloaded)} / ${TimeFormat.formatBytes(totalBytes)}"
    else -> TimeFormat.formatBytes(bytesDownloaded)
}

/** Ein fehlgeschlagener Download darf erneut angestoßen werden, alle anderen Zustände nicht. */
internal val OfflineDownload?.canEnqueue: Boolean get() = this == null || state == DownloadState.FAILED
