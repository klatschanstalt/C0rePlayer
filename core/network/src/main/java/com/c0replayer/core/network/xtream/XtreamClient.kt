@file:OptIn(ExperimentalSerializationApi::class)

package com.c0replayer.core.network.xtream

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.network.di.NetworkJson
import com.c0replayer.core.network.http.HttpEngine
import com.c0replayer.core.network.http.fail
import com.c0replayer.core.network.http.safeNetworkCall
import java.io.BufferedInputStream
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeToSequence
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Client für die Xtream-Codes-API (`player_api.php`).
 *
 * Große Listen (Live-Streams, Filme, Serien) werden streamend aus dem Antwort-Body dekodiert
 * (`Json.decodeToSequence`), sodass nie gleichzeitig Roh-JSON und vollständige Objektliste im Speicher liegen.
 */
class XtreamClient internal constructor(
    private val engine: HttpEngine,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        @NetworkJson json: Json,
        @Dispatcher(C0reDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(HttpEngine(okHttpClient, json), ioDispatcher)

    private val json: Json get() = engine.json

    /** Prüft die Zugangsdaten. `auth == 0` oder fehlendes `user_info` ergeben [AppError.Unauthorized]. */
    suspend fun authenticate(credentials: XtreamCredentials): AppResult<XtreamAccount> = safeNetworkCall(ioDispatcher) {
        val root = engine.getJson(XtreamUrls.playerApi(credentials), JsonElement.serializer())
        val userInfoElement = (root as? JsonObject)?.get("user_info") as? JsonObject
            ?: fail(AppError.Unauthorized())
        val userInfo = json.decodeFromJsonElement(XtreamUserInfo.serializer(), userInfoElement)
        if (userInfo.auth == 0) fail(AppError.Unauthorized())
        val serverInfo = (root["server_info"] as? JsonObject)
            ?.let { json.decodeFromJsonElement(XtreamServerInfo.serializer(), it) }
        XtreamAccount(userInfo, serverInfo)
    }

    suspend fun authenticate(baseUrl: String, username: String, password: String): AppResult<XtreamAccount> =
        authenticate(XtreamCredentials(baseUrl, username, password))

    suspend fun getLiveCategories(credentials: XtreamCredentials): AppResult<List<XtreamCategory>> =
        getList(credentials, "get_live_categories", XtreamCategory.serializer())

    suspend fun getVodCategories(credentials: XtreamCredentials): AppResult<List<XtreamCategory>> =
        getList(credentials, "get_vod_categories", XtreamCategory.serializer())

    suspend fun getSeriesCategories(credentials: XtreamCredentials): AppResult<List<XtreamCategory>> =
        getList(credentials, "get_series_categories", XtreamCategory.serializer())

    suspend fun getLiveStreams(credentials: XtreamCredentials, categoryId: String? = null): AppResult<List<XtreamLiveStream>> =
        collectStream(credentials, "get_live_streams", categoryId, XtreamLiveStream.serializer())

    suspend fun getVodStreams(credentials: XtreamCredentials, categoryId: String? = null): AppResult<List<XtreamVodStream>> =
        collectStream(credentials, "get_vod_streams", categoryId, XtreamVodStream.serializer())

    suspend fun getSeries(credentials: XtreamCredentials, categoryId: String? = null): AppResult<List<XtreamSeries>> =
        collectStream(credentials, "get_series", categoryId, XtreamSeries.serializer())

    /**
     * Streamt alle Live-Sender einzeln an [onItem] (z. B. für Room-Batches à 1.000).
     *
     * Antwortet der Server nicht mit einem JSON-Array (z. B. `{}`, `null` oder leerer Body), liefert der Aufruf
     * einen Fehler (siehe [isUnexpectedFormat]) – nur ein echtes leeres Array `[]` gilt als „keine Einträge“.
     * Einzelne defekte Elemente werden übersprungen; ihre Anzahl erhält [onSkipped] (nur wenn > 0).
     * @return Anzahl der erfolgreich verarbeiteten Einträge.
     */
    suspend fun streamLiveStreams(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        onSkipped: ((Int) -> Unit)? = null,
        onItem: suspend (XtreamLiveStream) -> Unit,
    ): AppResult<Int> = streamAction(credentials, "get_live_streams", categoryId, XtreamLiveStream.serializer(), onSkipped, onItem)

    suspend fun streamVodStreams(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        onSkipped: ((Int) -> Unit)? = null,
        onItem: suspend (XtreamVodStream) -> Unit,
    ): AppResult<Int> = streamAction(credentials, "get_vod_streams", categoryId, XtreamVodStream.serializer(), onSkipped, onItem)

    suspend fun streamSeries(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        onSkipped: ((Int) -> Unit)? = null,
        onItem: suspend (XtreamSeries) -> Unit,
    ): AppResult<Int> = streamAction(credentials, "get_series", categoryId, XtreamSeries.serializer(), onSkipped, onItem)

    /** Staffeln und Episoden einer Serie. `episodes` darf als Objekt (Staffel → Liste) oder Array kommen. */
    suspend fun getSeriesInfo(credentials: XtreamCredentials, seriesId: Long): AppResult<XtreamSeriesInfo> =
        safeNetworkCall(ioDispatcher) {
            val url = XtreamUrls.playerApi(credentials, "get_series_info", mapOf("series_id" to seriesId.toString()))
            val root = engine.getJson(url, JsonElement.serializer()) as? JsonObject ?: fail(AppError.NotFound())
            val details = (root["info"] as? JsonObject)
                ?.let { json.decodeFromJsonElement(XtreamSeriesDetails.serializer(), it) }
            val seasons = (root["seasons"] as? JsonArray).orEmpty()
                .mapNotNull { element -> (element as? JsonObject)?.let { json.decodeFromJsonElement(XtreamSeason.serializer(), it) } }
            val episodes = when (val raw = root["episodes"]) {
                is JsonObject -> raw.entries.flatMap { (season, value) -> decodeEpisodes(value, season.toIntOrNull()) }
                is JsonArray -> raw.flatMap { decodeEpisodes(it, null) }
                else -> emptyList()
            }.sortedWith(compareBy({ it.season ?: 0 }, { it.episodeNum ?: 0 }))
            XtreamSeriesInfo(seriesId, details, seasons, episodes)
        }

    private fun decodeEpisodes(element: JsonElement, seasonHint: Int?): List<XtreamEpisode> {
        val objects = when (element) {
            is JsonArray -> element.filterIsInstance<JsonObject>()
            is JsonObject -> listOf(element)
            else -> emptyList()
        }
        return objects.map { obj ->
            val episode = json.decodeFromJsonElement(XtreamEpisode.serializer(), obj)
            if (episode.season == null && seasonHint != null) episode.copy(season = seasonHint) else episode
        }
    }

    private suspend fun <T> getList(
        credentials: XtreamCredentials,
        action: String,
        serializer: KSerializer<T>,
    ): AppResult<List<T>> = safeNetworkCall(ioDispatcher) {
        when (val root = engine.getJson(XtreamUrls.playerApi(credentials, action), JsonElement.serializer())) {
            is JsonArray -> json.decodeFromJsonElement(ListSerializer(serializer), root)
            else -> emptyList() // Leere Panels liefern gelegentlich `{}` oder `null`.
        }
    }

    private suspend fun <T> collectStream(
        credentials: XtreamCredentials,
        action: String,
        categoryId: String?,
        serializer: DeserializationStrategy<T>,
    ): AppResult<List<T>> {
        val items = ArrayList<T>()
        return when (val result = streamAction(credentials, action, categoryId, serializer, null) { items.add(it) }) {
            is AppResult.Success -> AppResult.Success(items)
            is AppResult.Error -> result
        }
    }

    private suspend fun <T> streamAction(
        credentials: XtreamCredentials,
        action: String,
        categoryId: String?,
        serializer: DeserializationStrategy<T>,
        onSkipped: ((Int) -> Unit)?,
        onItem: suspend (T) -> Unit,
    ): AppResult<Int> = safeNetworkCall(ioDispatcher) {
        val params = categoryId?.let { mapOf("category_id" to it) } ?: emptyMap()
        val request = Request.Builder().url(XtreamUrls.playerApi(credentials, action, params)).get().build()
        engine.stream(request) { input -> decodeArrayStreaming(input, serializer, onSkipped, onItem) }
    }

    /**
     * Dekodiert ein JSON-Array elementweise: Jedes Element wird zunächst als [JsonElement] gelesen und dann
     * einzeln gemappt. Ein defektes Element (falscher Typ, kein Objekt …) wird übersprungen, statt den ganzen
     * Import abzubrechen. Syntaxfehler im JSON selbst brechen weiterhin ab, weil danach nichts mehr lesbar ist.
     */
    private suspend fun <T> decodeArrayStreaming(
        raw: InputStream,
        serializer: DeserializationStrategy<T>,
        onSkipped: ((Int) -> Unit)?,
        onItem: suspend (T) -> Unit,
    ): Int {
        val input = BufferedInputStream(raw, BUFFER_SIZE)
        if (input.peekFirstSignificantByte() != '['.code) fail(unexpectedFormatError())
        var count = 0
        var skipped = 0
        var seen = 0
        for (element in json.decodeToSequence(input, JsonElement.serializer(), DecodeSequenceMode.ARRAY_WRAPPED)) {
            val decoded = decodeElementOrNull(serializer, element)
            if (decoded == null) {
                skipped++
            } else {
                onItem(decoded.value)
                count++
            }
            if (++seen % CANCELLATION_CHECK_INTERVAL == 0) currentCoroutineContext().ensureActive()
        }
        if (skipped > 0) onSkipped?.invoke(skipped)
        return count
    }

    /** Dekodiert ein einzelnes Listenelement; `null` bedeutet „defekt, überspringen“. */
    private fun <T> decodeElementOrNull(serializer: DeserializationStrategy<T>, element: JsonElement): Decoded<T>? =
        try {
            Decoded(json.decodeFromJsonElement(serializer, element))
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }

    private class Decoded<T>(val value: T)

    /** Überspringt Whitespace und UTF-8-BOM und liefert das erste relevante Byte, ohne es zu konsumieren. */
    private fun BufferedInputStream.peekFirstSignificantByte(): Int {
        while (true) {
            mark(1)
            val b = read()
            when {
                b == -1 -> return -1
                b == 0xEF || b == 0xBB || b == 0xBF -> Unit
                Character.isWhitespace(b) -> Unit
                else -> {
                    reset()
                    return b
                }
            }
        }
    }

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val CANCELLATION_CHECK_INTERVAL = 500
        private const val UNEXPECTED_FORMAT_MESSAGE = "Unerwartetes Antwortformat des Servers (keine Liste)"

        private fun unexpectedFormatError(): AppError = AppError.Parse(UNEXPECTED_FORMAT_MESSAGE, XtreamUnexpectedFormatException())

        /**
         * `true`, wenn der Fehler daher rührt, dass der Server statt eines JSON-Arrays etwas anderes geliefert hat
         * (`{}`, `null`, leerer Body). Aufrufer dürfen dann keinen vorhandenen Bestand als „veraltet“ löschen.
         */
        fun isUnexpectedFormat(error: AppError): Boolean =
            error is AppError.Parse && error.cause is XtreamUnexpectedFormatException
    }

    /** Markiert eine Antwort, die kein JSON-Array war. Enthält bewusst keine Antwortausschnitte. */
    class XtreamUnexpectedFormatException : Exception("Unerwartetes Antwortformat des Servers (keine Liste)")
}
