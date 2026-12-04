package com.c0replayer.desktop.mpv

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Ein Eintrag aus mpvs `track-list`. [type] ist `video`, `audio` oder `sub`. */
data class MpvTrack(
    val id: Int,
    val type: String,
    val lang: String?,
    val title: String?,
    val codec: String?,
    val forced: Boolean,
    val default: Boolean,
    val selected: Boolean,
    val external: Boolean,
) {
    /** Anzeigename: Sprache, Titel, Codec und Kennzeichen (forced/default/extern). */
    fun label(forcedText: String, defaultText: String, externalText: String): String {
        val flags = buildList {
            if (forced) add(forcedText)
            if (default) add(defaultText)
            if (external) add(externalText)
        }
        val main = listOfNotNull(lang?.uppercase(), title).joinToString(" – ").ifEmpty { "#$id" }
        val suffix = listOfNotNull(codec, flags.takeIf { it.isNotEmpty() }?.joinToString(", ")).joinToString(" · ")
        return if (suffix.isEmpty()) main else "$main ($suffix)"
    }
}

/** Ein Audio-Ausgabegerät aus `audio-device-list`. */
data class AudioDevice(val name: String, val description: String)

object MpvTrackParsing {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Parst die JSON-Darstellung von `track-list` (mpv liefert Knoten-Eigenschaften als JSON); Fehler → leere Liste. */
    fun parseTrackList(text: String?): List<MpvTrack> = array(text).mapNotNull { element ->
        val o = element as? JsonObject ?: return@mapNotNull null
        val id = o.int("id") ?: return@mapNotNull null
        val type = o.string("type") ?: return@mapNotNull null
        MpvTrack(
            id = id,
            type = type,
            lang = o.string("lang"),
            title = o.string("title"),
            codec = o.string("codec"),
            forced = o.bool("forced"),
            default = o.bool("default"),
            selected = o.bool("selected"),
            external = o.bool("external"),
        )
    }

    /** Parst `audio-device-list`; `auto` steht immer an erster Stelle, auch wenn mpv es nicht liefert. */
    fun parseAudioDevices(text: String?): List<AudioDevice> {
        val parsed = array(text).mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val name = o.string("name") ?: return@mapNotNull null
            AudioDevice(name, o.string("description").orEmpty().ifBlank { name })
        }
        val auto = parsed.firstOrNull { it.name == "auto" } ?: AudioDevice("auto", "auto")
        return listOf(auto) + parsed.filter { it.name != "auto" }
    }

    private fun array(text: String?): JsonArray =
        runCatching { json.parseToJsonElement(text.orEmpty()) as? JsonArray }.getOrNull() ?: JsonArray(emptyList())

    private fun JsonObject.prim(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.string(key: String): String? = prim(key)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun JsonObject.int(key: String): Int? = prim(key)?.intOrNull
    private fun JsonObject.bool(key: String): Boolean = prim(key)?.booleanOrNull ?: false
}

/** Liest die Audio-Geräte über eine kurzlebige mpv-Instanz. Blockiert – nie auf dem UI-Thread aufrufen. */
object AudioDevices {
    fun list(lib: LibMpv): List<AudioDevice> {
        val handle = runCatching {
            LibMpv.ensureCNumericLocale()
            lib.mpv_create()
        }.getOrNull() ?: return MpvTrackParsing.parseAudioDevices(null)
        return try {
            lib.mpv_set_option_string(handle, "terminal", "no")
            lib.mpv_set_option_string(handle, "config", "no")
            lib.mpv_set_option_string(handle, "vo", "null")
            lib.mpv_set_option_string(handle, "idle", "yes")
            val text = if (lib.mpv_initialize(handle) >= 0) lib.takeString(lib.mpv_get_property_string(handle, "audio-device-list")) else null
            MpvTrackParsing.parseAudioDevices(text)
        } catch (_: Throwable) {
            MpvTrackParsing.parseAudioDevices(null)
        } finally {
            runCatching { lib.mpv_terminate_destroy(handle) }
        }
    }
}
