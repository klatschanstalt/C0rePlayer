package com.c0replayer.core.network.plex

import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.network.json.FlexibleStringSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Verbindung zu einem Plex Media Server. Der Token stammt vom Benutzer (BYOC) und wird nie geloggt.
 * @param clientIdentifier stabile, pro Installation zufällige Geräte-ID.
 */
data class PlexServer(
    val baseUrl: String,
    val token: String,
    val clientIdentifier: String,
) {
    override fun toString(): String = "PlexServer(***)"
}

@Serializable
internal data class PlexEnvelope(
    @SerialName("MediaContainer") val container: PlexMediaContainer = PlexMediaContainer(),
)

@Serializable
internal data class PlexMediaContainer(
    @Serializable(FlexibleIntSerializer::class) val size: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val totalSize: Int? = null,
    @SerialName("Directory") val directories: List<PlexDirectory> = emptyList(),
    @SerialName("Metadata") val metadata: List<PlexMetadata> = emptyList(),
)

/** Bibliotheks-Sektion (`type` = movie, show, artist, photo). */
@Serializable
data class PlexDirectory(
    @Serializable(FlexibleStringSerializer::class) val key: String? = null,
    @Serializable(FlexibleStringSerializer::class) val title: String? = null,
    @Serializable(FlexibleStringSerializer::class) val type: String? = null,
    @Serializable(FlexibleStringSerializer::class) val thumb: String? = null,
    @Serializable(FlexibleStringSerializer::class) val art: String? = null,
)

@Serializable
data class PlexGuid(@Serializable(FlexibleStringSerializer::class) val id: String? = null)

@Serializable
data class PlexMetadata(
    @Serializable(FlexibleStringSerializer::class) val ratingKey: String? = null,
    @Serializable(FlexibleStringSerializer::class) val key: String? = null,
    @Serializable(FlexibleStringSerializer::class) val type: String? = null,
    @Serializable(FlexibleStringSerializer::class) val title: String? = null,
    @Serializable(FlexibleStringSerializer::class) val summary: String? = null,
    @Serializable(FlexibleIntSerializer::class) val year: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val thumb: String? = null,
    @Serializable(FlexibleStringSerializer::class) val art: String? = null,
    @Serializable(FlexibleLongSerializer::class) val duration: Long? = null,
    @Serializable(FlexibleDoubleSerializer::class) val rating: Double? = null,
    @Serializable(FlexibleDoubleSerializer::class) val audienceRating: Double? = null,
    @Serializable(FlexibleLongSerializer::class) val addedAt: Long? = null,
    @Serializable(FlexibleIntSerializer::class) val index: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val parentIndex: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val parentRatingKey: String? = null,
    @Serializable(FlexibleStringSerializer::class) val grandparentRatingKey: String? = null,
    @Serializable(FlexibleStringSerializer::class) val grandparentTitle: String? = null,
    @Serializable(FlexibleIntSerializer::class) val leafCount: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val childCount: Int? = null,
    @SerialName("Genre") val genres: List<PlexTag> = emptyList(),
    @SerialName("Media") val media: List<PlexMedia> = emptyList(),
    /** Externe Guids (nur mit `includeGuids=1`), z. B. `imdb://tt0133093`. */
    @SerialName("Guid") val guids: List<PlexGuid> = emptyList(),
) {
    val externalIds: ExternalIds get() = ExternalIds.fromPlexGuids(guids.mapNotNull { it.id })

    /** Erster abspielbarer Part (Plex liefert Medien als Media → Part). */
    val firstPart: PlexPart? get() = media.firstNotNullOfOrNull { m -> m.parts.firstOrNull { it.key != null } }
}

@Serializable
data class PlexTag(
    @Serializable(FlexibleStringSerializer::class) val tag: String? = null,
)

@Serializable
data class PlexMedia(
    @Serializable(FlexibleStringSerializer::class) val container: String? = null,
    @Serializable(FlexibleStringSerializer::class) val videoResolution: String? = null,
    @SerialName("Part") val parts: List<PlexPart> = emptyList(),
)

@Serializable
data class PlexPart(
    @Serializable(FlexibleStringSerializer::class) val id: String? = null,
    @Serializable(FlexibleStringSerializer::class) val key: String? = null,
    @Serializable(FlexibleStringSerializer::class) val container: String? = null,
    @Serializable(FlexibleLongSerializer::class) val duration: Long? = null,
)

/** Eine Seite von Sektionsinhalten. */
data class PlexPage(
    val items: List<PlexMetadata>,
    val totalSize: Int?,
)
