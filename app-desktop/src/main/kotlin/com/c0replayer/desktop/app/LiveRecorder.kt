package com.c0replayer.desktop.app

import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aufnahme des laufenden (ungeschuetzten) Live-Streams: mpv `stream-record`, bei RTSP/DASH ueber eine zweite
 * libmpv-Instanz im Copy-Modus (siehe [RecordingMethodPicker]).
 */
class LiveRecorder(private val graph: AppGraph) {
    private val dir = File(graph.dataDir, "recordings").apply { mkdirs() }
    private val _active = MutableStateFlow<File?>(null)
    val active: StateFlow<File?> = _active.asStateFlow()
    private val _startedAt = MutableStateFlow(0L)
    val startedAt: StateFlow<Long> = _startedAt.asStateFlow()
    private val _version = MutableStateFlow(0)
    /** Aendert sich bei Start/Stopp/Loeschen (fuer Listen-Aktualisierung). */
    val version: StateFlow<Int> = _version.asStateFlow()

    private var method = RecordingMethod.STREAM_RECORD
    private var copyJob: CopyJob? = null

    val isRecording: Boolean get() = _active.value != null

    fun start(player: MpvPlayer, channelName: String): File {
        stop(player)
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.ROOT).format(Date())
        val name = channelName.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').take(50).ifEmpty { "Aufnahme" }
        // Matroska nimmt jeden Codec auf (MPEG-TS lehnt z. B. rohes AAC ab und schreibt dann nichts).
        var file = File(dir, "${name}_$stamp.mkv")
        var n = 2
        while (file.exists()) file = File(dir, "${name}_${stamp}_${n++}.mkv")
        val url = player.getProperty("path")
        method = RecordingMethodPicker.forUrl(url)
        if (method == RecordingMethod.ENCODE_COPY && url != null) {
            val options = RecordingMethodPicker.encodeCopyOptions(
                file.absolutePath,
                player.getProperty("user-agent"),
                player.getProperty("referrer"),
                url,
            )
            copyJob = CopyJob(LibMpv.load(), url, options) {
                // Ende von selbst (Streamende/Fehler): Zustand zuruecksetzen.
                if (_active.value == file) {
                    _active.value = null
                    bump()
                }
            }.also { it.start() }
        } else {
            player.setProperty("stream-record", file.absolutePath)
        }
        _startedAt.value = System.currentTimeMillis()
        _active.value = file
        bump()
        return file
    }

    fun stop(player: MpvPlayer?) {
        if (_active.value == null) return
        if (method == RecordingMethod.ENCODE_COPY) {
            copyJob?.stopAndJoin()
            copyJob = null
        } else {
            player?.setProperty("stream-record", "")
        }
        _active.value = null
        bump()
    }

    /** Alle Aufnahmen, neueste zuerst. */
    fun list(): List<File> =
        dir.listFiles()?.filter { it.isFile && it.extension.lowercase() in setOf("mkv", "ts") }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun delete(file: File) {
        if (file == _active.value) return
        if (file.parentFile?.canonicalPath == dir.canonicalPath) file.delete()
        bump()
    }

    fun usedBytes(): Long = list().sumOf { it.length() }

    fun openFolder() {
        dir.mkdirs()
        runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir) }
    }

    private fun bump() {
        _version.value = _version.value + 1
    }

    /** Zweite libmpv-Instanz: liest die URL und schreibt Streams ohne Neukodierung in eine Matroska-Datei. */
    private class CopyJob(
        private val lib: LibMpv,
        private val url: String,
        private val options: List<Pair<String, String>>,
        private val onEnded: () -> Unit,
    ) {
        @Volatile private var stopRequested = false
        private val thread = Thread({ run() }, "c0re-record-copy").apply { isDaemon = true }

        fun start() = thread.start()

        fun stopAndJoin() {
            stopRequested = true
            thread.join(STOP_TIMEOUT_MS)
        }

        private fun run() {
            LibMpv.ensureCNumericLocale()
            val handle = lib.mpv_create() ?: return onEnded()
            try {
                options.forEach { (k, v) -> lib.mpv_set_option_string(handle, k, v) }
                if (lib.mpv_initialize(handle) < 0) return
                if (lib.mpv_command(handle, arrayOf("loadfile", url, null)) < 0) return
                var stopSent = false
                var stopDeadline = 0L
                while (true) {
                    val event = lib.mpv_wait_event(handle, 0.5)
                    val id = event?.getInt(0) ?: LibMpv.EVENT_NONE
                    if (id == LibMpv.EVENT_END_FILE || id == LibMpv.EVENT_SHUTDOWN) break
                    if (stopRequested) {
                        if (!stopSent) {
                            // "stop" beendet die Datei sauber, der Muxer schreibt den Abschluss.
                            lib.mpv_command(handle, arrayOf("stop", null))
                            stopSent = true
                            stopDeadline = System.currentTimeMillis() + STOP_TIMEOUT_MS
                        } else if (System.currentTimeMillis() > stopDeadline) break
                    }
                }
            } finally {
                lib.mpv_terminate_destroy(handle)
                if (!stopRequested) onEnded()
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 8_000L
        }
    }
}
