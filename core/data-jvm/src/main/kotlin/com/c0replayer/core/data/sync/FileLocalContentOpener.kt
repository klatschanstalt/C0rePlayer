package com.c0replayer.core.data.sync

import java.io.File
import java.io.InputStream
import java.net.URI

/** Desktop: lokale Playlists/EPG als Dateipfad (`C:\…\liste.m3u`) oder `file:`-URI. */
object FileLocalContentOpener : LocalContentOpener {
    override fun open(url: String): InputStream? = runCatching {
        val file = if (url.startsWith("file:", ignoreCase = true)) File(URI(url)) else File(url)
        file.takeIf { it.isFile }?.inputStream()
    }.getOrNull()
}
