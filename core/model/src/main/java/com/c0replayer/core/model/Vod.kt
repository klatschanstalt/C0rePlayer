package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
data class VodItem(
    val id: Long,
    val sourceId: Long,
    val categoryId: Long? = null,
    val remoteId: String,
    val kind: ContentKind,
    val title: String,
    val plot: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val genre: String? = null,
    val durationSec: Long? = null,
    val streamUrl: String? = null,
    val containerExtension: String? = null,
    val addedAt: Long = 0,
    /** Externe IDs (z. B. für Trakt-Scrobbling); nur gesetzt, wenn die Quelle sie liefert. */
    val imdbId: String? = null,
    val tmdbId: Long? = null,
    /** Pro-Eintrag-Header aus der Playlist; haben Vorrang vor der Quelle. */
    val userAgent: String? = null,
    val referrer: String? = null,
)

@Serializable
data class Episode(
    val id: Long,
    val seriesId: Long,
    val sourceId: Long,
    val remoteId: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val plot: String? = null,
    val streamUrl: String,
    val durationSec: Long? = null,
    val thumbnailUrl: String? = null,
    val imdbId: String? = null,
    val tmdbId: Long? = null,
)

@Serializable
enum class ProgressType { LIVE, MOVIE, EPISODE, CATCHUP }

@Serializable
data class WatchProgress(
    val contentKey: String,
    val type: ProgressType,
    val itemId: Long,
    val title: String,
    val posterUrl: String? = null,
    val streamUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
) {
    val fraction: Float get() = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    /** Ab 95 % gilt ein Inhalt als gesehen und verschwindet aus "Weiterschauen". */
    val isCompleted: Boolean get() = fraction >= COMPLETION_THRESHOLD

    companion object {
        const val COMPLETION_THRESHOLD = 0.95f
        fun keyFor(type: ProgressType, itemId: Long): String = "${type.name.lowercase()}:$itemId"
    }
}

@Serializable
enum class DownloadState { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, REMOVING }

@Serializable
data class OfflineDownload(
    val id: String,
    val contentKey: String,
    val title: String,
    val posterUrl: String? = null,
    val uri: String,
    val state: DownloadState,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = -1,
    val createdAt: Long = 0,
) {
    val percent: Float get() = if (totalBytes <= 0) 0f else (bytesDownloaded.toFloat() / totalBytes * 100f).coerceIn(0f, 100f)
}
