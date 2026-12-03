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

    private fun save() {
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, "C0rePlayer desktop settings") }
    }

    private companion object {
        const val KEY_RENDER = "video.output"
    }
}
