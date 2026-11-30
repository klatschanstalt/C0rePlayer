package com.c0replayer.core.parsers.m3u

/** Zaehler fuer beim Parsen uebersprungene (fehlerhafte) M3U-Zeilen. */
class M3uParseStats {
    var skipped: Int = 0

    /** Eintrag vorhanden, aber URL ungueltig bzw. Schema nicht http/https/rtp/udp/rtsp. */
    var failed: Int = 0
}
