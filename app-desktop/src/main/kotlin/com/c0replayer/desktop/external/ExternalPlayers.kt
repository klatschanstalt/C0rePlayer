package com.c0replayer.desktop.external

import com.c0replayer.core.common.url.ExternalPlaybackUrls
import java.io.File
import java.util.concurrent.TimeUnit

enum class ExternalPlayerKind { VLC, MPV, MPC_HC, MPC_BE, POTPLAYER, SMPLAYER, CELLULOID, CUSTOM }

/**
 * Ein externer Player. [executable] ist der Pfad der ausführbaren Datei; [prefixArgs] enthält feste Argumente
 * davor (z. B. `run <app-id>` bei Flatpak).
 */
data class ExternalPlayer(
    val id: String,
    val name: String,
    val executable: String,
    val kind: ExternalPlayerKind,
    val prefixArgs: List<String> = emptyList(),
)

/** Ergebnis eines Hilfsprozesses (nur Exit-Code und Standardausgabe). */
data class ProbeProcessResult(val exitCode: Int, val output: String)

/** Dateisystem-/Prozess-Zugriff für Erkennung und Start; im Test durch ein Fake ersetzbar. */
interface ExternalPlayerSystem {
    val isWindows: Boolean
    fun env(name: String): String?
    fun isExecutableFile(path: String): Boolean

    /** Fuehrt [command] (Argumentliste, kein Shell-String) mit Zeitlimit aus; `null` bei Fehler/Timeout. */
    fun run(command: List<String>, timeoutMs: Long): ProbeProcessResult?

    /** Startet [command] losgeloest; wirft bei Fehlern. */
    fun start(command: List<String>)
}

object JvmExternalPlayerSystem : ExternalPlayerSystem {
    override val isWindows: Boolean = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    override fun env(name: String): String? = System.getenv(name)

    override fun isExecutableFile(path: String): Boolean =
        runCatching { File(path).let { it.isFile && it.canExecute() } }.getOrDefault(false)

    override fun run(command: List<String>, timeoutMs: Long): ProbeProcessResult? = runCatching {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        process.outputStream.close()
        if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            return null
        }
        ProbeProcessResult(process.exitValue(), process.inputStream.bufferedReader().readText())
    }.getOrNull()

    override fun start(command: List<String>) {
        ProcessBuilder(command)
            .redirectInput(ProcessBuilder.Redirect.from(File(if (isWindows) "NUL" else "/dev/null")))
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }
}

/** Erkennung installierter Player. Keine neuen Abhängigkeiten; alle Zugriffe laufen über [ExternalPlayerSystem]. */
object ExternalPlayerDetector {
    private const val PROBE_TIMEOUT_MS = 3_000L

    private class Candidate(val kind: ExternalPlayerKind, val name: String, val relative: String)

    private val WINDOWS_CANDIDATES = listOf(
        Candidate(ExternalPlayerKind.VLC, "VLC", "VideoLAN\\VLC\\vlc.exe"),
        Candidate(ExternalPlayerKind.MPV, "mpv", "mpv\\mpv.exe"),
        Candidate(ExternalPlayerKind.MPC_HC, "MPC-HC", "MPC-HC\\mpc-hc64.exe"),
        Candidate(ExternalPlayerKind.MPC_HC, "MPC-HC", "MPC-HC\\mpc-hc.exe"),
        Candidate(ExternalPlayerKind.MPC_HC, "MPC-HC", "K-Lite Codec Pack\\MPC-HC64\\mpc-hc64.exe"),
        Candidate(ExternalPlayerKind.MPC_BE, "MPC-BE", "MPC-BE x64\\mpc-be64.exe"),
        Candidate(ExternalPlayerKind.MPC_BE, "MPC-BE", "MPC-BE\\mpc-be.exe"),
        Candidate(ExternalPlayerKind.POTPLAYER, "PotPlayer", "DAUM\\PotPlayer\\PotPlayerMini64.exe"),
        Candidate(ExternalPlayerKind.POTPLAYER, "PotPlayer", "PotPlayer\\PotPlayerMini64.exe"),
        Candidate(ExternalPlayerKind.SMPLAYER, "SMPlayer", "SMPlayer\\smplayer.exe"),
    )

    private val WINDOWS_PATH_NAMES = listOf(
        ExternalPlayerKind.VLC to ("VLC" to "vlc.exe"),
        ExternalPlayerKind.MPV to ("mpv" to "mpv.exe"),
        ExternalPlayerKind.MPC_HC to ("MPC-HC" to "mpc-hc64.exe"),
        ExternalPlayerKind.MPC_BE to ("MPC-BE" to "mpc-be64.exe"),
        ExternalPlayerKind.POTPLAYER to ("PotPlayer" to "PotPlayerMini64.exe"),
        ExternalPlayerKind.SMPLAYER to ("SMPlayer" to "smplayer.exe"),
    )

    private val LINUX_PATH_NAMES = listOf(
        ExternalPlayerKind.VLC to ("VLC" to "vlc"),
        ExternalPlayerKind.MPV to ("mpv" to "mpv"),
        ExternalPlayerKind.SMPLAYER to ("SMPlayer" to "smplayer"),
        ExternalPlayerKind.CELLULOID to ("Celluloid" to "celluloid"),
    )

    private val FLATPAKS = listOf(
        Triple(ExternalPlayerKind.VLC, "VLC (Flatpak)", "org.videolan.VLC"),
        Triple(ExternalPlayerKind.MPV, "mpv (Flatpak)", "io.mpv.Mpv"),
        Triple(ExternalPlayerKind.SMPLAYER, "SMPlayer (Flatpak)", "info.smplayer.SMPlayer"),
        Triple(ExternalPlayerKind.CELLULOID, "Celluloid (Flatpak)", "io.github.celluloid_player.Celluloid"),
    )

    private val SNAPS = listOf(
        ExternalPlayerKind.VLC to ("VLC (Snap)" to "/snap/bin/vlc"),
        ExternalPlayerKind.MPV to ("mpv (Snap)" to "/snap/bin/mpv"),
    )

    // Registry: Schlüssel, Wert, Unterpfad der ausführbaren Datei relativ zum Wert.
    private class RegistryProbe(val kind: ExternalPlayerKind, val name: String, val key: String, val value: String, val exe: String)

    private val REGISTRY = listOf(
        RegistryProbe(ExternalPlayerKind.VLC, "VLC", "HKLM\\SOFTWARE\\VideoLAN\\VLC", "InstallDir", "vlc.exe"),
        RegistryProbe(ExternalPlayerKind.VLC, "VLC", "HKLM\\SOFTWARE\\WOW6432Node\\VideoLAN\\VLC", "InstallDir", "vlc.exe"),
        RegistryProbe(ExternalPlayerKind.VLC, "VLC", "HKCU\\SOFTWARE\\VideoLAN\\VLC", "InstallDir", "vlc.exe"),
    )

    fun detect(system: ExternalPlayerSystem = JvmExternalPlayerSystem): List<ExternalPlayer> {
        val found = LinkedHashMap<String, ExternalPlayer>()
        fun add(player: ExternalPlayer) {
            found.putIfAbsent(if (system.isWindows) player.id.lowercase() else player.id, player)
        }
        if (system.isWindows) detectWindows(system, ::add) else detectLinux(system, ::add)
        return found.values.toList()
    }

    private fun idOf(kind: ExternalPlayerKind, path: String) = "${kind.name.lowercase()}:$path"

    private fun pathDirs(system: ExternalPlayerSystem): List<String> {
        val sep = if (system.isWindows) ';' else ':'
        return system.env("PATH").orEmpty().split(sep).map { it.trim().trim('"') }.filter { it.isNotEmpty() }
    }

    private fun join(system: ExternalPlayerSystem, dir: String, name: String): String {
        val sep = if (system.isWindows) "\\" else "/"
        return if (dir.endsWith("/") || dir.endsWith("\\")) dir + name else dir + sep + name
    }

    private fun findOnPath(system: ExternalPlayerSystem, exe: String): String? =
        pathDirs(system).map { join(system, it, exe) }.firstOrNull(system::isExecutableFile)

    private fun detectWindows(system: ExternalPlayerSystem, add: (ExternalPlayer) -> Unit) {
        val bases = listOfNotNull(
            system.env("ProgramFiles"),
            system.env("ProgramFiles(x86)"),
            system.env("LOCALAPPDATA")?.let { join(system, it, "Programs") },
            system.env("ProgramW6432"),
        ).distinct()
        for (c in WINDOWS_CANDIDATES) {
            for (base in bases) {
                val path = join(system, base, c.relative)
                if (system.isExecutableFile(path)) add(ExternalPlayer(idOf(c.kind, path), c.name, path, c.kind))
            }
        }
        for ((kind, nameExe) in WINDOWS_PATH_NAMES) {
            findOnPath(system, nameExe.second)?.let { add(ExternalPlayer(idOf(kind, it), nameExe.first, it, kind)) }
        }
        for (r in REGISTRY) {
            val dir = queryRegistry(system, r.key, r.value) ?: continue
            val path = join(system, dir, r.exe)
            if (system.isExecutableFile(path)) add(ExternalPlayer(idOf(r.kind, path), r.name, path, r.kind))
        }
    }

    /** `reg query <key> /v <value>`; liest den Wert nach `REG_SZ`. Fehler/Timeout werden ignoriert. */
    internal fun queryRegistry(system: ExternalPlayerSystem, key: String, value: String): String? {
        val result = system.run(listOf("reg", "query", key, "/v", value), PROBE_TIMEOUT_MS) ?: return null
        if (result.exitCode != 0) return null
        return parseRegistryValue(result.output)
    }

    internal fun parseRegistryValue(output: String): String? = output.lineSequence()
        .map { it.trim() }
        .firstOrNull { it.contains("REG_SZ") || it.contains("REG_EXPAND_SZ") }
        ?.substringAfter("REG_SZ", missingDelimiterValue = "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    private fun detectLinux(system: ExternalPlayerSystem, add: (ExternalPlayer) -> Unit) {
        for ((kind, nameExe) in LINUX_PATH_NAMES) {
            findOnPath(system, nameExe.second)?.let { add(ExternalPlayer(idOf(kind, it), nameExe.first, it, kind)) }
        }
        findOnPath(system, "flatpak")?.let { flatpak ->
            for ((kind, name, appId) in FLATPAKS) {
                val r = system.run(listOf(flatpak, "info", appId), PROBE_TIMEOUT_MS)
                if (r != null && r.exitCode == 0) {
                    add(ExternalPlayer("flatpak:$appId", name, flatpak, kind, listOf("run", appId)))
                }
            }
        }
        for ((kind, nameExe) in SNAPS) {
            if (system.isExecutableFile(nameExe.second)) {
                add(ExternalPlayer(idOf(kind, nameExe.second), nameExe.first, nameExe.second, kind))
            }
        }
    }
}

/** Baut Startkommandos und validiert Eingaben (nur Argumentlisten, nie Shell-Strings). */
object ExternalPlayerCommand {
    /** Nur für VLC und mpv sind Header-Optionen sicher bekannt. */
    fun headerArgs(kind: ExternalPlayerKind, headers: Map<String, String>): List<String> {
        fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            ?.takeIf { v -> v.isNotBlank() && v.none { it.isISOControl() } }
        val ua = header("User-Agent")
        val ref = header("Referer") ?: header("Referrer")
        return buildList {
            when (kind) {
                ExternalPlayerKind.VLC -> {
                    ua?.let { add("--http-user-agent=$it") }
                    ref?.let { add("--http-referrer=$it") }
                }
                ExternalPlayerKind.MPV -> {
                    ua?.let { add("--user-agent=$it") }
                    ref?.let { add("--referrer=$it") }
                }
                else -> Unit
            }
        }
    }

    /** Argumentliste für den Start; schlägt bei unzulässiger URL fehl. Die URL ist stets ein eigenes Argument. */
    fun build(player: ExternalPlayer, url: String, headers: Map<String, String> = emptyMap()): Result<List<String>> {
        if (!ExternalPlaybackUrls.isLaunchable(url)) {
            return Result.failure(IllegalArgumentException("URL not allowed for external player"))
        }
        if (player.executable.isBlank() || player.executable.startsWith("-")) {
            return Result.failure(IllegalArgumentException("Invalid player executable"))
        }
        return Result.success(listOf(player.executable) + player.prefixArgs + headerArgs(player.kind, headers) + url)
    }

    /** Benutzerdefinierter Player: nur existierende, ausführbare Dateien. */
    fun customPlayer(path: String, system: ExternalPlayerSystem = JvmExternalPlayerSystem): ExternalPlayer? {
        val trimmed = path.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("-") || trimmed.any { it.isISOControl() }) return null
        if (system.isWindows && !trimmed.lowercase().let { it.endsWith(".exe") || it.endsWith(".com") }) return null
        if (!system.isExecutableFile(trimmed)) return null
        val name = trimmed.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".exe")
        return ExternalPlayer("custom:$trimmed", name, trimmed, ExternalPlayerKind.CUSTOM)
    }
}
