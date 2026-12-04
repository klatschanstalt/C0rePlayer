package com.c0replayer.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import com.c0replayer.core.data.profile.ProfileResult
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.ui.C0reColors
import com.c0replayer.desktop.ui.LiveScreen
import com.c0replayer.desktop.ui.Texts
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Kindersicherung in der Oberfläche: Im Kinderprofil darf ein Sender aus einer PIN-gesperrten Kategorie weder im
 * ersten Frame noch später sichtbar sein; erlaubte Sender erscheinen.
 */
@OptIn(ExperimentalTestApi::class)
class KidsProfileUiTest {
    private lateinit var dir: File
    private lateinit var graph: AppGraph

    @BeforeTest
    fun setUp() = runBlocking {
        dir = Files.createTempDirectory("c0re-kids").toFile()
        graph = AppGraph(dir)
        val playlist = File(dir, "kids.m3u").apply {
            writeText(
                """
                #EXTM3U
                #EXTINF:-1 tvg-chno="1" group-title="Kinder",Kinderkanal
                https://stream.example.invalid/live/1.m3u8
                #EXTINF:-1 tvg-chno="2" group-title="Erwachsene",Spätfilm Kanal
                https://stream.example.invalid/live/2.m3u8
                """.trimIndent(),
            )
        }
        val id = graph.sourceSecrets.add(SourceConfig(name = "Kids", type = SourceType.M3U, url = playlist.toURI().toString()))
        check(graph.sync.sync(id))
        val locked = graph.live.categories(ContentKind.LIVE).first().single { it.name == "Erwachsene" }
        graph.live.setCategoryLocked(locked.id, true)
        assertEquals(ProfileResult.Done, graph.profiles.create("Kind", isKids = true))
        val kid = graph.profiles.profiles.first().single { it.isKids }
        assertEquals(ProfileResult.Done, graph.profiles.switchTo(kid.id))
        assertTrue(graph.profiles.activeProfile.first().isKids)
    }

    @AfterTest
    fun tearDown() {
        graph.close()
        dir.deleteRecursively()
    }

    @Test
    fun lockedChannelNeverVisibleInKidsProfile() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { com.c0replayer.core.designsystem.theme.C0reTheme(themeMode = com.c0replayer.core.designsystem.theme.C0reThemeMode.DARK) { LiveScreen(graph, Texts(de = true), onPlay = {}) } }
        // Erste Frames: noch bevor die Profil-/Sperrdaten geladen sind, darf nichts Gesperrtes erscheinen.
        repeat(5) {
            mainClock.advanceTimeByFrame()
            assertTrue(onAllNodesWithText("Spätfilm Kanal").fetchSemanticsNodes().isEmpty(), "locked channel visible in early frame")
        }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Kinderkanal").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodesWithText("Spätfilm Kanal").fetchSemanticsNodes().isEmpty(), "locked channel visible")
        assertTrue(onAllNodesWithText("Erwachsene").fetchSemanticsNodes().isEmpty(), "locked category visible")
    }
}
