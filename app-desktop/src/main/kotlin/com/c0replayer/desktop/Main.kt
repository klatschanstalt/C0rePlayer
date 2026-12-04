package com.c0replayer.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.c0replayer.core.data.R
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.app.DesktopSync
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.ui.AppState
import com.c0replayer.desktop.ui.AppUi
import com.c0replayer.desktop.ui.shell.DesktopTheme
import com.c0replayer.desktop.ui.PlaybackController
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.MiniPlayerWindow
import com.c0replayer.desktop.app.DesktopBackup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import kotlin.system.exitProcess

private fun loadAppIcon(): BitmapPainter? = AppState::class.java.getResourceAsStream("/c0replayer.png")
    ?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }

/** Version aus dem Installer-Manifest (jpackage), sonst Entwicklungsstand. */
private val appVersion: String = AppState::class.java.`package`?.implementationVersion ?: "dev"

fun main(args: Array<String>) {
    args.firstOrNull { it == "--self-test" || it.startsWith("--self-test=") }?.let { arg ->
        exitTest(SelfTest.run(arg.substringAfter('=', "").takeIf(String::isNotEmpty)?.let(::File)))
    }
    args.firstOrNull { it == "--e2e-test" || it.startsWith("--e2e-test=") }?.let { arg ->
        exitTest(EndToEndTest.run(arg.substringAfter('=', "").takeIf(String::isNotEmpty)?.let(::File)))
    }
    args.indexOf("--codec-matrix").takeIf { it >= 0 }?.let { i ->
        val dir = args.getOrNull(i + 1)?.let(::File)
        val out = args.getOrNull(i + 2)?.let(::File)
        if (dir == null || out == null) {
            System.err.println("usage: --codec-matrix <samplesDir> <out.json>")
            exitProcess(2)
        }
        exitTest(CodecMatrixTest.run(dir, out))
    }
    args.indexOf("--update-test").takeIf { it >= 0 }?.let { i ->
        val dir = args.getOrNull(i + 1)?.let(::File) ?: run {
            System.err.println("usage: --update-test <release-dir> [report]")
            exitProcess(2)
        }
        exitTest(UpdateEndToEndTest.run(dir, args.getOrNull(i + 2)?.let(::File), appVersion))
    }
    runApp()
}

/**
 * Beendet einen Testmodus sofort. Ein normales System.exit hing in CI gelegentlich nach „E2E OK“
 * in Shutdown-Hooks von AWT/JNA (nativer Kontext bereits freigegeben); Testmodi haben nichts zu sichern.
 */
private fun exitTest(code: Int): Nothing {
    // Flush in eigenem Thread mit Zeitlimit: Ein anderer Thread kann die PrintStream-Sperre halten.
    Thread { System.out.flush(); System.err.flush() }.apply { isDaemon = true; start() }.join(2_000)
    // Diagnose, falls selbst halt nicht zurückkehrt: Thread-Dump direkt auf den Dateideskriptor (ohne PrintStream-Sperre).
    Thread {
        Thread.sleep(10_000)
        runCatching {
            java.io.FileOutputStream(java.io.FileDescriptor.err).use { out ->
                val dump = buildString {
                    append("exitTest: halt hängt, Thread-Dump:\n")
                    Thread.getAllStackTraces().forEach { (t, st) ->
                        append("\"").append(t.name).append("\" ").append(t.state).append('\n')
                        st.take(25).forEach { append("    at ").append(it).append('\n') }
                    }
                }
                out.write(dump.toByteArray())
            }
        }
    }.apply { isDaemon = true; start() }
    Runtime.getRuntime().halt(code)
    throw IllegalStateException("unreachable")
}

private fun runApp() {
    // Lokales Absturzprotokoll (kein Upload): zuerst installieren, damit auch Fehler beim Start erfasst werden.
    com.c0replayer.desktop.app.DesktopCrashLog.installFor(com.c0replayer.desktop.app.AppDirs.data, appVersion)
    val graph = AppGraph()
    val sync = DesktopSync(
        graph.scope, graph.sources, graph.sync,
        interval = { graph.preferences.preferences.first().backgroundSync },
        wifiOnly = { runCatching { graph.preferences.preferences.first().syncWifiOnly }.getOrDefault(false) },
    ).apply { start() }
    val state = AppState(graph, sync, DesktopSettings(), PlaybackController(runCatching { LibMpv.load() }))
    val texts = Texts()
    state.reminders.start(graph.scope)
    val dataStrings = AndroidStrings(R.names, R.RESOURCE_DIR)
    // Wie auf Android: einen abgebrochenen Backup-Import beim Start zurückrollen.
    graph.scope.launch { runCatching { DesktopBackup.create(graph).recoverIfInterrupted() } }

    application {
        setSingletonImageLoaderFactory { context ->
            ImageLoader.Builder(context)
                .components { add(OkHttpNetworkFetcherFactory(callFactory = { graph.okHttp })) }
                .crossfade(true)
                .build()
        }
        val windowState = rememberWindowState(size = DpSize(1360.dp, 820.dp))
        val appIcon = remember { loadAppIcon() }
        val shutdown: () -> Unit = {
            state.recorder.stop(state.playbackController.player)
            state.playbackController.releaseBlocking()
            runCatching { state.cast.close() }
            state.reminders.close()
            graph.close()
            exitApplication()
        }
        Window(
            icon = appIcon,
            onCloseRequest = shutdown,
            title = texts.appTitle,
            state = windowState,
            onPreviewKeyEvent = { event ->
                if (state.playing != null) {
                    state.playbackController.handleKey(event, windowState) { state.closePlayer() }
                } else if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && state.detail != null) {
                    state.detail = null
                    true
                } else {
                    false
                }
            },
        ) {
            DesktopTheme(graph) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppUi(state, texts, dataStrings, windowState, appVersion, onExit = shutdown)
                }
            }
        }
        state.miniPlayer?.let { mini ->
            DesktopTheme(graph) {
                MiniPlayerWindow(
                    request = mini,
                    lib = state.playbackController.lib,
                    texts = texts,
                    onClose = { state.miniPlayer = null },
                    onExpand = { pos ->
                        state.miniPlayer = null
                        state.playing = mini.copy(startPositionMs = if (mini.isLive) 0 else pos)
                    },
                )
            }
        }
    }
}
