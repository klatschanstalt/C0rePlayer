package com.c0replayer.desktop.playback

/** Ursache eines Wiedergabefehlers (steuert die Kette in [AdaptivePlaybackPolicy]). */
enum class FailureCategory { NETWORK, HTTP_AUTH, NOT_FOUND, UNSUPPORTED_FORMAT, DECODER_HW, RENDERER, STALL, UNKNOWN }

/**
 * Eingaben der Klassifizierung. [errorCode] ist der mpv-Fehlercode aus END_FILE (0 = keiner),
 * [logLines] die letzten (bereits redigierten) mpv-Logzeilen, [hwdecActive] true, wenn ein Hardware-Decoder
 * konfiguriert war, [stalled] das Signal des Watchdogs (Stillstand ohne Fehlerende).
 */
data class FailureSignal(
    val errorCode: Int = 0,
    val logLines: List<String> = emptyList(),
    val hwdecActive: Boolean = false,
    val videoOutputFailed: Boolean = false,
    val stalled: Boolean = false,
)

/** Reine Zuordnung von mpv-Signalen zu einer [FailureCategory]. */
object FailureClassifier {
    private const val MPV_ERROR_UNKNOWN_FORMAT = -17
    private const val MPV_ERROR_VO_INIT_FAILED = -18

    private val AUTH = Regex("""http error 40[13]|\b40[13] |unauthorized|forbidden""")
    private val NOT_FOUND = Regex("""http error 404|\b404 |404 not found""")
    private val NETWORK = Regex(
        """http error 5\d\d|\b5\d\d (internal|bad gateway|service|gateway)|timed out|timeout|connection (refused|reset|closed)|""" +
            """failed to resolve|name or service not known|network is unreachable|no route to host|ffurl_read returned|i/o error|server returned 5""",
    )
    private val RENDERER = Regex(
        """video_out|vo/(gpu|libmpv|direct3d)[^ ]*: (failed|could not|error)|failed to (initialize|open) (the )?(opengl|vulkan|d3d11|gpu|vo)|""" +
            """could not initialize video chain|error opening/initializing the selected video""",
    )
    private val HW = Regex(
        """hwdec|hwaccel|avhwframescontext|hw_frames|failed setup for format|vaapi|vdpau|d3d11va|dxva2|nvdec|cuda|videotoolbox|""" +
            """cannot (load|create) .*(libva|libcuda)|hardware (decod|acceler)""",
    )
    private val DECODE_ERROR = Regex("""error while decoding|decoding error|failed to decode|could not open codec|decoder.*(failed|error)""")
    private val UNSUPPORTED = Regex(
        """no demuxer|unrecognized file format|failed to recognize file format|invalid data found when processing input|""" +
            """no (video|audio) decoder|unsupported codec|codec not supported|could not open codec|cannot find (a )?decoder""",
    )

    fun classify(s: FailureSignal): FailureCategory {
        val text = s.logLines.joinToString("\n").lowercase()
        return when {
            AUTH.containsMatchIn(text) -> FailureCategory.HTTP_AUTH
            NOT_FOUND.containsMatchIn(text) -> FailureCategory.NOT_FOUND
            s.videoOutputFailed || s.errorCode == MPV_ERROR_VO_INIT_FAILED || RENDERER.containsMatchIn(text) -> FailureCategory.RENDERER
            NETWORK.containsMatchIn(text) -> FailureCategory.NETWORK
            s.hwdecActive && (HW.containsMatchIn(text) || DECODE_ERROR.containsMatchIn(text)) -> FailureCategory.DECODER_HW
            UNSUPPORTED.containsMatchIn(text) || s.errorCode == MPV_ERROR_UNKNOWN_FORMAT -> FailureCategory.UNSUPPORTED_FORMAT
            s.stalled -> FailureCategory.STALL
            else -> FailureCategory.UNKNOWN
        }
    }
}
