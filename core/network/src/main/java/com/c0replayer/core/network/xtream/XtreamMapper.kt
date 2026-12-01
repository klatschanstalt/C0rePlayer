package com.c0replayer.core.network.xtream

import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.network.json.MetaText

/**
 * Übersetzt Xtream-DTOs in Domain-Modelle mit deterministischen IDs. Stream-URLs sind credential-freie Platzhalter
 * (`SourceUrls`); die `credentials`-Parameter bleiben aus Kompatibilitätsgründen erhalten, werden aber nicht gespeichert.
 */
object XtreamMapper {

    fun categoryKey(kind: ContentKind): String = when (kind) {
        ContentKind.LIVE -> "cat-live"
        ContentKind.MOVIE -> "cat-movie"
        ContentKind.SERIES -> "cat-series"
    }

    fun categoryId(sourceId: Long, kind: ContentKind, remoteId: String): Long =
        StableId.of(sourceId, categoryKey(kind), remoteId)

    fun channelId(sourceId: Long, streamId: Long): Long = StableId.of(sourceId, "live", streamId)
    fun movieId(sourceId: Long, streamId: Long): Long = StableId.of(sourceId, "movie", streamId)
    fun seriesId(sourceId: Long, seriesId: Long): Long = StableId.of(sourceId, "series", seriesId)
    fun episodeId(sourceId: Long, episodeId: String): Long = StableId.of(sourceId, "episode", episodeId)

    fun toCategory(dto: XtreamCategory, sourceId: Long, kind: ContentKind, sortOrder: Int = 0): Category? {
        val remoteId = dto.categoryId ?: return null
        return Category(
            id = categoryId(sourceId, kind, remoteId),
            sourceId = sourceId,
            remoteId = remoteId,
            name = dto.categoryName ?: remoteId,
            kind = kind,
            sortOrder = sortOrder,
        )
    }

    fun toChannel(dto: XtreamLiveStream, sourceId: Long, credentials: XtreamCredentials, sortOrder: Int = 0): Channel? {
        val streamId = dto.streamId ?: return null
        val hasArchive = dto.tvArchive == 1
        return Channel(
            id = channelId(sourceId, streamId),
            sourceId = sourceId,
            categoryId = dto.categoryId?.let { categoryId(sourceId, ContentKind.LIVE, it) },
            remoteId = streamId.toString(),
            name = dto.name ?: streamId.toString(),
            number = dto.num,
            logoUrl = dto.streamIcon,
            streamUrl = SourceUrls.xtream(sourceId, SourceUrls.KIND_LIVE, streamId, "ts"),
            epgChannelId = dto.epgChannelId,
            catchupType = if (hasArchive) CatchupType.XTREAM else CatchupType.NONE,
            catchupDays = if (hasArchive) (dto.tvArchiveDuration ?: 0).coerceAtLeast(0) else 0,
            sortOrder = sortOrder,
        )
    }

    fun toMovie(dto: XtreamVodStream, sourceId: Long, credentials: XtreamCredentials): VodItem? {
        val streamId = dto.streamId ?: return null
        val ext = dto.containerExtension ?: "mp4"
        return VodItem(
            id = movieId(sourceId, streamId),
            sourceId = sourceId,
            categoryId = dto.categoryId?.let { categoryId(sourceId, ContentKind.MOVIE, it) },
            remoteId = streamId.toString(),
            kind = ContentKind.MOVIE,
            title = dto.name ?: streamId.toString(),
            plot = dto.plot,
            posterUrl = dto.streamIcon,
            year = MetaText.year(dto.year) ?: MetaText.year(dto.name),
            rating = dto.rating,
            genre = dto.genre,
            streamUrl = SourceUrls.xtream(sourceId, SourceUrls.KIND_MOVIE, streamId, ext),
            containerExtension = ext,
            addedAt = (dto.added ?: 0L) * 1000L,
            tmdbId = ExternalIds.tmdbOrNull(dto.tmdb ?: dto.tmdbIdAlt),
        )
    }

    fun toSeries(dto: XtreamSeries, sourceId: Long): VodItem? {
        val seriesId = dto.seriesId ?: return null
        return VodItem(
            id = seriesId(sourceId, seriesId),
            sourceId = sourceId,
            categoryId = dto.categoryId?.let { categoryId(sourceId, ContentKind.SERIES, it) },
            remoteId = seriesId.toString(),
            kind = ContentKind.SERIES,
            title = dto.name ?: seriesId.toString(),
            plot = dto.plot,
            posterUrl = dto.cover,
            backdropUrl = dto.backdropPath.firstOrNull(),
            year = MetaText.year(dto.release),
            rating = dto.rating,
            genre = dto.genre,
            durationSec = MetaText.runtimeSeconds(dto.episodeRunTime),
            addedAt = (dto.lastModified ?: 0L) * 1000L,
            tmdbId = ExternalIds.tmdbOrNull(dto.tmdb ?: dto.tmdbIdAlt),
        )
    }

    fun toEpisodes(info: XtreamSeriesInfo, sourceId: Long, credentials: XtreamCredentials): List<Episode> =
        info.episodes.mapNotNull { toEpisode(it, info.seriesId, sourceId, credentials) }

    fun toEpisode(dto: XtreamEpisode, remoteSeriesId: Long, sourceId: Long, credentials: XtreamCredentials): Episode? {
        val episodeId = dto.id ?: return null
        val episodeNumber = dto.episodeNum ?: 0
        return Episode(
            id = episodeId(sourceId, episodeId),
            seriesId = seriesId(sourceId, remoteSeriesId),
            sourceId = sourceId,
            remoteId = episodeId,
            season = dto.season ?: 0,
            episode = episodeNumber,
            title = dto.title ?: "Episode $episodeNumber",
            plot = dto.plot,
            streamUrl = SourceUrls.xtream(sourceId, SourceUrls.KIND_SERIES, episodeId, dto.containerExtension ?: "mp4"),
            durationSec = dto.durationSecs,
            thumbnailUrl = dto.image,
        )
    }
}
