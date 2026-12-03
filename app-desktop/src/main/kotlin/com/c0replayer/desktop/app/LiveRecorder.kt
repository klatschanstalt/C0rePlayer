package com.c0replayer.desktop.app

import com.c0replayer.desktop.mpv.MpvPlayer
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Aufnahme des laufenden (ungeschuetzten) Live-Streams ueber mpv `stream-record`. */
class LiveRecorder(private val graph: AppGraph) {
    private val dir = File(graph.dataDir, "recordings").apply { mkdirs() }
    private val _active = MutableStateFlow<File?>(null)
    val active: StateFlow<File?> = _active.asStateFlow()
    private val _startedAt = MutableStateFlow(0L)
    val startedAt: StateFlow<Long> = _startedAt.asStateFlow()
    private val _version = MutableStateFlow(0)
    /** Aendert sich bei Start/Stopp/Loeschen (fuer Listen-Aktualisierung). */
    val version: StateFlow<Int> = _version.asStateFlow()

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
        player.setProperty("stream-record", file.absolutePath)
        _startedAt.value = System.currentTimeMillis()
        _active.value = file
        bump()
        return file
    }

    fun stop(player: MpvPlayer?) {
        if (_active.value == null) return
        player?.setProperty("stream-record", "")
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
}
