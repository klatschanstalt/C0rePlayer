package com.c0replayer.core.data.sync

import java.io.InputStream

/**
 * Öffnet lokale Playlists/EPG-Dateien, die keine HTTP-URL sind (Android: `content://`-URIs aus dem
 * Dateiauswahldialog, Desktop: Dateipfade/`file:`-URIs). `null`, wenn die Quelle nicht lesbar ist.
 */
fun interface LocalContentOpener {
    fun open(url: String): InputStream?
}
