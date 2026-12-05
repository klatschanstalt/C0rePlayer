package com.c0replayer.desktop

import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.Playback
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlayerState
import com.c0replayer.desktop.mpv.RenderMode
import com.sun.jna.Native
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.Color
import java.awt.Frame
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import javax.swing.SwingUtilities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * End-to-End-Test der Windows-App auf echter Windows-Umgebung (`C0rePlayer.exe --e2e-test=<report>`):
 * 1. erzeugt mit libmpv ein echtes Video mit Ton (MPEG-4/AAC in Matroska, 1280×720, 20 s),
 * 2. bietet es über einen lokalen HTTP-Server mit Range-Unterstützung samt M3U-Playlist an,
 * 3. gleicht die Playlist über die gemeinsame Sync-Pipeline ab, löst den Film wie die App auf und
 * 4. spielt ihn in beiden Video-Ausgaben ab (Software-Render-API und natives GPU-Fenster) – mit Fortsetzen,
 *    Spulen und Prüfung von Auflösung, Laufzeit, Ton- und Bildspur.
 * Keine externen Netzwerkziele; alles läuft auf 127.0.0.1.
 */
object EndToEndTest {
    private const val WIDTH = 1280
    private const val HEIGHT = 720
    private const val DURATION_SEC = 20

    fun run(reportFile: File?): Int {
        if (System.getProperty("c0re.mpvLog") == null) System.setProperty("c0re.mpvLog", "warn")
        val report = StringBuilder()
        fun log(line: String) {
            report.appendLine(line)
            println(line)
            System.out.flush()
            // Laufend schreiben: bei einem nativen Absturz bleibt ein Teilbericht erhalten.
            reportFile?.let { runCatching { it.writeText(report.toString()) } }
        }
        val work = Files.createTempDirectory("c0re-e2e").toFile()
        var server: HttpServer? = null
        val ok = try {
            val lib = LibMpv.load()
            val media = File(work, "testfilm.mkv")
            encodeTestVideo(lib, media)
            check(media.length() > 100_000) { "encoded file too small: ${media.length()}" }
            log("encoded: ${media.name} ${media.length()} bytes")

            server = serve(media)
            val base = "http://127.0.0.1:${server.address.port}"
            log("http server: $base")

            val graph = AppGraph(File(work, "data"))
            try {
                val movie = runBlocking {
                    val id = graph.sourceSecrets.add(SourceConfig(name = "E2E", type = SourceType.M3U, url = "$base/list.m3u"))
                    check(graph.sync.sync(id)) { "sync failed: ${graph.sync.status.value}" }
                    graph.vod.recentlyAdded(ContentKind.MOVIE, 10).first().single()
                }
                log("synced movie: ${movie.title}")
                val request = runBlocking { Playback(graph).forMovie(movie, resume = false) } ?: error("playback not resolvable")
                log("resolved: ${request.url}")

                val software = play(lib, RenderMode.Software, null, request.url, ::log)
                val native = playNative(lib, request.url, ::log)
                val download = download(graph, request, movie.sourceId, media, ::log)
                val hlsRequest = request.copy(
                    url = "$base/hls.m3u8",
                    progress = request.progress?.copy(contentKey = "e2e-hls", persistentUrl = "$base/hls.m3u8"),
                )
                log("[HLS-Download] start")
                val hlsDownload = download(graph, hlsRequest, movie.sourceId, media, ::log)
                log("[Aufnahme] start")
                val recording = record(lib, graph, "$base/live", ::log)
                val multi = multiView(lib, request.url, ::log)
                val mini = miniPlayer(lib, request, ::log)
                software && native && download && hlsDownload && recording && multi && mini
            } finally {
                graph.close()
            }
        } catch (t: Throwable) {
            log("e2e failed: ${t::class.simpleName}: ${t.message}")
            false
        } finally {
            server?.stop(0)
            work.deleteRecursively()
        }
        log(if (ok) "E2E OK" else "E2E FAILED")
        reportFile?.let { runCatching { it.writeText(report.toString()) } }
        return if (ok) 0 else 1
    }

    /** libmpv im Encoding-Modus: lavfi-Testbild + Sinuston → Matroska (Encoder aus FFmpeg, immer vorhanden). */
    private fun encodeTestVideo(lib: LibMpv, out: File) {
        LibMpv.ensureCNumericLocale()
        val h = lib.mpv_create() ?: error("mpv_create failed")
        try {
            listOf(
                "terminal" to "no", "config" to "no",
                "o" to out.absolutePath, "of" to "matroska",
                "ovc" to "mpeg4", "ovcopts" to "b=3000000",
                "oac" to "aac",
            ).forEach { (k, v) -> lib.mpv_set_option_string(h, k, v) }
            check(lib.mpv_initialize(h) >= 0) { "encoder init failed" }
            // Bild und Ton aus einem lavfi-Graphen (out0/out1) – funktioniert mit allen mpv-Versionen (0.34+).
            val src = "av://lavfi:testsrc2=size=${WIDTH}x$HEIGHT:rate=30:duration=$DURATION_SEC[out0];" +
                "sine=frequency=440:duration=$DURATION_SEC[out1]"
            check(lib.mpv_command(h, arrayOf("loadfile", src, null)) >= 0) { "encoder loadfile failed" }
            val deadline = System.currentTimeMillis() + 120_000
            while (System.currentTimeMillis() < deadline) {
                val event = lib.mpv_wait_event(h, 1.0) ?: continue
                if (event.getInt(0) == LibMpv.EVENT_END_FILE) return
            }
            error("encoding timed out")
        } finally {
            lib.mpv_terminate_destroy(h)
        }
    }

    /** Spielt [url] ab, setzt bei 5 s fort, spult +5 s und prüft Spuren/Auflösung/Laufzeit. */
    private fun play(lib: LibMpv, mode: RenderMode, windowId: Long?, url: String, log: (String) -> Unit): Boolean {
        MpvPlayer(lib, mode, windowId, audioOutput = "null").use { player ->
            player.softwareRenderer?.setSurfaceSize(WIDTH / 2, HEIGHT / 2)
            // Simuliert die Oberfläche: zeichnet wie Compose mit ~60 Hz ab und quittiert jedes Frame.
            val ui = player.softwareRenderer?.let { renderer ->
                Thread {
                    while (!Thread.currentThread().isInterrupted) {
                        renderer.onFrameDrawn()
                        try { Thread.sleep(16) } catch (_: InterruptedException) { break }
                    }
                }.apply { isDaemon = true; start() }
            }
            player.load(url, userAgent = null, referrer = null, startSec = 5.0)
            // Natives Fenster auf CI-Runnern ohne GPU: d3d11 über WARP übersetzt die libplacebo-Shader beim ersten
            // Start ~10 s lang (HLSL→DXBC), solange steht die Ausgabe – daher großzügigere Zeitlimits.
            val coldStart = mode == RenderMode.Native
            val started = waitFor(player, if (coldStart) 60_000 else 20_000) { it.loaded && it.positionSec >= 5.0 && it.videoSize != null }
            drain(player)
            val afterStart = player.state.value
            val framesBefore = player.softwareRenderer?.frameNumber ?: 0
            Thread.sleep(3_000)
            val shownFps = ((player.softwareRenderer?.frameNumber ?: 0) - framesBefore) / 3.0
            drain(player)
            val playing = player.state.value
            player.seekRelative(5)
            val seeked = waitFor(player, if (coldStart) 30_000 else 10_000) { it.positionSec >= playing.positionSec + 4.0 }
            drain(player)
            val final = player.state.value
            val frames = player.softwareRenderer?.frameNumber
            ui?.interrupt()
            log(
                "[$mode] start=${"%.1f".format(afterStart.positionSec)}s playing=${"%.1f".format(playing.positionSec)}s " +
                    "seeked=${"%.1f".format(final.positionSec)}s duration=${"%.1f".format(final.durationSec)}s " +
                    "video=${final.videoSize} audio=${final.audioTrack} fps=${final.fps} hwdec=${final.hwdec} " +
                    "shownFps=${"%.1f".format(shownFps)} frames=${frames ?: "-"} (${player.softwareRenderer?.stats ?: "-"}) dropped=${final.droppedFrames} error=${final.error ?: "-"}",
            )
            val checks = mapOf(
                "resumed at 5 s" to started,
                "advancing" to (playing.positionSec > afterStart.positionSec + 0.5),
                "seek +5 s" to seeked,
                "resolution ${WIDTH}×$HEIGHT" to (final.videoSize == "${WIDTH}×$HEIGHT"),
                "duration ≈ $DURATION_SEC s" to (final.durationSec in (DURATION_SEC - 1.0)..(DURATION_SEC + 1.0)),
                "audio track" to (final.audioTrack != null && final.audioTrack != "no"),
                // Software-Ausgabe ist der Kompatibilitätsmodus (CI-Runner ohne GPU, 2 vCPU): flüssig ab ~20 fps.
                "software output ≥ 20 fps" to (frames == null || shownFps >= 20.0),
                "few dropped frames" to (final.droppedFrames < 30),
            )
            checks.forEach { (name, passed) -> log("[$mode]   ${if (passed) "ok  " else "FAIL"} $name") }
            if (!checks.values.all { it }) player.recentLog().forEach { log("[$mode]   mpv $it") }
            return checks.values.all { it }
        }
    }

    /** Natives GPU-Fenster (wie in der App über `wid`), echtes AWT-Fenster auf dem Desktop. */
    private fun playNative(lib: LibMpv, url: String, log: (String) -> Unit): Boolean {
        var frame: Frame? = null
        val canvas = Canvas().apply { background = Color.BLACK }
        SwingUtilities.invokeAndWait {
            frame = Frame("C0rePlayer E2E").apply {
                layout = BorderLayout()
                add(canvas, BorderLayout.CENTER)
                setSize(WIDTH / 2, HEIGHT / 2)
                isVisible = true
            }
        }
        return try {
            val deadline = System.currentTimeMillis() + 5_000
            while (!canvas.isDisplayable && System.currentTimeMillis() < deadline) Thread.sleep(50)
            play(lib, RenderMode.Native, Native.getComponentID(canvas), url, log)
        } finally {
            SwingUtilities.invokeAndWait { frame?.dispose() }
        }
    }

    /** Download-Manager lädt den Film vollständig (Byte-Vergleich mit dem Original). */
    private fun download(graph: AppGraph, request: com.c0replayer.desktop.ui.PlaybackRequest, sourceId: Long, original: File, log: (String) -> Unit): Boolean {
        val downloads = com.c0replayer.desktop.app.DownloadManager(graph)
        val id = downloads.start(request, sourceId, "Film") ?: run { log("[Download] FAIL start"); return false }
        val deadline = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < deadline) {
            val item = downloads.items.value.firstOrNull { it.id == id }
            if (item?.state == com.c0replayer.core.model.DownloadState.COMPLETED || item?.state == com.c0replayer.core.model.DownloadState.FAILED) break
            Thread.sleep(200)
        }
        val file = request.progress?.let { downloads.localFileFor(it.contentKey) }
        val ok = file != null && file.length() == original.length() && file.readBytes().contentEquals(original.readBytes())
        log("[Download] ${if (ok) "ok  " else "FAIL"} ${file?.length() ?: 0} / ${original.length()} bytes")
        return ok
    }

    /** Aufnahme (mpv stream-record) eines laufenden Streams: Datei entsteht und wächst. */
    private fun record(lib: LibMpv, graph: AppGraph, url: String, log: (String) -> Unit): Boolean {
        val recorder = com.c0replayer.desktop.app.LiveRecorder(graph)
        MpvPlayer(lib, RenderMode.Software, null, audioOutput = "null").use { player ->
            player.softwareRenderer?.setSurfaceSize(640, 360)
            player.load(url)
            waitFor(player, 15_000) { it.loaded && it.positionSec > 0.5 }
            var printed = 0
            fun flushLog() {
                // Neue mpv-Logzeilen seit dem letzten Aufruf (Diagnose bei Fehlern in der Aufnahme).
                val lines = player.recentLog()
                lines.takeLast((lines.size - printed).coerceAtLeast(0)).forEach { log("[Aufnahme] mpv $it") }
                printed = lines.size
            }
            flushLog()
            log("[Aufnahme] setting stream-record")
            val file = recorder.start(player, "E2E Sender")
            repeat(40) { player.softwareRenderer?.onFrameDrawn(); Thread.sleep(100); flushLog() }
            log("[Aufnahme] stream-record=${player.getProperty("stream-record")} exists=${file.exists()} size=${file.length()} error=${player.state.value.error ?: "-"} pos=${"%.1f".format(player.state.value.positionSec)}")
            recorder.stop(player)
            // stream-record wird asynchron geschlossen; kurz warten, bis die Datei fertig geschrieben ist.
            val until = System.currentTimeMillis() + 5_000
            while (file.length() == 0L && System.currentTimeMillis() < until) Thread.sleep(100)
            Thread.sleep(300)
            val ok = file.isFile && file.length() > 100_000
            log("[Aufnahme] ${if (ok) "ok  " else "FAIL"} ${file.name} ${file.length()} bytes")
            return ok
        }
    }

    /** Multi-View: zwei Player gleichzeitig, beide liefern flüssig Bilder. */
    private fun multiView(lib: LibMpv, url: String, log: (String) -> Unit): Boolean {
        val players = List(2) { MpvPlayer(lib, RenderMode.Software, null, audioOutput = "null") }
        try {
            players.forEachIndexed { i, p ->
                p.softwareRenderer?.setSurfaceSize(640, 360)
                if (i > 0) p.setProperty("mute", "yes")
                p.load(url)
            }
            players.forEach { p -> waitFor(p, 15_000) { it.loaded } }
            val before = players.map { it.softwareRenderer?.frameNumber ?: 0 }
            repeat(200) { players.forEach { p -> p.softwareRenderer?.onFrameDrawn() }; Thread.sleep(15) }
            val fps = players.mapIndexed { i, p -> ((p.softwareRenderer?.frameNumber ?: 0) - before[i]) / 3.0 }
            val ok = fps.all { it >= 15.0 }
            log("[Multi-View] ${if (ok) "ok  " else "FAIL"} fps je Kachel: ${fps.joinToString { "%.1f".format(it) }}")
            return ok
        } finally {
            players.forEach { it.close() }
        }
    }

    /** Echtes Miniplayer-Fenster (Compose, immer im Vordergrund): sichtbar, Wiedergabe läuft, UI zeichnet Frames. */
    private fun miniPlayer(lib: LibMpv, request: com.c0replayer.desktop.ui.PlaybackRequest, log: (String) -> Unit): Boolean {
        val open = androidx.compose.runtime.mutableStateOf(true)
        val ui = Thread {
            androidx.compose.ui.window.application(exitProcessOnExit = false) {
                if (open.value) {
                    com.c0replayer.core.designsystem.theme.C0reTheme(themeMode = com.c0replayer.core.designsystem.theme.C0reThemeMode.DARK) {
                        com.c0replayer.desktop.ui.MiniPlayerWindow(
                            request = request, lib = Result.success(lib), texts = com.c0replayer.desktop.ui.Texts(),
                            onClose = { open.value = false }, onExpand = {},
                        )
                    }
                }
            }
        }.apply { isDaemon = true; start() }
        try {
            var window: java.awt.Window? = null
            val deadline = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < deadline && (window == null || com.c0replayer.desktop.ui.MiniPlayerProbe.player?.state?.value?.loaded != true)) {
                window = java.awt.Window.getWindows().firstOrNull { it.isShowing && it.isAlwaysOnTop }
                Thread.sleep(100)
            }
            val player = com.c0replayer.desktop.ui.MiniPlayerProbe.player
            val pos0 = player?.state?.value?.positionSec ?: 0.0
            val frames0 = player?.softwareRenderer?.frameNumber ?: 0
            Thread.sleep(3_000)
            val pos1 = player?.state?.value?.positionSec ?: 0.0
            val frames1 = player?.softwareRenderer?.frameNumber ?: 0
            val size = window?.let { "${it.width}×${it.height}" } ?: "-"
            val checks = mapOf(
                "window visible + always on top" to (window != null),
                "playback advancing" to (pos1 > pos0 + 1.0),
                "UI draws frames (≥ 30 in 3 s)" to (frames1 - frames0 >= 30),
            )
            log("[Miniplayer] window=$size pos ${"%.1f".format(pos0)}→${"%.1f".format(pos1)} frames ${frames1 - frames0}")
            checks.forEach { (name, ok) -> log("[Miniplayer]   ${if (ok) "ok  " else "FAIL"} $name") }
            return checks.values.all { it }
        } finally {
            open.value = false
            ui.join(5_000)
        }
    }

    private fun waitFor(player: MpvPlayer, timeoutMs: Long, condition: (PlayerState) -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            player.softwareRenderer?.onFrameDrawn()
            if (condition(player.state.value)) return true
            Thread.sleep(50)
        }
        return false
    }

    /** Hält die Software-Ausgabe im Fluss (ohne UI zeichnet niemand die Frames ab). */
    private fun drain(player: MpvPlayer) {
        repeat(10) {
            player.softwareRenderer?.onFrameDrawn()
            Thread.sleep(30)
        }
    }

    /** HTTP-Server auf 127.0.0.1: `/list.m3u` und die Mediendatei mit Range-Anfragen (Spulen über HTTP). */
    private fun serve(media: File): HttpServer {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/list.m3u") { ex ->
            val body = "#EXTM3U\n#EXTINF:-1 group-title=\"Filme\",C0re Testfilm (2026)\n" +
                "http://127.0.0.1:${server.address.port}/${media.name}\n"
            respond(ex, 200, body.toByteArray(), "audio/x-mpegurl")
        }
        server.createContext("/${media.name}") { ex -> serveRange(ex, media) }
        // HLS-VOD-Simulation: drei BYTERANGE-Segmente der Mediendatei (Verkettung ergibt exakt die Datei).
        server.createContext("/hls.m3u8") { ex ->
            val total = media.length()
            val part = total / 3
            val lens = listOf(part, part, total - 2 * part)
            val body = buildString {
                append("#EXTM3U\n#EXT-X-VERSION:4\n#EXT-X-TARGETDURATION:10\n#EXT-X-MEDIA-SEQUENCE:0\n")
                var off = 0L
                for (len in lens) {
                    append("#EXTINF:7.0,\n#EXT-X-BYTERANGE:$len@$off\n${media.name}\n")
                    off += len
                }
                append("#EXT-X-ENDLIST\n")
            }
            respond(ex, 200, body.toByteArray(), "application/vnd.apple.mpegurl")
        }
        // Live-Sender-Simulation: liefert fortlaufend in etwa Echtzeit-Bitrate (wie ein IPTV-Stream), ohne Range.
        server.createContext("/live") { ex -> serveLive(ex, media) }
        server.executor = java.util.concurrent.Executors.newFixedThreadPool(4)
        server.start()
        return server
    }

    private fun serveRange(ex: HttpExchange, file: File) {
        val length = file.length()
        val range = ex.requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.split("-")
        val start = range?.getOrNull(0)?.toLongOrNull() ?: 0L
        val end = range?.getOrNull(1)?.toLongOrNull()?.coerceAtMost(length - 1) ?: (length - 1)
        ex.responseHeaders.add("Accept-Ranges", "bytes")
        ex.responseHeaders.add("Content-Type", "video/x-matroska")
        if (range != null) ex.responseHeaders.add("Content-Range", "bytes $start-$end/$length")
        val count = end - start + 1
        try {
            ex.sendResponseHeaders(if (range != null) 206 else 200, count)
            if (ex.requestMethod != "HEAD") {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(start)
                    val buf = ByteArray(64 * 1024)
                    var left = count
                    ex.responseBody.use { out ->
                        while (left > 0) {
                            val n = raf.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (n < 0) break
                            out.write(buf, 0, n)
                            left -= n
                        }
                    }
                }
            }
        } catch (_: java.io.IOException) {
            // Player hat die Verbindung beim Spulen geschlossen – normal.
        } finally {
            ex.close()
        }
    }

    private fun serveLive(ex: HttpExchange, file: File) {
        val bytesPerSecond = (file.length() / DURATION_SEC).coerceAtLeast(64 * 1024)
        ex.responseHeaders.add("Content-Type", "video/x-matroska")
        try {
            ex.sendResponseHeaders(200, 0)
            ex.responseBody.use { out ->
                file.inputStream().use { input ->
                    val chunk = ByteArray((bytesPerSecond / 10).toInt())
                    while (true) {
                        val n = input.read(chunk)
                        if (n < 0) break
                        out.write(chunk, 0, n)
                        out.flush()
                        Thread.sleep(100)
                    }
                }
            }
        } catch (_: java.io.IOException) {
            // Player hat die Verbindung geschlossen.
        } finally {
            ex.close()
        }
    }

    private fun respond(ex: HttpExchange, code: Int, body: ByteArray, type: String) {
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(code, body.size.toLong())
        ex.responseBody.use { it.write(body) }
    }
}
