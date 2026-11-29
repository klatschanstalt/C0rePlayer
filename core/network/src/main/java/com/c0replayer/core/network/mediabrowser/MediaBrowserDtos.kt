package com.c0replayer.core.network.mediabrowser

import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import com.c0replayer.core.network.json.FlexibleStringSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Server-Variante der gemeinsamen MediaBrowser-API. */
enum class MediaBrowserFlavor { JELLYFIN, EMBY }

/** Item-Typen für `IncludeItemTypes`. */
enum class MediaBrowserItemType(val apiName: String) {
    MOVIE("Movie"),
    SERIES("Series"),
    SEASON("Season"),
    EPISODE("Episode"),
    TV_CHANNEL("TvChannel"),
}

/** Angemeldete Sitzung; [toString] gibt keinen Token aus. */
data class MediaBrowserSession(
    val flavor: MediaBrowserFlavor,
    val serverUrl: String,
    val userId: String,
    val accessToken: String,
    val deviceId: String,
) {
    override fun toString(): String = "MediaBrowserSession(flavor=$flavor, ***)"
}

@Serializable
internal data class MbAuthRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String,
)

@Serializable
internal data class MbAuthResponse(
    @SerialName("AccessToken") val accessToken: String? = null,
    @SerialName("User") val user: MbUser? = null,
    @SerialName("ServerId") val serverId: String? = null,
)

@Serializable
internal data class MbUser(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
)

@Serializable
internal data class MbItemsResponse(
    @SerialName("Items") val items: List<MediaBrowserItem> = emptyList(),
    @Serializable(FlexibleIntSerializer::class) @SerialName("TotalRecordCount") val totalRecordCount: Int? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("StartIndex") val startIndex: Int? = null,
)

@Serializable
data class MediaBrowserItem(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("ProductionYear") val productionYear: Int? = null,
    @Serializable(FlexibleDoubleSerializer::class) @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @Serializable(FlexibleLongSerializer::class) @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("IndexNumber") val indexNumber: Int? = null,
    @Serializable(FlexibleIntSerializer::class) @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @Serializable(FlexibleStringSerializer::class) @SerialName("ChannelNumber") val channelNumber: String? = null,
    @Serializable(FlexibleStringSerializer::class) @SerialName("Number") val number: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
)

/** Eine Seite einer Item-Abfrage. */
data class MediaBrowserPage(
    val items: List<MediaBrowserItem>,
    val totalRecordCount: Int,
    val startIndex: Int,
) {
    val hasMore: Boolean get() = startIndex + items.size < totalRecordCount
}
