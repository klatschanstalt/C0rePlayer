package com.c0replayer.core.network.stremio

import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.network.json.MetaText

/**
 * Übersetzt Stremio-Metadaten in Domain-Modelle.
 *
 * Stremio liefert Streams erst auf Anfrage. `streamUrl` verweist daher auf den Stream-Endpunkt des Addons
 * (`.../stream/{type}/{id}.json`), den der Player über [StremioClient.getStreams] auflöst.
 */
object StremioMapper {

    fun kindOf(type: String?): ContentKind? = when (type) {
        "movie" -> ContentKind.MOVIE
        "series" -> ContentKind.SERIES
        else -> null
    }

    fun toCategory(catalog: StremioCatalogDescriptor, sourceId: Long, sortOrder: Int = 0): Category? {
        val id = catalog.id ?: return null
        val kind = kindOf(catalog.type) ?: return null
        val remoteId = "${catalog.type}/$id"
        return Category(
            id = categoryId(sourceId, kind, remoteId),
            sourceId = sourceId,
            remoteId = remoteId,
            name = catalog.name ?: id,
            kind = kind,
            sortOrder = sortOrder,
        )
    }

    fun toVodItem(meta: StremioMeta, sourceId: Long, baseUrl: String, catalog: StremioCatalogDescriptor? = null): VodItem? {
        val id = meta.id ?: return null
        val type = meta.type ?: catalog?.type ?: return null
        val kind = kindOf(type) ?: return null
        return VodItem(
            id = StableId.of(sourceId, if (kind == ContentKind.MOVIE) "movie" else "series", id),
            sourceId = sourceId,
            categoryId = catalog?.id?.let { categoryId(sourceId, kind, "${catalog.type}/$it") },
            remoteId = id,
            kind = kind,
            title = meta.name ?: id,
            plot = meta.description,
            posterUrl = meta.poster,
            backdropUrl = meta.background,
            year = MetaText.year(meta.releaseInfo) ?: MetaText.year(meta.released),
            rating = meta.imdbRating,
            genre = meta.genres.joinToString(", ").ifEmpty { null },
            durationSec = MetaText.runtimeSeconds(meta.runtime),
            streamUrl = if (kind == ContentKind.MOVIE) StremioUrls.resource(baseUrl, "stream", type, id) else null,
            imdbId = ExternalIds.fromStremioId(id).imdb,
            tmdbId = ExternalIds.fromStremioId(id).tmdb,
        )
    }

    /** Episoden aus `meta.videos`; Einträge ohne Staffel/Episode (Trailer o. Ä.) werden übersprungen. */
    fun toEpisodes(meta: StremioMeta, sourceId: Long, baseUrl: String): List<Episode> {
        val seriesRemoteId = meta.id ?: return emptyList()
        val type = meta.type ?: "series"
        return meta.videos.mapNotNull { video ->
            val videoId = video.id ?: return@mapNotNull null
            val season = video.season ?: return@mapNotNull null
            val number = video.episode ?: video.number ?: return@mapNotNull null
            Episode(
                id = StableId.of(sourceId, "episode", videoId),
                seriesId = StableId.of(sourceId, "series", seriesRemoteId),
                sourceId = sourceId,
                remoteId = videoId,
                season = season,
                episode = number,
                title = video.title ?: video.name ?: "Episode $number",
                plot = video.overview ?: video.description,
                streamUrl = StremioUrls.resource(baseUrl, "stream", type, videoId),
                thumbnailUrl = video.thumbnail,
            )
        }.sortedWith(compareBy({ it.season }, { it.episode }))
    }

    private fun categoryId(sourceId: Long, kind: ContentKind, remoteId: String): Long =
        StableId.of(sourceId, if (kind == ContentKind.MOVIE) "cat-movie" else "cat-series", remoteId)
}
