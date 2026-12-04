package com.c0replayer.desktop.diag

import com.c0replayer.core.common.diag.DiagnosticsFormatter
import com.c0replayer.core.common.diag.DiagnosticsSanitizer
import com.c0replayer.core.common.diag.DiagnosticsSection
import com.c0replayer.desktop.app.PackageDetector
import com.c0replayer.desktop.app.RealSystemProbe
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvUserDefaults
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.mpv.takeString
import java.awt.GraphicsEnvironment
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Fähigkeiten der geladenen libmpv/FFmpeg, ermittelt über eine kurzlebige Instanz ohne Bild- und Tonausgabe. */
data class MpvCapabilities(
    val apiVersion: String? = null,
    val mpvVersion: String? = null,
    val ffmpegVersion: String? = null,
    val decoders: List<String> = emptyList(),
    val demuxers: List<String> = emptyList(),
    val protocols: List<String> = emptyList(),
    val hwdecChoices: List<String> = emptyList(),
    val hwdecInterop: String? = null,
    val hwdecCurrent: String? = null,
    val audioDevices: List<String> = emptyList(),
    /** Fehlerbeschreibung, wenn libmpv fehlt oder die Abfrage scheiterte (bereinigt beim Export). */
    val error: String? = null,
)

object MpvCapabilityProbe {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Blockierend (mpv_initialize/terminate): nur von einem Hintergrund-Thread aufrufen. */
    fun probe(lib: LibMpv): MpvCapabilities {
        val api = lib.mpv_client_api_version().toLong()
        val apiText = "${api ushr 16}.${api and 0xFFFF}"
        val handle = runCatching {
            LibMpv.ensureCNumericLocale()
            lib.mpv_create()
        }.getOrNull() ?: return MpvCapabilities(apiVersion = apiText, error = "mpv_create failed")
        try {
            listOf("terminal" to "no", "config" to "no", "vo" to "null", "ao" to "null", "idle" to "yes")
                .forEach { (k, v) -> lib.mpv_set_option_string(handle, k, v) }
            val rc = lib.mpv_initialize(handle)
            if (rc < 0) return MpvCapabilities(apiVersion = apiText, error = "mpv_initialize failed ($rc)")
            fun prop(name: String): String? = runCatching { lib.takeString(lib.mpv_get_property_string(handle, name)) }.getOrNull()
            return MpvCapabilities(
                apiVersion = apiText,
                mpvVersion = prop("mpv-version"),
                ffmpegVersion = prop("ffmpeg-version"),
                decoders = parseDecoders(prop("decoder-list")),
                demuxers = parseStringList(prop("demuxer-lavf-list")),
                protocols = parseStringList(prop("protocol-list")),
                hwdecChoices = parseStringList(prop("option-info/hwdec/choices")),
                hwdecInterop = prop("hwdec-interop")?.takeIf(String::isNotBlank)
                    ?: prop("options/gpu-hwdec-interop")?.takeIf(String::isNotBlank),
                hwdecCurrent = prop("hwdec-current"),
                audioDevices = parseAudioDevices(prop("audio-device-list")),
            )
        } finally {
            runCatching { lib.mpv_terminate_destroy(handle) }
        }
    }

    internal fun parseStringList(text: String?): List<String> {
        val array = parseArray(text) ?: return emptyList()
        return array.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }

    /** `decoder-list`: Objekte mit codec/driver/description -> "codec (driver) - Beschreibung". */
    internal fun parseDecoders(text: String?): List<String> {
        val array = parseArray(text) ?: return emptyList()
        return array.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val codec = (o["codec"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val driver = (o["driver"] as? JsonPrimitive)?.contentOrNull
            val desc = (o["description"] as? JsonPrimitive)?.contentOrNull
            buildString {
                append(codec)
                if (driver != null && driver != codec) append(" (").append(driver).append(')')
                if (!desc.isNullOrBlank()) append(" - ").append(desc)
            }
        }
    }

    /** `audio-device-list`: Objekte mit name/description -> "name - Beschreibung". */
    internal fun parseAudioDevices(text: String?): List<String> {
        val array = parseArray(text) ?: return emptyList()
        return array.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val name = (o["name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val desc = (o["description"] as? JsonPrimitive)?.contentOrNull
            if (desc.isNullOrBlank() || desc == name) name else "$name - $desc"
        }
    }

    private fun parseArray(text: String?): JsonArray? {
        if (text.isNullOrBlank()) return null
        return runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull()
    }
}

/** Sammelt Systeminformationen und baut daraus die (bereinigbaren) Berichtsabschnitte. */
object SystemDiagnostics {
    /** Zuletzt ermittelte libmpv-Fähigkeiten (die Abfrage startet mpv und wird deshalb nur einmal je Seitenaufruf gemacht). */
    private val cached = AtomicReference<MpvCapabilities?>(null)

    fun cachedCapabilities(): MpvCapabilities? = cached.get()

    fun probeMpv(): MpvCapabilities {
        val caps = runCatching { MpvCapabilityProbe.probe(LibMpv.load()) }
            .getOrElse { MpvCapabilities(error = it.message ?: it.javaClass.simpleName) }
        cached.set(caps)
        return caps
    }

    /** CPU-Modell: unter Linux aus /proc/cpuinfo, unter Windows aus der Umgebungsvariable PROCESSOR_IDENTIFIER. */
    internal fun cpuModel(): String? {
        System.getenv("PROCESSOR_IDENTIFIER")?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            File("/proc/cpuinfo").useLines { lines ->
                lines.firstOrNull { it.startsWith("model name") }?.substringAfter(':')?.trim()
            }
        }.getOrNull()
    }

    /** GPU-Kennungen (PCI-Hersteller/Gerät) unter Linux; Treibername und Name liefert nur eine aktive Ausgabe. */
    internal fun gpuIds(): List<String> = runCatching {
        File("/sys/class/drm").listFiles { f -> f.name.matches(Regex("card\\d+")) }.orEmpty().sortedBy { it.name }.mapNotNull { card ->
            val vendor = File(card, "device/vendor").takeIf(File::isFile)?.readText()?.trim() ?: return@mapNotNull null
            val device = File(card, "device/device").takeIf(File::isFile)?.readText()?.trim().orEmpty()
            "${card.name}: PCI $vendor:$device"
        }
    }.getOrDefault(emptyList())

    private fun displays(): List<String> = runCatching {
        if (GraphicsEnvironment.isHeadless()) return@runCatching emptyList()
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.mapIndexed { i, d ->
            val mode = d.displayMode
            val hz = mode.refreshRate.takeIf { it > 0 }?.let { "$it Hz" } ?: "? Hz"
            "#${i + 1}: ${mode.width}x${mode.height} @ $hz, ${mode.bitDepth.takeIf { it > 0 } ?: 0} bit"
        }
    }.getOrDefault(emptyList())

    fun sections(appVersion: String, renderMode: RenderMode, caps: MpvCapabilities?, de: Boolean): List<DiagnosticsSection> {
        fun t(german: String, english: String) = if (de) german else english
        val rt = Runtime.getRuntime()
        val system = DiagnosticsSection(
            t("System", "System"),
            listOfNotNull(
                "OS" to "${System.getProperty("os.name")} ${System.getProperty("os.version")}",
                "Arch" to System.getProperty("os.arch").orEmpty(),
                "CPU" to (cpuModel() ?: "?"),
                "CPU cores" to rt.availableProcessors().toString(),
                "JVM" to "${System.getProperty("java.vm.name")} ${System.getProperty("java.version")}",
                "Max heap" to "${rt.maxMemory() / MIB} MiB",
            ),
        )
        val screen = DiagnosticsSection(t("Bildschirm & GPU", "Display & GPU"), emptyList(), displays() + gpuIds())
        val app = DiagnosticsSection(
            t("App", "App"),
            listOf(
                "Version" to appVersion,
                "Package" to PackageDetector.detect(RealSystemProbe).name,
                "Render mode" to renderMode.name,
                "hwdec (setting)" to (MpvUserDefaults.options["hwdec"] ?: "default"),
                "Smart reconnect" to MpvUserDefaults.smartReconnect.toString(),
                "mpv options" to MpvUserDefaults.options.entries.sortedBy { it.key }.joinToString(", ") { "${it.key}=${it.value}" },
            ),
        )
        val sections = mutableListOf(system, screen, app)
        if (caps == null) return sections
        sections += DiagnosticsSection(
            "libmpv",
            listOfNotNull(
                caps.apiVersion?.let { "Client API" to it },
                caps.mpvVersion?.let { "mpv" to it },
                caps.ffmpegVersion?.let { "FFmpeg" to it },
                caps.hwdecInterop?.let { "hwdec interop" to it },
                caps.hwdecCurrent?.let { "hwdec current" to it },
                caps.error?.let { "Error" to it },
            ),
        )
        sections += DiagnosticsSection(t("Hardware-Decoder (hwdec)", "Hardware decoders (hwdec)"), emptyList(), caps.hwdecChoices)
        sections += DiagnosticsSection(t("Decoder", "Decoders"), emptyList(), caps.decoders)
        sections += DiagnosticsSection(t("Demuxer", "Demuxers"), emptyList(), caps.demuxers)
        sections += DiagnosticsSection(t("Protokolle", "Protocols"), emptyList(), caps.protocols)
        sections += DiagnosticsSection(t("Audiogeräte", "Audio devices"), emptyList(), caps.audioDevices)
        return sections
    }

    private val sanitizer: (String) -> String = {
        DiagnosticsSanitizer.sanitize(it, System.getProperty("user.home"), System.getProperty("user.name"))
    }

    fun exportText(appVersion: String, renderMode: RenderMode, caps: MpvCapabilities?): String =
        DiagnosticsFormatter.toText("C0rePlayer diagnostics", sections(appVersion, renderMode, caps, de = false), sanitizer)

    fun exportJson(appVersion: String, renderMode: RenderMode, caps: MpvCapabilities?): String =
        DiagnosticsFormatter.toJson("C0rePlayer diagnostics", sections(appVersion, renderMode, caps, de = false), sanitizer)

    private const val MIB = 1024L * 1024L
}
