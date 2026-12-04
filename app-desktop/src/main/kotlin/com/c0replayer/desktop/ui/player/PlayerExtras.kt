package com.c0replayer.desktop.ui.player

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.opensubtitles.OpenSubtitlesClient
import com.c0replayer.core.network.opensubtitles.SubtitleResult
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.ui.hiddenCategoryIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.nio.file.Files

/** Optionale Datenquellen des Players (alles mit Default, der Aufrufer reicht nur an, was er hat). */
class PlayerExtras(
    /** Aktuell gespielter Sender (nur Live). */
    val channel: Channel? = null,
    /** Aktuelle Senderliste in Anzeigereihenfolge für Vor/Zurück. */
    val channels: Flow<List<Channel>>? = null,
    /** Startet einen anderen Sender (Aufrufer löst die Quelle auf und ersetzt die Wiedergabe). */
    val onPlayChannel: ((Channel) -> Unit)? = null,
    /** Aktuelle und nächste Sendung eines Senders aus dem EPG. */
    val nowNext: (suspend (Channel) -> Pair<EpgProgram?, EpgProgram?>)? = null,
    /** OpenSubtitles-Suche; `null` = nicht verfügbar. */
    val subtitles: SubtitleSearchProvider? = null,
) {
    companion object {
        val None = PlayerExtras()

        /** Verdrahtung mit dem App-Graphen (Senderliste wie im Live-Browser, EPG-Repository, OpenSubtitles-Key). */
        fun forGraph(graph: AppGraph, channel: Channel?, onPlayChannel: (Channel) -> Unit): PlayerExtras = PlayerExtras(
            channel = channel,
            channels = combine(graph.live.visibleChannels(), graph.hiddenCategoryIds()) { list, hidden ->
                if (hidden.isEmpty()) list else list.filter { it.categoryId !in hidden }
            },
            onPlayChannel = onPlayChannel,
            nowNext = { c ->
                val epgId = c.epgChannelId?.takeIf { it.isNotBlank() }
                if (epgId == null) {
                    null to null
                } else {
                    val now = System.currentTimeMillis()
                    val programs = graph.live.programsInWindow(listOf(epgId), now, now + NOW_NEXT_WINDOW_MS)[epgId].orEmpty()
                    NowNext.pick(programs, now)
                }
            },
            subtitles = OpenSubtitlesProvider(graph.secureStorage, graph.okHttp),
        )

        private const val NOW_NEXT_WINDOW_MS = 6 * 3_600_000L
    }
}

/** Untertitelsuche im Player; Fehlertexte sind technisch, die Oberfläche zeigt eigene Meldungen. */
interface SubtitleSearchProvider {
    /** `true`, wenn ein Nutzer-API-Key gespeichert ist. */
    suspend fun hasApiKey(): Boolean

    suspend fun search(query: String, language: String?): AppResult<List<SubtitleResult>>

    /** Lädt die Datei in ein privates Temp-Verzeichnis und liefert den Pfad (für mpv `sub-add`). */
    suspend fun fetch(result: SubtitleResult): AppResult<File>
}

/** OpenSubtitles.com mit dem Nutzer-API-Key aus dem verschlüsselten Speicher; der Key wird nie geloggt. */
internal class OpenSubtitlesProvider(
    private val secure: SecureStorage,
    private val http: OkHttpClient,
    private val client: OpenSubtitlesClient = OpenSubtitlesClient(http, C0reNetworkJson.default, Dispatchers.IO, OpenSubtitlesClient.DEFAULT_BASE_URL),
) : SubtitleSearchProvider {
    private val tempDir: File by lazy {
        Files.createTempDirectory("c0re-subs-").toFile().apply {
            setReadable(false, false); setWritable(false, false); setExecutable(false, false)
            setReadable(true, true); setWritable(true, true); setExecutable(true, true)
            deleteOnExit()
        }
    }

    private suspend fun key(): String? = secure.openSubtitlesApiKey.first()?.takeIf { it.isNotBlank() }

    override suspend fun hasApiKey(): Boolean = key() != null

    override suspend fun search(query: String, language: String?): AppResult<List<SubtitleResult>> =
        client.search(key(), query = query, languages = listOfNotNull(language?.takeIf { it.isNotBlank() }))

    override suspend fun fetch(result: SubtitleResult): AppResult<File> {
        val apiKey = key() ?: return AppResult.Error("API-Key fehlt")
        // Optionaler Login erhöht das Kontingent; Fehlschlag ist unkritisch.
        val token = secure.openSubtitlesLogin()?.let { (user, pass) -> client.login(apiKey, user, pass).getOrNull() }
        return when (val download = client.download(apiKey, result.fileId, token)) {
            is AppResult.Error -> AppResult.Error(download.message)
            is AppResult.Success -> withContext(Dispatchers.IO) {
                runCatching {
                    val name = sanitizeFileName(download.data.fileName ?: result.fileName, result.fileId)
                    val target = File(tempDir, name)
                    val request = Request.Builder().url(download.data.link).header("User-Agent", OpenSubtitlesClient.USER_AGENT).build()
                    http.newCall(request).execute().use { response ->
                        check(response.isSuccessful) { "HTTP ${response.code}" }
                        val body = checkNotNull(response.body) { "leere Antwort" }
                        target.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
                    }
                    target.deleteOnExit()
                    target
                }.fold({ AppResult.Success(it) }, { AppResult.Error(it.message ?: it::class.java.simpleName) })
            }
        }
    }

    internal companion object {
        /** Nur sichere Dateinamen (kein Pfadtrenner, nur bekannte Endung), sonst `<id>.srt`. */
        fun sanitizeFileName(raw: String?, fileId: Long): String {
            val base = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().trim('.')
            val ext = base.substringAfterLast('.', "").lowercase()
            return if (base.isNotEmpty() && ext in setOf("srt", "ass", "ssa", "sub", "vtt")) "$fileId-$base" else "$fileId.srt"
        }
    }
}
