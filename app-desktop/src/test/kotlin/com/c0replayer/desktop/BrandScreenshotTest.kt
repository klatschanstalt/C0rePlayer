package com.c0replayer.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.WindowState
import com.c0replayer.core.data.R
import com.c0replayer.core.database.entity.EpgProgramEntity
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.app.DesktopSync
import com.c0replayer.desktop.ui.AppState
import com.c0replayer.desktop.ui.AppUi
import com.c0replayer.desktop.ui.C0reColors
import com.c0replayer.desktop.ui.Destination
import com.c0replayer.desktop.ui.PlaybackController
import com.c0replayer.desktop.ui.Texts
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * Erzeugt Marketing-Screenshots der Desktop-App mit neutralen Demodaten (keine echten Sender/Marken) für
 * docs/brand (scripts/make-brand-assets.py). Läuft nur mit `-Dc0re.brandShots=true`.
 */
class BrandScreenshotTest {
    @Test
    fun renderBrandScreens() {
        if (System.getProperty("c0re.brandShots") != "true") return
        val dir = Files.createTempDirectory("c0re-brand").toFile()
        val graph = AppGraph(dir)
        try {
            runBlocking { seed(graph, dir) }
            val out = File("build/brand").apply { mkdirs() }
            listOf(Destination.LIVE to "desktop-live", Destination.GUIDE to "desktop-guide", Destination.MOVIES to "desktop-movies").forEach { (d, name) ->
                render(graph, dir, d, File(out, "$name.png"))
            }
            // Banner (SVG) zur Sichtprüfung rastern – Skia ignoriert die SMIL-Animationen (statisches Bild).
            listOf("hero-dark", "hero-light").forEach { name ->
                val svg = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "docs/brand/$name.svg") }.first { it.isFile }
                val dom = org.jetbrains.skia.svg.SVGDOM(org.jetbrains.skia.Data.makeFromBytes(svg.readBytes()))
                dom.setContainerSize(1280f, 400f)
                val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(1280, 400)
                dom.render(surface.canvas)
                File(out, "$name.png").writeBytes(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        } finally {
            graph.close()
            dir.deleteRecursively()
        }
    }

    private suspend fun seed(graph: AppGraph, dir: File) {
        val channels = listOf(
            "News 24" to "News", "World Report" to "News", "Arena Sports" to "Sport", "Match Day" to "Sport",
            "Cinema One" to "Movies", "Classic Movies" to "Movies", "Nature Docs" to "Documentaries", "Science Hub" to "Documentaries",
            "Kids World" to "Kids", "Cartoon Hour" to "Kids", "Music Hits" to "Music", "City TV" to "Regional",
        )
        val playlist = File(dir, "demo.m3u").apply {
            writeText(buildString {
                appendLine("#EXTM3U")
                channels.forEachIndexed { i, (name, group) ->
                    appendLine("#EXTINF:-1 tvg-id=\"ch$i\" tvg-chno=\"${i + 1}\" group-title=\"$group\",$name")
                    appendLine("https://stream.example.invalid/live/$i.m3u8")
                }
                listOf("Northern Lights", "The Last Harbor", "Silent Orbit", "City of Glass", "Paper Moon", "Iron Valley", "Blue Hour", "Wild Coast")
                    .forEachIndexed { i, t ->
                        appendLine("#EXTINF:-1 group-title=\"Movies\",$t (${2018 + i % 7})")
                        appendLine("https://stream.example.invalid/movie/$i.mkv")
                    }
            })
        }
        val id = graph.sourceSecrets.add(SourceConfig(name = "Demo", type = SourceType.M3U, url = playlist.toURI().toString()))
        check(graph.sync.sync(id))
        val now = System.currentTimeMillis()
        val slot = 30 * 60_000L
        val start0 = now / slot * slot - slot
        val titles = listOf("Morning Brief", "Live Match", "Evening News", "Feature Film", "Wild Planet", "Top 40", "Science Now", "Cartoon Club", "Local Report", "Late Show")
        var pid = 1L
        val programs = channels.indices.flatMap { c ->
            var t = start0 - (c % 3) * 15 * 60_000L
            (0 until 12).map { k ->
                val len = (30 + ((c + k) % 4) * 30) * 60_000L
                EpgProgramEntity(
                    id = pid++, sourceId = id, epgChannelId = "ch$c", startMs = t, endMs = t + len,
                    title = titles[(c + k) % titles.size], subtitle = null,
                    description = "Demo programme description.", category = null, iconUrl = null, episodeNum = null,
                    isSportEvent = c in 2..3, isLive = false, syncToken = 1,
                ).also { t += len }
            }
        }
        graph.database.epgDao().upsertAll(programs)
    }

    private fun render(graph: AppGraph, dir: File, destination: Destination, file: File) {
        val state = AppState(
            graph, DesktopSync(graph.scope, graph.sources, graph.sync), DesktopSettings(File(dir, "desktop.properties")),
            PlaybackController(Result.failure(UnsatisfiedLinkError("not needed"))),
        )
        state.destination = destination
        val scene = ImageComposeScene(width = 1600, height = 1000, density = Density(1.15f)) {
            com.c0replayer.core.designsystem.theme.C0reTheme(themeMode = com.c0replayer.core.designsystem.theme.C0reThemeMode.DARK) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppUi(state, Texts(de = false), AndroidStrings(R.names, R.RESOURCE_DIR, Locale.ENGLISH), WindowState(), "2.11")
                }
            }
        }
        var frame = scene.render(0)
        repeat(30) { i ->
            Thread.sleep(100)
            frame = scene.render((i + 1) * 100_000_000L)
        }
        scene.close()
        file.writeBytes(frame.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
}
