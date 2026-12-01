package com.c0replayer.core.network.plex

import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem

/** Übersetzt Plex-Metadaten in Domain-Modelle. */
object PlexMapper {

    fun kindOf(type: String?): ContentKind? = when (type) {
        "movie" -> ContentKind.MOVIE
        "show" -> ContentKind.SERIES
        else -> null
    }

    /** Nur Film- und Serien-Sektionen werden zu Kategorien. */
    fun toCategory(section: PlexDirectory, sourceId: Long, sortOrder: Int = 0): Category? {
        val key = section.key ?: return null
        val kind = kindOf(section.type) ?: return null
        return Category(
            id = categoryId(sourceId, kind, key),
            sourceId = sourceId,
            remoteId = key,
            name = section.title ?: key,
            kind = kind,
            sortOrder = sortOrder,
        )
    }

    fun toVodItem(meta: PlexMetadata, sourceId: Long, server: PlexServer, sectionKey: String? = null): VodItem? {
        val ratingKey = meta.ratingKey ?: return null
        val kind = kindOf(meta.type) ?: return null
        val part = meta.firstPart
        return VodItem(
            id = StableId.of(sourceId, if (kind == ContentKind.MOVIE) "movie" else "series", ratingKey),
            sourceId = sourceId,
            categoryId = sectionKey?.let { categoryId(sourceId, kind, it) },
            remoteId = ratingKey,
            kind = kind,
            title = meta.title ?: ratingKey,
            plot = meta.summary,
            posterUrl = PlexUrls.storedImageUrl(sourceId, meta.thumb),
            backdropUrl = PlexUrls.storedImageUrl(sourceId, meta.art),
            year = meta.year,
            rating = meta.rating ?: meta.audienceRating,
            genre = meta.genres.mapNotNull { it.tag }.joinToString(", ").ifEmpty { null },
            durationSec = meta.duration?.let { it / 1000 },
            streamUrl = if (kind == ContentKind.MOVIE) part?.key?.let { PlexUrls.storedStreamUrl(sourceId, it) } else null,
            containerExtension = part?.container,
            addedAt = (meta.addedAt ?: 0L) * 1000L,
            imdbId = meta.externalIds.imdb,
            tmdbId = meta.externalIds.tmdb,
        )
    }

    /** Episoden ohne abspielbaren Part werden verworfen. */
    fun toEpisode(meta: PlexMetadata, sourceId: Long, server: PlexServer, showRatingKey: String? = null): Episode? {
        if (meta.type != null && meta.type != "episode") return null
        val ratingKey = meta.ratingKey ?: return null
        val seriesKey = meta.grandparentRatingKey ?: showRatingKey ?: return null
        val partKey = meta.firstPart?.key ?: return null
        val number = meta.index ?: 0
        return Episode(
            id = StableId.of(sourceId, "episode", ratingKey),
            seriesId = StableId.of(sourceId, "series", seriesKey),
            sourceId = sourceId,
            remoteId = ratingKey,
            season = meta.parentIndex ?: 0,
            episode = number,
            title = meta.title ?: "Episode $number",
            plot = meta.summary,
            streamUrl = PlexUrls.storedStreamUrl(sourceId, partKey),
            durationSec = meta.duration?.let { it / 1000 },
            thumbnailUrl = PlexUrls.storedImageUrl(sourceId, meta.thumb),
            imdbId = meta.externalIds.imdb,
            tmdbId = meta.externalIds.tmdb,
        )
    }

    private fun categoryId(sourceId: Long, kind: ContentKind, key: String): Long =
        StableId.of(sourceId, if (kind == ContentKind.MOVIE) "cat-movie" else "cat-series", key)
}
