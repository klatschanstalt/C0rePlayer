package com.c0replayer.desktop

import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.RenderMode
import java.io.File

/** Eintrag aus `manifest.tsv` (id, Kategorie, Codec, Container, Datei, Beschreibung); Datei `-` = nicht erzeugt. */
data class CodecSample(
    val id: String,
    val category: String,
    val codec: String,
    val container: String,
    val file: String?,
    val description: String,
)

/** Ergebnis je Probe: [status] ist `pass`, `fail` oder `skipped`. */
data class CodecResult(
    val id: String,
    val category: String,
    val codec: String,
    val container: String,
    val status: String,
    val detail: String,
)

/**
 * Codec-/Container-Testmatrix (`c0replayer --codec-matrix <samplesDir> <out.json>`): spielt jede Probe aus
 * `scripts/make-codec-samples.sh` mit libmpv ab (Software-Ausgabe, kein Ton) und schreibt das Ergebnis als JSON.
 * Reine Information: einzelne Fehlschlaege machen den Lauf nicht rot, nur Absturz oder fehlendes JSON.
 */
object CodecMatrixTest {
    private const val TIMEOUT_MS = 15_000L

    fun parseManifest(text: String): List<CodecSample> = text.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 5) return@mapNotNull null
            CodecSample(p[0], p[1], p[2], p[3], p[4].takeIf { it.isNotBlank() && it != "-" }, p.getOrElse(5) { "" })
        }.toList()

    fun jsonEscape(text: String): String = buildString {
        for (c in text) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }

    fun toJson(
        platform: String,
        os: String,
        arch: String,
        mpvVersion: String,
        ffmpegVersion: String,
        results: List<CodecResult>,
    ): String = buildString {
        fun s(v: String) = "\"${jsonEscape(v)}\""
        append("{\"platform\":").append(s(platform))
        append(",\"os\":").append(s(os))
        append(",\"arch\":").append(s(arch))
        append(",\"mpvVersion\":").append(s(mpvVersion))
        append(",\"ffmpegVersion\":").append(s(ffmpegVersion))
        append(",\"results\":[")
        results.forEachIndexed { i, r ->
            if (i > 0) append(',')
            append("{\"id\":").append(s(r.id))
            append(",\"category\":").append(s(r.category))
            append(",\"codec\":").append(s(r.codec))
            append(",\"container\":").append(s(r.container))
            append(",\"status\":").append(s(r.status))
            append(",\"detail\":").append(s(r.detail)).append('}')
        }
        append("]}\n")
    }

    fun run(samplesDir: File, outJson: File): Int {
        if (System.getProperty("c0re.mpvLog") == null) System.setProperty("c0re.mpvLog", "warn")
        val manifest = File(samplesDir, "manifest.tsv")
        if (!manifest.isFile) {
            System.err.println("codec matrix: manifest.tsv missing in $samplesDir")
            return 2
        }
        val samples = parseManifest(manifest.readText())
        val lib = try {
            LibMpv.load()
        } catch (t: Throwable) {
            System.err.println("codec matrix: libmpv not loadable: ${MpvPlayer.sanitize(t.message)}")
            return 2
        }
        var mpvVersion = "unknown"
        var ffmpegVersion = "unknown"
        val results = ArrayList<CodecResult>()
        for (sample in samples) {
            val file = sample.file?.let { File(samplesDir, it) }
            if (file == null || !file.isFile) {
                results += CodecResult(sample.id, sample.category, sample.codec, sample.container, "skipped", sample.description)
                continue
            }
            val outcome = try {
                probe(lib, sample, file) { mpv, ff -> mpvVersion = mpv ?: mpvVersion; ffmpegVersion = ff ?: ffmpegVersion }
            } catch (t: Throwable) {
                "fail" to MpvPlayer.sanitize("${t::class.simpleName}: ${t.message}")
            }
            println("[codec-matrix] ${sample.id}: ${outcome.first} ${outcome.second}")
            System.out.flush()
            results += CodecResult(sample.id, sample.category, sample.codec, sample.container, outcome.first, outcome.second)
        }
        val os = System.getProperty("os.name").orEmpty()
        val platform = when {
            os.startsWith("Windows", ignoreCase = true) -> "windows"
            os.startsWith("Linux", ignoreCase = true) -> "linux"
            else -> os.lowercase()
        }
        outJson.absoluteFile.parentFile?.mkdirs()
        outJson.writeText(toJson(platform, os, System.getProperty("os.arch").orEmpty(), mpvVersion, ffmpegVersion, results))
        val pass = results.count { it.status == "pass" }
        println("[codec-matrix] done: $pass pass, ${results.count { it.status == "fail" }} fail, ${results.count { it.status == "skipped" }} skipped")
        return 0
    }

    private fun probe(lib: LibMpv, sample: CodecSample, file: File, versions: (String?, String?) -> Unit): Pair<String, String> {
        MpvPlayer(lib, RenderMode.Software, null, audioOutput = "null").use { player ->
            player.softwareRenderer?.setSurfaceSize(160, 120)
            player.load(file.absolutePath)
            var maxPos = 0.0
            var maxDur = 0.0
            var size: String? = null
            var error: String? = null
            var loaded = false
            var eof = false
            var videoCodec: String? = null
            var audioCodec: String? = null
            var hwdec: String? = null
            var hasSub = false
            var versionsRead = false
            val deadline = System.currentTimeMillis() + TIMEOUT_MS
            while (System.currentTimeMillis() < deadline) {
                player.softwareRenderer?.onFrameDrawn()
                val st = player.state.value
                loaded = loaded || st.loaded
                eof = eof || st.eof
                maxPos = maxOf(maxPos, st.positionSec)
                maxDur = maxOf(maxDur, st.durationSec)
                st.videoSize?.let { size = it }
                if (st.error != null) { error = st.error; break }
                if (loaded) {
                    if (!versionsRead) {
                        versionsRead = true
                        versions(player.getProperty("mpv-version"), player.getProperty("ffmpeg-version"))
                    }
                    if (videoCodec == null) videoCodec = player.getProperty("current-tracks/video/codec")
                    if (audioCodec == null) audioCodec = player.getProperty("current-tracks/audio/codec")
                    if (hwdec == null || hwdec == "no") hwdec = player.getProperty("hwdec-current")
                    if (!hasSub) hasSub = hasSubtitleTrack(player)
                    val done = when (sample.category) {
                        "audio" -> audioCodec != null && maxPos > 0.3
                        "subtitle" -> hasSub && size != null && maxPos > 0.3
                        else -> size != null && maxPos > 0.3 && (sample.category != "container" || audioCodec != null)
                    }
                    if (done || eof) break
                }
                Thread.sleep(50)
            }
            val info = "video=${videoCodec ?: "-"} audio=${audioCodec ?: "-"} size=${size ?: "-"} " +
                "dur=${"%.1f".format(java.util.Locale.ROOT, maxDur)}s pos=${"%.1f".format(java.util.Locale.ROOT, maxPos)}s hwdec=${hwdec ?: "-"}"
            val problems = ArrayList<String>()
            if (error != null) problems += "error: ${MpvPlayer.sanitize(error)}"
            else {
                if (!loaded) problems += "not loaded"
                if (maxDur <= 0.0) problems += "duration 0"
                when (sample.category) {
                    "audio" -> if (audioCodec == null) problems += "no audio codec"
                    "subtitle" -> if (!hasSub) problems += "no subtitle track"
                }
                if (sample.category != "audio") {
                    if (size == null) problems += "no video size"
                }
                if (maxPos <= 0.0 && !eof) problems += "position not advancing"
            }
            return if (problems.isEmpty()) "pass" to info else "fail" to "${problems.joinToString("; ")} | $info"
        }
    }

    private fun hasSubtitleTrack(player: MpvPlayer): Boolean {
        val count = player.getProperty("track-list/count")?.toIntOrNull() ?: return false
        return (0 until count).any { player.getProperty("track-list/$it/type") == "sub" }
    }
}
