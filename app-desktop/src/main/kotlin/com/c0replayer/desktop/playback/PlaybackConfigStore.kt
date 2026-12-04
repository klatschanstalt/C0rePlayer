package com.c0replayer.desktop.playback

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Merkt pro Stream die zuletzt erfolgreiche hwdec-Konfiguration. Schlüssel ist der SHA-256-Hash der URL
 * (nie die URL selbst); LRU mit höchstens [maxEntries] Einträgen; Datei: eine Zeile `hash=hwdec`, älteste zuerst.
 */
class PlaybackConfigStore(private val file: File, private val maxEntries: Int = MAX_ENTRIES) {
    private val entries = LinkedHashMap<String, String>(16, 0.75f, true)

    init {
        runCatching {
            if (file.isFile) {
                file.readLines(StandardCharsets.UTF_8).forEach { line ->
                    val i = line.indexOf('=')
                    if (i > 0 && i < line.length - 1) entries[line.substring(0, i)] = line.substring(i + 1)
                }
                trim()
            }
        }
    }

    @Synchronized
    fun get(url: String): String? = entries[hash(url)]

    @Synchronized
    fun put(url: String, hwdec: String) {
        if (hwdec.isBlank() || hwdec.any { it == '\n' || it == '\r' }) return
        entries[hash(url)] = hwdec
        trim()
        persist()
    }

    @Synchronized
    fun size(): Int = entries.size

    private fun trim() {
        while (entries.size > maxEntries) {
            val eldest = entries.keys.first()
            entries.remove(eldest)
        }
    }

    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeText(entries.entries.joinToString("\n") { "${it.key}=${it.value}" }, StandardCharsets.UTF_8)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        const val MAX_ENTRIES = 500

        fun hash(url: String): String =
            MessageDigest.getInstance("SHA-256").digest(url.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
