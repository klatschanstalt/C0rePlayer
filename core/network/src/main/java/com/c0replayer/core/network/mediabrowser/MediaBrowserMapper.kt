package com.c0replayer.core.network.mediabrowser

import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import java.time.Instant
import java.time.OffsetDateTime

/** Übersetzt Jellyfin-/Emby-Items in Domain-Modelle. */
object MediaBrowserMapper {
    private const val TICKS_PER_SECOND = 10_000_000L

    /** Views mit `CollectionType` movies/tvshows/livetv werden zu Kategorien. */
    fun toCategory(view: MediaBrowserItem, sourceId: Long, sortOrder: Int = 0): Category? {
        val id = view.id ?: return null
        val kind = when (view.collectionType?.lowercase()) {
            "movies" -> ContentKind.MOVIE
            "tvshows" -> ContentKind.SERIES
            "livetv" -> ContentKind.LIVE
            else -> return null
        }
        return Category(
            id = categoryId(sourceId, kind, id),
            sourceId = sourceId,
            remoteId = id,
            name = view.name ?: id,
            kind = kind,
            sortOrder = sortOrder,
        )
    }

    fun toVodItem(item: MediaBrowserItem, sourceId: Long, session: MediaBrowserSession, parentViewId: String? = null): VodItem? {
        val id = item.id ?: return null
        val kind = when (item.type) {
            "Movie" -> ContentKind.MOVIE
            "Series" -> ContentKind.SERIES
            else -> return null
        }
        return VodItem(
            id = StableId.of(sourceId, if (kind == ContentKind.MOVIE) "movie" else "series", id),
            sourceId = sourceId,
            categoryId = parentViewId?.let { categoryId(sourceId, kind, it) },
            remoteId = id,
            kind = kind,
            title = item.name ?: id,
            plot = item.overview,
            posterUrl = item.imageTags["Primary"]?.let { MediaBrowserUrls.image(session, id, "Primary", it) },
            backdropUrl = item.backdropImageTags.firstOrNull()?.let { MediaBrowserUrls.image(session, id, "Backdrop", it) },
            year = item.productionYear,
            rating = item.communityRating,
            genre = item.genres.joinToString(", ").ifEmpty { null },
            durationSec = item.runTimeTicks?.let { it / TICKS_PER_SECOND },
            streamUrl = if (kind == ContentKind.MOVIE) MediaBrowserUrls.storedStream(sourceId, id) else null,
            containerExtension = item.container,
            addedAt = parseDateMs(item.dateCreated) ?: 0L,
            imdbId = ExternalIds.fromProviderIds(item.providerIds).imdb,
            tmdbId = ExternalIds.fromProviderIds(item.providerIds).tmdb,
        )
    }

    fun toEpisode(item: MediaBrowserItem, sourceId: Long, session: MediaBrowserSession, seriesRemoteId: String? = null): Episode? {
        val id = item.id ?: return null
        val seriesId = item.seriesId ?: seriesRemoteId ?: return null
        val number = item.indexNumber ?: 0
        return Episode(
            id = StableId.of(sourceId, "episode", id),
            seriesId = StableId.of(sourceId, "series", seriesId),
            sourceId = sourceId,
            remoteId = id,
            season = item.parentIndexNumber ?: 0,
            episode = number,
            title = item.name ?: "Episode $number",
            plot = item.overview,
            streamUrl = MediaBrowserUrls.storedStream(sourceId, id),
            durationSec = item.runTimeTicks?.let { it / TICKS_PER_SECOND },
            thumbnailUrl = item.imageTags["Primary"]?.let { MediaBrowserUrls.image(session, id, "Primary", it) },
            imdbId = ExternalIds.fromProviderIds(item.providerIds).imdb,
            tmdbId = ExternalIds.fromProviderIds(item.providerIds).tmdb,
        )
    }

    fun toChannel(item: MediaBrowserItem, sourceId: Long, session: MediaBrowserSession, sortOrder: Int = 0): Channel? {
        val id = item.id ?: return null
        val number = (item.channelNumber ?: item.number)?.trim()
        return Channel(
            id = StableId.of(sourceId, "live", id),
            sourceId = sourceId,
            remoteId = id,
            name = item.name ?: id,
            number = number?.toIntOrNull() ?: number?.substringBefore('.')?.toIntOrNull(),
            logoUrl = item.imageTags["Primary"]?.let { MediaBrowserUrls.image(session, id, "Primary", it) },
            streamUrl = MediaBrowserUrls.storedStream(sourceId, id),
            sortOrder = sortOrder,
        )
    }

    /** Akzeptiert ISO-8601 mit `Z` oder Offset und bis zu 9 Nachkommastellen. */
    internal fun parseDateMs(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
    }

    private fun categoryId(sourceId: Long, kind: ContentKind, remoteId: String): Long {
        val key = when (kind) {
            ContentKind.LIVE -> "cat-live"
            ContentKind.MOVIE -> "cat-movie"
            ContentKind.SERIES -> "cat-series"
        }
        return StableId.of(sourceId, key, remoteId)
    }
}
