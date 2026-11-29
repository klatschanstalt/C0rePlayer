package com.c0replayer.core.network.xtream

import com.c0replayer.core.network.json.FlexibleBooleanSerializer
import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import com.c0replayer.core.network.json.FlexibleStringListSerializer
import com.c0replayer.core.network.json.FlexibleStringSerializer
import com.c0replayer.core.network.json.flexDouble
import com.c0replayer.core.network.json.flexLong
import com.c0replayer.core.network.json.flexString
import com.c0replayer.core.network.json.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Zugangsdaten eines Xtream-Codes-Panels. Die Basis-URL darf Pfad, Slash oder `player_api.php` enthalten
 * und wird bei jedem Request normalisiert. [toString] gibt keine Geheimnisse aus.
 */
data class XtreamCredentials(
    val baseUrl: String,
    val username: String,
    val password: String,
) {
    override fun toString(): String = "XtreamCredentials(***)"
}

/** Ergebnis von `player_api.php` ohne Aktion. */
data class XtreamAccount(
    val userInfo: XtreamUserInfo,
    val serverInfo: XtreamServerInfo?,
)

@Serializable
data class XtreamUserInfo(
    @Serializable(FlexibleStringSerializer::class) val username: String? = null,
    @Serializable(FlexibleIntSerializer::class) val auth: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val status: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("exp_date") val expDate: Long? = null,
    @Serializable(FlexibleBooleanSerializer::class) @SerialName("is_trial") val isTrial: Boolean? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("active_cons") val activeConnections: Int? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("max_connections") val maxConnections: Int? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("created_at") val createdAt: Long? = null,
    @Serializable(FlexibleStringListSerializer::class)
    @SerialName("allowed_output_formats")
    val allowedOutputFormats: List<String> = emptyList(),
)

@Serializable
data class XtreamServerInfo(
    @Serializable(FlexibleStringSerializer::class) val url: String? = null,
    @Serializable(FlexibleStringSerializer::class) val port: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("https_port") val httpsPort: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("server_protocol") val serverProtocol: String? = null,
    @Serializable(FlexibleStringSerializer::class) val timezone: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("timestamp_now") val timestampNow: Long? = null,
)

@Serializable
data class XtreamCategory(
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_id") val categoryId: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_name") val categoryName: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("parent_id") val parentId: Int? = null,
)

@Serializable
data class XtreamLiveStream(
    @Serializable(FlexibleIntSerializer::class) val num: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val name: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("stream_type") val streamType: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("stream_id") val streamId: Long? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("stream_icon") val streamIcon: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("epg_channel_id") val epgChannelId: String? = null,
    @Serializable(FlexibleLongSerializer::class) val added: Long? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_id") val categoryId: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("tv_archive") val tvArchive: Int? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("tv_archive_duration") val tvArchiveDuration: Int? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("direct_source") val directSource: String? = null,
)

@Serializable
data class XtreamVodStream(
    @Serializable(FlexibleIntSerializer::class) val num: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val name: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("stream_id") val streamId: Long? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("stream_icon") val streamIcon: String? = null,
    @Serializable(FlexibleDoubleSerializer::class) val rating: Double? = null,
    @Serializable(FlexibleDoubleSerializer::class) @SerialName("rating_5based") val rating5Based: Double? = null,
    @Serializable(FlexibleLongSerializer::class) val added: Long? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_id") val categoryId: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("container_extension") val containerExtension: String? = null,
    @Serializable(FlexibleStringSerializer::class) val plot: String? = null,
    @Serializable(FlexibleStringSerializer::class) val genre: String? = null,
    @Serializable(FlexibleStringSerializer::class) val year: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("direct_source") val directSource: String? = null,
    @Serializable(FlexibleStringSerializer::class) val tmdb: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("tmdb_id") val tmdbIdAlt: String? = null,
)

@Serializable
data class XtreamSeries(
    @Serializable(FlexibleIntSerializer::class) val num: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val name: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("series_id") val seriesId: Long? = null,
    @Serializable(FlexibleStringSerializer::class) val cover: String? = null,
    @Serializable(FlexibleStringSerializer::class) val plot: String? = null,
    @Serializable(FlexibleStringSerializer::class) val cast: String? = null,
    @Serializable(FlexibleStringSerializer::class) val director: String? = null,
    @Serializable(FlexibleStringSerializer::class) val genre: String? = null,
    @Serializable(FlexibleStringSerializer::class) val releaseDate: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("release_date") val releaseDateAlt: String? = null,
    @Serializable(FlexibleLongSerializer::class) @SerialName("last_modified") val lastModified: Long? = null,
    @Serializable(FlexibleDoubleSerializer::class) val rating: Double? = null,
    @Serializable(FlexibleStringListSerializer::class) @SerialName("backdrop_path") val backdropPath: List<String> = emptyList(),
    @Serializable(FlexibleStringSerializer::class) @SerialName("episode_run_time") val episodeRunTime: String? = null,
    @Serializable(FlexibleStringSerializer::class) val tmdb: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("tmdb_id") val tmdbIdAlt: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_id") val categoryId: String? = null,
) {
    val release: String? get() = releaseDate ?: releaseDateAlt
}

/** Detailblock `info` aus `get_series_info`. */
@Serializable
data class XtreamSeriesDetails(
    @Serializable(FlexibleStringSerializer::class) val name: String? = null,
    @Serializable(FlexibleStringSerializer::class) val cover: String? = null,
    @Serializable(FlexibleStringSerializer::class) val plot: String? = null,
    @Serializable(FlexibleStringSerializer::class) val cast: String? = null,
    @Serializable(FlexibleStringSerializer::class) val director: String? = null,
    @Serializable(FlexibleStringSerializer::class) val genre: String? = null,
    @Serializable(FlexibleStringSerializer::class) val releaseDate: String? = null,
    @Serializable(FlexibleDoubleSerializer::class) val rating: Double? = null,
    @Serializable(FlexibleStringListSerializer::class) @SerialName("backdrop_path") val backdropPath: List<String> = emptyList(),
    @Serializable(FlexibleStringSerializer::class) @SerialName("category_id") val categoryId: String? = null,
)

@Serializable
data class XtreamSeason(
    @Serializable(FlexibleIntSerializer::class) @SerialName("season_number") val seasonNumber: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val name: String? = null,
    @Serializable(FlexibleStringSerializer::class) val cover: String? = null,
    @Serializable(FlexibleStringSerializer::class) val overview: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("episode_count") val episodeCount: Int? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("air_date") val airDate: String? = null,
)

@Serializable
data class XtreamEpisode(
    @Serializable(FlexibleStringSerializer::class) val id: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("episode_num") val episodeNum: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val title: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("container_extension") val containerExtension: String? = null,
    @Serializable(FlexibleIntSerializer::class) val season: Int? = null,
    /** Roh belassen, weil manche Panels `[]` statt eines Objekts liefern. */
    val info: JsonElement? = null,
) {
    val durationSecs: Long? get() = info["duration_secs"].flexLong()
    val plot: String? get() = info["plot"].flexString()
    val image: String? get() = info["movie_image"].flexString()
    val rating: Double? get() = info["rating"].flexDouble()
}

/** Zusammengeführtes Ergebnis von `get_series_info`. */
data class XtreamSeriesInfo(
    val seriesId: Long,
    val details: XtreamSeriesDetails?,
    val seasons: List<XtreamSeason>,
    val episodes: List<XtreamEpisode>,
)
