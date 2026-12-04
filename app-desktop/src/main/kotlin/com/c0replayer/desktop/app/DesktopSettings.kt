package com.c0replayer.desktop.app

import com.c0replayer.desktop.mpv.ChannelLayout
import com.c0replayer.desktop.mpv.DeinterlaceMode
import com.c0replayer.desktop.mpv.DesktopPlaybackOptions
import com.c0replayer.desktop.mpv.LoudnessNormalization
import com.c0replayer.desktop.mpv.MpvUserDefaults
import com.c0replayer.desktop.mpv.QualityProfile
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.mpv.ToneMappingMode
import java.io.File
import java.util.Properties

/** Desktop-eigene Einstellungen (Video-Ausgabe) in `desktop.properties` im Datenordner. */
class DesktopSettings(private val file: File = File(AppDirs.data, "desktop.properties")) {
    private val props = Properties().apply { if (file.isFile) file.inputStream().use(::load) }

    var renderMode: RenderMode
        get() = props.getProperty(KEY_RENDER)?.let { runCatching { RenderMode.valueOf(it) }.getOrNull() } ?: RenderMode.Native
        set(value) {
            props.setProperty(KEY_RENDER, value.name)
            save()
        }

    /** Id des Standard-Players für die Übergabe an externe Player (`null` = keiner gewählt). */
    var externalPlayerDefault: String?
        get() = props.getProperty(KEY_EXT_DEFAULT)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value == null) props.remove(KEY_EXT_DEFAULT) else props.setProperty(KEY_EXT_DEFAULT, value)
            save()
        }

    /** Bei nicht abspielbaren Streams einen externen Player anbieten (Standard: aus). */
    var externalPlayerOffer: Boolean
        get() = props.getProperty(KEY_EXT_OFFER) == "true"
        set(value) {
            props.setProperty(KEY_EXT_OFFER, value.toString())
            save()
        }

    /** Pfade benutzerdefinierter externer Player. */
    var externalPlayerCustomPaths: List<String>
        get() = props.getProperty(KEY_EXT_CUSTOM).orEmpty().split('\n').filter { it.isNotBlank() }
        set(value) {
            props.setProperty(KEY_EXT_CUSTOM, value.filter { it.isNotBlank() && '\n' !in it }.distinct().joinToString("\n"))
            save()
        }

    /**
     * Audio-, Bild- und Untertitel-Einstellungen. Das Setzen speichert und gibt die Werte sofort an
     * [MpvUserDefaults] weiter (laufende Player übernehmen die zur Laufzeit setzbaren Optionen).
     */
    var playbackOptions: DesktopPlaybackOptions
        get() = DesktopPlaybackOptions(
            profile = enumOf(KEY_PLAY + "profile", QualityProfile.AUTO),
            audioDevice = props.getProperty(KEY_PLAY + "audioDevice")?.takeIf { it.isNotBlank() } ?: "auto",
            passthrough = props.getProperty(KEY_PLAY + "passthrough").orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
            exclusiveMode = props.getProperty(KEY_PLAY + "exclusive") == "true",
            normalization = enumOf(KEY_PLAY + "normalization", LoudnessNormalization.OFF),
            dialogBoost = props.getProperty(KEY_PLAY + "dialogBoost") == "true",
            channels = enumOf(KEY_PLAY + "channels", ChannelLayout.AUTO),
            deinterlace = enumOf(KEY_PLAY + "deinterlace", DeinterlaceMode.AUTO),
            toneMapping = enumOf(KEY_PLAY + "toneMapping", ToneMappingMode.AUTO),
            hdrOutputHint = props.getProperty(KEY_PLAY + "hdrHint") == "true",
            subtitlePosition = props.getProperty(KEY_PLAY + "subPos")?.toIntOrNull()?.coerceIn(0, 150) ?: DesktopPlaybackOptions.DEFAULT_SUB_POS,
            subtitleColor = props.getProperty(KEY_PLAY + "subColor")?.takeIf { it.isNotBlank() },
            subtitleCodepage = props.getProperty(KEY_PLAY + "subCodepage")?.takeIf { it.isNotBlank() },
            subtitleForcedOnly = props.getProperty(KEY_PLAY + "subForced") == "true",
        )
        set(value) {
            props.setProperty(KEY_PLAY + "profile", value.profile.name)
            props.setProperty(KEY_PLAY + "audioDevice", value.audioDevice)
            props.setProperty(KEY_PLAY + "passthrough", value.passthrough.joinToString(","))
            props.setProperty(KEY_PLAY + "exclusive", value.exclusiveMode.toString())
            props.setProperty(KEY_PLAY + "normalization", value.normalization.name)
            props.setProperty(KEY_PLAY + "dialogBoost", value.dialogBoost.toString())
            props.setProperty(KEY_PLAY + "channels", value.channels.name)
            props.setProperty(KEY_PLAY + "deinterlace", value.deinterlace.name)
            props.setProperty(KEY_PLAY + "toneMapping", value.toneMapping.name)
            props.setProperty(KEY_PLAY + "hdrHint", value.hdrOutputHint.toString())
            props.setProperty(KEY_PLAY + "subPos", value.subtitlePosition.toString())
            setOrRemove(KEY_PLAY + "subColor", value.subtitleColor)
            setOrRemove(KEY_PLAY + "subCodepage", value.subtitleCodepage)
            props.setProperty(KEY_PLAY + "subForced", value.subtitleForcedOnly.toString())
            save()
            MpvUserDefaults.updateDesktop(value)
        }

    private inline fun <reified E : Enum<E>> enumOf(key: String, default: E): E =
        props.getProperty(key)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun setOrRemove(key: String, value: String?) {
        if (value.isNullOrBlank()) props.remove(key) else props.setProperty(key, value)
    }

    private fun save() {
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, "C0rePlayer desktop settings") }
    }

    private companion object {
        const val KEY_PLAY = "playback."
        const val KEY_RENDER = "video.output"
        const val KEY_EXT_DEFAULT = "external.player.default"
        const val KEY_EXT_OFFER = "external.player.offer"
        const val KEY_EXT_CUSTOM = "external.player.custom"
    }
}
