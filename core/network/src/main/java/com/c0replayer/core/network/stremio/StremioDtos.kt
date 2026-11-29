package com.c0replayer.core.network.stremio

import com.c0replayer.core.network.json.FlexibleBooleanSerializer
import com.c0replayer.core.network.json.FlexibleDoubleSerializer
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleLongSerializer
import com.c0replayer.core.network.json.FlexibleStringListSerializer
import com.c0replayer.core.network.json.FlexibleStringSerializer
import com.c0replayer.core.network.json.flexString
import com.c0replayer.core.network.json.flexStringList
import com.c0replayer.core.network.json.get
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class StremioManifest(
    val id: String? = null,
    val version: String? = null,
    val name: String? = null,
    val description: String? = null,
    val logo: String? = null,
    val background: String? = null,
    @Serializable(FlexibleStringListSerializer::class) val types: List<String> = emptyList(),
    val catalogs: List<StremioCatalogDescriptor> = emptyList(),
    /** Gemischt: Strings ("stream") oder Objekte ({name, types, idPrefixes}). */
    val resources: List<JsonElement> = emptyList(),
    @Serializable(FlexibleStringListSerializer::class) val idPrefixes: List<String> = emptyList(),
) {
    /** Prüft, ob das Addon die Ressource (optional für einen Typ) anbietet. */
    fun supportsResource(resource: String, type: String? = null): Boolean = resources.any { element ->
        when (element) {
            is JsonPrimitive -> element.flexString() == resource && (type == null || types.isEmpty() || type in types)
            is JsonObject -> element["name"].flexString() == resource &&
                (type == null || element["types"].flexStringList().let { it.isEmpty() || type in it })
            else -> false
        }
    }
}

@Serializable
data class StremioCatalogDescriptor(
    val type: String? = null,
    val id: String? = null,
    val name: String? = null,
    val extra: List<StremioExtra> = emptyList(),
)

@Serializable
data class StremioExtra(
    val name: String? = null,
    @Serializable(FlexibleBooleanSerializer::class) val isRequired: Boolean? = null,
    @Serializable(FlexibleStringListSerializer::class) val options: List<String> = emptyList(),
)

@Serializable
internal data class StremioCatalogResponse(val metas: List<StremioMeta> = emptyList())

@Serializable
internal data class StremioMetaResponse(val meta: StremioMeta? = null)

@Serializable
internal data class StremioStreamResponse(val streams: List<StremioStream> = emptyList())

@Serializable
data class StremioMeta(
    val id: String? = null,
    val type: String? = null,
    val name: String? = null,
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    @Serializable(FlexibleStringSerializer::class) val releaseInfo: String? = null,
    @Serializable(FlexibleStringSerializer::class) val released: String? = null,
    @Serializable(FlexibleDoubleSerializer::class) val imdbRating: Double? = null,
    @Serializable(FlexibleStringListSerializer::class) val genres: List<String> = emptyList(),
    @Serializable(FlexibleStringSerializer::class) val runtime: String? = null,
    val videos: List<StremioVideo> = emptyList(),
)

@Serializable
data class StremioVideo(
    val id: String? = null,
    val title: String? = null,
    val name: String? = null,
    @Serializable(FlexibleIntSerializer::class) val season: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val episode: Int? = null,
    @Serializable(FlexibleIntSerializer::class) val number: Int? = null,
    @Serializable(FlexibleStringSerializer::class) val released: String? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
    val description: String? = null,
)

/** Ein abspielbarer Stream eines Addons. */
@Serializable
data class StremioStream(
    val url: String? = null,
    val ytId: String? = null,
    val infoHash: String? = null,
    @Serializable(FlexibleIntSerializer::class) val fileIdx: Int? = null,
    val externalUrl: String? = null,
    val title: String? = null,
    val name: String? = null,
    val description: String? = null,
    val behaviorHints: StremioBehaviorHints? = null,
) {
    /** Direkt per HTTP abspielbar (Torrent-/YouTube-Streams benötigen externe Handler). */
    val isDirectlyPlayable: Boolean get() = !url.isNullOrBlank()
}

@Serializable
data class StremioBehaviorHints(
    @Serializable(FlexibleBooleanSerializer::class) val notWebReady: Boolean? = null,
    val bingeGroup: String? = null,
    val filename: String? = null,
    @Serializable(FlexibleLongSerializer::class) val videoSize: Long? = null,
    /** `{ request: {Header: Wert}, response: {...} }` – roh belassen. */
    val proxyHeaders: JsonElement? = null,
) {
    /** Vom Addon geforderte Request-Header für den Player. */
    val requestHeaders: Map<String, String>
        get() = (proxyHeaders["request"] as? JsonObject)
            ?.mapNotNull { (key, value) -> value.flexString()?.let { key to it } }
            ?.toMap()
            .orEmpty()
}
