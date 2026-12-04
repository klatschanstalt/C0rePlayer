package com.c0replayer.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.WindowState
import com.c0replayer.core.data.R
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.app.DesktopSync
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.AppState
import com.c0replayer.desktop.ui.AppUi
import com.c0replayer.desktop.ui.C0reColors
import com.c0replayer.desktop.ui.Destination
import com.c0replayer.desktop.ui.PlaybackController
import com.c0replayer.desktop.ui.Texts
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * Rendert die Hauptbildschirme headless (ohne Fenster, ohne libmpv) mit echten Daten: eine lokale Playlist wird
 * über die gemeinsame Sync-Pipeline importiert. Prüft, dass nichts abstürzt, und legt PNGs unter
 * `build/screens/` ab (Sichtprüfung, CI-Artefakt).
 */
class ScreenRenderTest {
    private lateinit var dir: File
    private lateinit var graph: AppGraph
    private val out = File("build/screens").apply { mkdirs() }

    @BeforeTest
    fun setUp() = runBlocking {
        dir = Files.createTempDirectory("c0re-ui").toFile()
        graph = AppGraph(dir)
        val playlist = File(dir, "demo.m3u").apply { writeText(PLAYLIST) }
        val id = graph.sourceSecrets.add(SourceConfig(name = "Demo", type = SourceType.M3U, url = playlist.toURI().toString()))
        check(graph.sync.sync(id)) { "sync failed: ${graph.sync.status.value}" }
    }

    @AfterTest
    fun tearDown() {
        graph.close()
        dir.deleteRecursively()
    }

    private fun render(name: String, destination: Destination, locale: Locale = Locale.GERMAN): File {
        val state = AppState(
            graph,
            DesktopSync(graph.scope, graph.sources, graph.sync),
            DesktopSettings(File(dir, "desktop.properties")),
            PlaybackController(Result.failure(UnsatisfiedLinkError("not needed"))),
        )
        state.destination = destination
        val texts = Texts(de = locale.language == "de")
        val scene = ImageComposeScene(width = 1360, height = 820, density = Density(1f)) {
            com.c0replayer.core.designsystem.theme.C0reTheme(themeMode = com.c0replayer.core.designsystem.theme.C0reThemeMode.DARK) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppUi(state, texts, AndroidStrings(R.names, R.RESOURCE_DIR, locale), WindowState(), "test")
                }
            }
        }
        // Flows (Room/DataStore) liefern asynchron: mehrfach rendern, bis Daten angekommen sind.
        var frame = scene.render(0)
        repeat(20) { i ->
            Thread.sleep(100)
            frame = scene.render((i + 1) * 100_000_000L)
        }
        scene.close()
        val file = File(out, "$name.png")
        file.writeBytes(frame.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        return file
    }

    @Test
    fun rendersMainScreensWithImportedData() {
        listOf(
            "home" to Destination.HOME,
            "live" to Destination.LIVE,
            "guide" to Destination.GUIDE,
            "downloads" to Destination.DOWNLOADS,
            "movies" to Destination.MOVIES,
            "sources" to Destination.SOURCES,
            "settings" to Destination.SETTINGS,
            "search" to Destination.SEARCH,
        ).forEach { (name, destination) ->
            val file = render(name, destination)
            assertTrue(file.length() > 10_000, "$name rendered (${file.length()} bytes)")
        }
        render("live-en", Destination.LIVE, Locale.ENGLISH)
    }

    @Test
    fun importedContentIsVisibleToRepositories() = runBlocking {
        val channels = graph.database.channelDao().countBySource(1)
        assertTrue(channels == 4, "channels: $channels")
        assertTrue(RenderMode.entries.size == 2)
        assertTrue(ContentKind.MOVIE.name == "MOVIE")
    }

    private companion object {
        val PLAYLIST = """
            #EXTM3U
            #EXTINF:-1 tvg-id="das-erste" tvg-chno="1" group-title="Vollprogramm",Das Erste HD
            https://stream.example.invalid/live/1.m3u8
            #EXTINF:-1 tvg-id="zdf" tvg-chno="2" group-title="Vollprogramm",ZDF HD
            https://stream.example.invalid/live/2.m3u8
            #EXTINF:-1 tvg-id="arte" tvg-chno="3" group-title="Kultur",arte HD
            https://stream.example.invalid/live/3.m3u8
            #EXTINF:-1 tvg-id="sport1" tvg-chno="4" group-title="Sport",Sport 1
            https://stream.example.invalid/live/4.m3u8
            #EXTINF:-1 group-title="Filme",Metropolis (1927)
            https://stream.example.invalid/movie/metropolis.mkv
            #EXTINF:-1 group-title="Filme",Nosferatu (1922)
            https://stream.example.invalid/movie/nosferatu.mkv
        """.trimIndent()
    }
}
