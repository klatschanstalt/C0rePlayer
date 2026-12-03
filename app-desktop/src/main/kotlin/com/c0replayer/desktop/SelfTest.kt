package com.c0replayer.desktop

import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.RenderMode
import java.io.File

/**
 * Headless-Selbsttest für CI und Support (`C0rePlayer.exe --self-test=<report>`): lädt die gebündelte libmpv,
 * spielt eine von libavfilter erzeugte Testquelle ohne Audiogerät ab und prüft, dass die Software-Render-API
 * Frames liefert. Ergebnis als Exitcode (0 = ok) und Textbericht.
 */
object SelfTest {
    private const val TEST_SOURCE = "av://lavfi:testsrc2=size=640x360:rate=30:duration=30"
    private const val REQUIRED_FRAMES = 30L
    private const val TIMEOUT_MS = 30_000L

    fun run(reportFile: File?): Int {
        val report = StringBuilder()
        fun log(line: String) {
            report.appendLine(line)
            println(line)
        }
        val ok = try {
            val lib = LibMpv.load()
            log("libmpv client API: ${lib.mpv_client_api_version().toLong() ushr 16}.${lib.mpv_client_api_version().toLong() and 0xFFFF}")
            MpvPlayer(lib, RenderMode.Software, audioOutput = "null").use { player ->
                val renderer = checkNotNull(player.softwareRenderer)
                renderer.setSurfaceSize(640, 360)
                player.load(TEST_SOURCE)
                val deadline = System.currentTimeMillis() + TIMEOUT_MS
                while (renderer.frameNumber < REQUIRED_FRAMES && System.currentTimeMillis() < deadline) {
                    renderer.onFrameDrawn()
                    Thread.sleep(10)
                }
                val state = player.state.value
                log("frames rendered: ${renderer.frameNumber} (shown/dropped ${renderer.stats})")
                log("video: ${state.videoSize ?: "-"}, hwdec: ${state.hwdec ?: "-"}, error: ${state.error ?: "-"}")
                renderer.frameNumber >= REQUIRED_FRAMES
            }
        } catch (t: Throwable) {
            log("self-test failed: ${t::class.simpleName}: ${t.message}")
            false
        }
        log(if (ok) "SELF-TEST OK" else "SELF-TEST FAILED")
        reportFile?.let { runCatching { it.writeText(report.toString()) } }
        return if (ok) 0 else 1
    }
}
