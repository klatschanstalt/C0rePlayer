package com.c0replayer.core.model

/**
 * Zentrale Verarbeitung gespeicherter User-Agent-Listen.
 *
 * Gespeichert wird in einem einzigen Textfeld (`SourceConfig.userAgent`) als zeilengetrennte, geordnete Liste
 * (Fallback-Reihenfolge). Ein Einzelwert entspricht dem alten Format. Alle Verwendungsstellen müssen [parse]
 * benutzen – nie den Rohwert direkt als HTTP-Header senden.
 */
object UserAgents {
    /** Obergrenze je einzelnem User-Agent. */
    const val MAX_LENGTH = 300

    /** Obergrenze der Listenlänge (Fallback-Kette). */
    const val MAX_ENTRIES = 8

    /** Statuscodes, bei denen im Playlist-/EPG-Abruf der nächste User-Agent versucht wird. */
    val SYNC_RETRY_CODES: Set<Int> = setOf(400, 401, 403, 406, 451)

    /** Statuscodes, bei denen beim Start der Wiedergabe der nächste User-Agent versucht wird. */
    val PLAYBACK_RETRY_CODES: Set<Int> = setOf(401, 403)

    /**
     * Bereinigt einen einzelnen User-Agent: entfernt Steuerzeichen (CR/LF/Tab/…, Header-Injection), kürzt
     * Leerraum und die Länge. Leer → `null`.
     */
    fun sanitize(value: String): String? =
        value.filterNot { it.isISOControl() }.trim().take(MAX_LENGTH).trim().ifEmpty { null }

    /** Zerlegt den gespeicherten Rohwert in eine geordnete, bereinigte, duplikatfreie Liste. */
    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split('\n', '\r').mapNotNull { sanitize(it) }.distinct().take(MAX_ENTRIES)
    }

    /** Fasst eine Liste zum Speicherwert zusammen; leer → `null`. */
    fun format(list: List<String>): String? =
        list.mapNotNull { sanitize(it) }.distinct().take(MAX_ENTRIES).joinToString("\n").ifEmpty { null }

    /** Erster (primärer) User-Agent des Rohwerts. */
    fun first(raw: String?): String? = parse(raw).firstOrNull()

    /** Effektive Liste: eigene Liste der Quelle, sonst globaler Standard. */
    fun effective(sourceRaw: String?, defaults: List<String>): List<String> =
        parse(sourceRaw).ifEmpty { parse(defaults.joinToString("\n")) }

    /** Kurzbeschreibung („VLC +2“) für Auslöser-Felder; `fallbackLabel` bei leerer Liste. */
    fun summary(list: List<String>, fallbackLabel: String): String {
        if (list.isEmpty()) return fallbackLabel
        val head = UserAgentPresets.byUserAgent(list.first())?.label ?: list.first().take(24)
        return if (list.size > 1) "$head +${list.size - 1}" else head
    }
}

/** Vordefinierter User-Agent mit stabiler [id] (für Speicherung/Tests), Anzeige-[label] und [userAgent]-String. */
data class UserAgentPreset(val id: String, val label: String, val userAgent: String)

/** Katalog gängiger, kompatibler User-Agents (konservative, realistische Formate). */
object UserAgentPresets {
    /** VLC-Medienplayer; von vielen IPTV-Panels ausdrücklich zugelassen. */
    val VLC = UserAgentPreset("vlc", "VLC", "VLC/3.0.21 LibVLC/3.0.21")

    /** Kodi (PVR-/Video-Add-ons). */
    val KODI = UserAgentPreset("kodi", "Kodi", "Kodi/21.2 (Linux; Android 14) Android/14 Version/21.2")

    /** TiviMate (Android-TV-IPTV-Player). */
    val TIVIMATE = UserAgentPreset("tivimate", "TiviMate", "TiviMate/5.1.6 (Android 14)")

    /** IPTV Smarters Pro. */
    val IPTV_SMARTERS = UserAgentPreset("iptv_smarters", "IPTV Smarters", "IPTVSmartersPro")

    /** Perfect Player. */
    val PERFECT_PLAYER = UserAgentPreset("perfect_player", "Perfect Player", "Perfect Player")

    /** MX Player. */
    val MX_PLAYER = UserAgentPreset("mx_player", "MX Player", "MX.Android/1.78.5")

    /** Media3/ExoPlayer-Standardformat auf Android. */
    val EXOPLAYER = UserAgentPreset("exoplayer", "ExoPlayer (Android)", "ExoPlayerLib/1.5.1 (Linux;Android 14)")

    /** Apples AVFoundation/CoreMedia (iOS/tvOS-Player). */
    val APPLE_CORE_MEDIA = UserAgentPreset(
        "apple_core_media", "AppleCoreMedia (iOS)",
        "AppleCoreMedia/1.0.0.22A3354 (iPhone; U; CPU OS 18_0 like Mac OS X; en_us)",
    )

    /** Safari unter macOS. */
    val SAFARI_MAC = UserAgentPreset(
        "safari_mac", "Safari (macOS)",
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
    )

    /** Chrome unter Windows. */
    val CHROME_WINDOWS = UserAgentPreset(
        "chrome_windows", "Chrome (Windows)",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    )

    /** Chrome auf Android. */
    val CHROME_ANDROID = UserAgentPreset(
        "chrome_android", "Chrome (Android)",
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
    )

    /** Firefox unter Windows. */
    val FIREFOX_WINDOWS = UserAgentPreset(
        "firefox_windows", "Firefox (Windows)",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0",
    )

    /** Samsung-Smart-TV (Tizen-Browser/Apps). */
    val SAMSUNG_TIZEN = UserAgentPreset(
        "samsung_tizen", "Samsung TV (Tizen)",
        "Mozilla/5.0 (SMART-TV; Linux; Tizen 7.0) AppleWebKit/537.36 (KHTML, like Gecko) 94.0.4606.31/7.0 TV Safari/537.36",
    )

    /** LG-Smart-TV (webOS). */
    val LG_WEBOS = UserAgentPreset(
        "lg_webos", "LG TV (webOS)",
        "Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/108.0.0.0 Safari/537.36 WebAppManager",
    )

    /** FFmpeg/libavformat (ffplay, viele Set-top-Boxen). */
    val LAVF = UserAgentPreset("lavf", "FFmpeg (Lavf)", "Lavf/60.16.100")

    /** Wget (Kommandozeile). */
    val WGET = UserAgentPreset("wget", "Wget", "Wget/1.21.4")

    /** curl (Kommandozeile). */
    val CURL = UserAgentPreset("curl", "curl", "curl/8.5.0")

    /** Alle Presets in Anzeigereihenfolge. Die C0rePlayer-Vorgabe ist die leere Liste (kein Eintrag). */
    val all: List<UserAgentPreset> = listOf(
        VLC, KODI, TIVIMATE, IPTV_SMARTERS, PERFECT_PLAYER, MX_PLAYER, EXOPLAYER, APPLE_CORE_MEDIA,
        SAFARI_MAC, CHROME_WINDOWS, CHROME_ANDROID, FIREFOX_WINDOWS, SAMSUNG_TIZEN, LG_WEBOS, LAVF, WGET, CURL,
    )

    fun byId(id: String): UserAgentPreset? = all.firstOrNull { it.id == id }

    fun byUserAgent(userAgent: String): UserAgentPreset? = all.firstOrNull { it.userAgent == userAgent }
}
