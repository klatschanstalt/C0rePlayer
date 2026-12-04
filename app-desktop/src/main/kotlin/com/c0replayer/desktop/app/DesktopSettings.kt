package com.c0replayer.desktop.app

import com.c0replayer.desktop.mpv.RenderMode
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

    private fun save() {
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, "C0rePlayer desktop settings") }
    }

    private companion object {
        const val KEY_RENDER = "video.output"
        const val KEY_EXT_DEFAULT = "external.player.default"
        const val KEY_EXT_OFFER = "external.player.offer"
        const val KEY_EXT_CUSTOM = "external.player.custom"
    }
}
