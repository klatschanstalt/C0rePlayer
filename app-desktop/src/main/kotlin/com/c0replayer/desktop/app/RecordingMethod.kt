package com.c0replayer.desktop.app

import java.util.Locale

/** Wie ein laufender Stream aufgenommen wird. */
enum class RecordingMethod {
    /** mpv `stream-record`: schreibt die Bytes des laufenden Streams mit (HTTP, HLS, UDP/RTP, Dateien). */
    STREAM_RECORD,

    /** Zweite libmpv-Instanz im Encoding-Modus mit `ovc=copy`/`oac=copy` (RTSP, DASH: Daten laufen intern durch FFmpeg). */
    ENCODE_COPY,
}

/**
 * Reine Entscheidungslogik für die Aufnahme. `stream-record` zeichnet nur auf, was durch mpvs eigene Stream-Schicht
 * läuft; RTSP und DASH liest der FFmpeg-Demuxer selbst, dort bliebe die Datei leer. Dafür wird ohne Neukodierung
 * (`copy`) in Matroska remuxt. Geschützte (DRM-)Streams kann FFmpeg ohnehin nicht entschlüsseln; es gibt keine Umgehung.
 */
object RecordingMethodPicker {
    fun forUrl(url: String?): RecordingMethod {
        val u = url?.trim().orEmpty()
        val scheme = u.substringBefore("://", "").lowercase(Locale.ROOT)
        val path = u.substringAfter("://", "").substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return when {
            scheme == "rtsp" || scheme == "rtsps" -> RecordingMethod.ENCODE_COPY
            (scheme == "http" || scheme == "https") && path.endsWith(".mpd") -> RecordingMethod.ENCODE_COPY
            else -> RecordingMethod.STREAM_RECORD
        }
    }

    /** mpv-Optionen der Copy-Aufnahme (vor `mpv_initialize`). Leere Header werden weggelassen. */
    fun encodeCopyOptions(outputPath: String, userAgent: String?, referrer: String?, url: String): List<Pair<String, String>> = buildList {
        add("terminal" to "no")
        add("config" to "no")
        add("o" to outputPath)
        add("of" to "matroska") // nimmt jeden Codec auf (MPEG-TS lehnt z. B. rohes AAC ab)
        add("ovc" to "copy")
        add("oac" to "copy")
        add("ocopyts" to "yes")
        if (!userAgent.isNullOrBlank()) add("user-agent" to userAgent)
        if (!referrer.isNullOrBlank()) add("referrer" to referrer)
        // TCP-Interleaving: RTP über UDP verliert hinter NAT/Firewalls Pakete oder kommt gar nicht an.
        if (url.trim().lowercase(Locale.ROOT).startsWith("rtsp")) add("rtsp-transport" to "tcp")
    }
}
