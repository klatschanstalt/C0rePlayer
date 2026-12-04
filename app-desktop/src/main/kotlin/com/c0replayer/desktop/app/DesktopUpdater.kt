package com.c0replayer.desktop.app

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.network.update.AvailableRelease
import com.c0replayer.core.network.update.UpdateChecker
import com.c0replayer.core.network.update.UpdateDownloader
import com.c0replayer.core.network.json.C0reNetworkJson
import java.io.File
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PackageKind(val assetName: String?) {
    WINDOWS_MSI("C0rePlayer-windows-x64.msi"),
    WINDOWS_PORTABLE(null),
    LINUX_DEB("C0rePlayer-linux-amd64.deb"),
    LINUX_ARCH("C0rePlayer-linux-x86_64.pkg.tar.zst"),
    UNKNOWN(null),
}

/** Abstraktion der Systemabfragen, damit die Erkennung ohne echte Systemaufrufe testbar ist. */
interface SystemProbe {
    val isWindows: Boolean
    fun env(name: String): String?
    fun exists(path: String): Boolean
    /** True, wenn im Verzeichnis [dir] ein Eintrag mit Praefix [prefix] existiert. */
    fun hasEntry(dir: String, prefix: String): Boolean
    fun commandSucceeds(vararg command: String): Boolean
    fun readText(path: String): String?
    fun programPath(): String?
}

object RealSystemProbe : SystemProbe {
    override val isWindows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
    override fun env(name: String): String? = System.getenv(name)
    override fun exists(path: String) = File(path).exists()
    override fun hasEntry(dir: String, prefix: String) =
        File(dir).list()?.any { it.startsWith(prefix) } == true
    override fun commandSucceeds(vararg command: String) = runCatching {
        ProcessBuilder(*command).redirectErrorStream(true).start().also { it.inputStream.readBytes() }.waitFor() == 0
    }.getOrDefault(false)
    override fun readText(path: String) = runCatching { File(path).readText() }.getOrNull()
    override fun programPath(): String? = ProcessHandle.current().info().command().orElse(null)
}

object PackageDetector {
    fun detect(p: SystemProbe): PackageKind = when {
        p.isWindows -> if (isWindowsMsi(p)) PackageKind.WINDOWS_MSI else PackageKind.WINDOWS_PORTABLE
        p.exists("/var/lib/dpkg/info/c0replayer.list") -> PackageKind.LINUX_DEB
        p.commandSucceeds("pacman", "-Qq", "c0replayer-bin") ||
            p.hasEntry("/var/lib/pacman/local", "c0replayer-bin-") -> PackageKind.LINUX_ARCH
        else -> PackageKind.UNKNOWN
    }

    private fun isWindowsMsi(p: SystemProbe): Boolean {
        val local = p.env("LOCALAPPDATA")
        val path = p.programPath()
        if (local != null && path != null) {
            val prefix = local.trimEnd('\\', '/') + "\\Programs\\C0rePlayer"
            if (path.replace('/', '\\').startsWith(prefix, ignoreCase = true)) return true
        }
        return p.commandSucceeds("reg", "query", "HKCU\\Software\\klatschanstalt\\C0rePlayer")
    }

    /** Signierte Paketquelle (apt/pacman) eingerichtet. */
    fun hasSignedRepo(p: SystemProbe): Boolean = !p.isWindows && (
        p.exists("/etc/apt/sources.list.d/c0replayer.sources") ||
            p.readText("/etc/pacman.conf")?.lineSequence()?.any { it.trim() == "[c0replayer]" } == true
        )
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AvailableRelease) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data class ReadyToInstall(val file: File) : UpdateState
    data object Installing : UpdateState
    /** Installation abgeschlossen (Linux); App neu starten. */
    data object Installed : UpdateState
    /** Keine automatische Installation moeglich: Befehl zum Kopieren. */
    data class ManualCommand(val command: String) : UpdateState
    data class Error(val message: String) : UpdateState
}

class DesktopUpdater(
    graph: AppGraph,
    val currentVersion: String,
    private val probe: SystemProbe = RealSystemProbe,
    private val checker: UpdateChecker = defaultChecker(graph),
    private val downloader: UpdateDownloader = UpdateDownloader(graph.okHttp),
    private val dataDir: File = graph.dataDir,
    private val scope: kotlinx.coroutines.CoroutineScope = graph.scope,
    private val now: () -> Long = System::currentTimeMillis,
    /** Nicht-interaktive Installation (Tests); liefert den Exit-Code. Ohne Angabe: normaler Ablauf (msiexec/pkexec). */
    private val installer: ((File, PackageKind) -> Int)? = null,
) {
    /** Wird nach dem Start eines Installers bzw. Neustarts aufgerufen; Main verbindet das mit dem App-Ende. */
    var onExitRequested: () -> Unit = {}

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _dismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _dismissed.asStateFlow()

    private val _autoCheck = MutableStateFlow(true)
    val autoCheck: StateFlow<Boolean> = _autoCheck.asStateFlow()

    val packageKind: PackageKind by lazy { PackageDetector.detect(probe) }
    val signedRepo: Boolean by lazy { PackageDetector.hasSignedRepo(probe) }

    private val propsFile get() = File(dataDir, "update.properties")
    private var lastCheck = 0L
    private var job: Job? = null

    init {
        runCatching {
            propsFile.takeIf { it.isFile }?.inputStream()?.use { s ->
                Properties().apply { load(s) }.let {
                    _autoCheck.value = it.getProperty("auto", "true") != "false"
                    lastCheck = it.getProperty("lastCheck")?.toLongOrNull() ?: 0L
                }
            }
        }
    }

    private fun persist() {
        runCatching {
            dataDir.mkdirs()
            propsFile.outputStream().use {
                Properties().apply {
                    setProperty("auto", _autoCheck.value.toString())
                    setProperty("lastCheck", lastCheck.toString())
                }.store(it, null)
            }
        }
    }

    fun setAutoCheck(enabled: Boolean) {
        _autoCheck.value = enabled
        persist()
    }

    fun dismissBanner() { _dismissed.value = true }

    /** Beim Start: Pruefung hoechstens alle 24 h, nur wenn aktiviert. */
    fun autoCheckIfDue() {
        if (_autoCheck.value && now() - lastCheck >= DAY_MS) check()
    }

    fun check() {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Checking
            _dismissed.value = false
            val result = checker.latest()
            lastCheck = now()
            persist()
            _state.value = when (result) {
                is AppResult.Success ->
                    if (UpdateChecker.isNewer(currentVersion, result.data.version)) UpdateState.Available(result.data)
                    else UpdateState.UpToDate
                is AppResult.Error -> UpdateState.Error(result.message)
            }
        }
    }

    /** Laedt das zur Paketart passende Asset; ohne Asset (portabel/unbekannt) wird die Release-Seite geoeffnet. */
    fun downloadAndInstall() {
        val release = (_state.value as? UpdateState.Available)?.release ?: return
        val assetName = packageKind.assetName
        if (assetName == null) {
            openReleasePage(release)
            return
        }
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Downloading(0f)
            val res = runCatching {
                val dir = withContext(Dispatchers.IO) { createPrivateTempDir() }
                // Im lokalen E2E-Testmodus (c0re.updateApi) gibt es keine Release-Signatur.
                val testMode = UpdateChecker.localApiBaseOrNull(System.getProperty(API_PROPERTY)) != null
                downloader.downloadVerified(release, assetName, File(dir, assetName), requireSignature = !testMode) { done, total ->
                    _state.value = UpdateState.Downloading(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f)
                }
            }.getOrElse { AppResult.Error(it.message ?: "download") }
            when (res) {
                is AppResult.Success -> {
                    val verified = res.data
                    _state.value = UpdateState.ReadyToInstall(verified.file)
                    val again = withContext(Dispatchers.IO) { runCatching { sha256Of(verified.file) }.getOrNull() }
                    if (again == null || !again.equals(verified.sha256, ignoreCase = true)) {
                        _state.value = UpdateState.Error("Pruefsumme vor Installation abweichend")
                    } else {
                        install(verified.file)
                    }
                }
                is AppResult.Error -> _state.value = UpdateState.Error(res.message)
            }
        }
    }

    private fun createPrivateTempDir(): File {
        val posix = java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix")
        val path = if (posix) {
            java.nio.file.Files.createTempDirectory(
                "c0re-update-",
                java.nio.file.attribute.PosixFilePermissions.asFileAttribute(
                    java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"),
                ),
            )
        } else {
            java.nio.file.Files.createTempDirectory("c0re-update-")
        }
        return path.toFile()
    }

    private fun sha256Of(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun openReleasePage(release: AvailableRelease) {
        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(release.htmlUrl)) }
    }

    fun installCommand(file: File): List<String>? = when (packageKind) {
        PackageKind.LINUX_DEB -> listOf("apt-get", "install", "-y", "--allow-downgrades", file.path)
        PackageKind.LINUX_ARCH -> listOf("pacman", "-U", "--noconfirm", file.path)
        else -> null
    }

    private suspend fun install(file: File) {
        withContext(Dispatchers.IO) {
            installer?.let { run ->
                _state.value = UpdateState.Installing
                val code = runCatching { run(file, packageKind) }.getOrElse { -1 }
                _state.value = if (code == 0) UpdateState.Installed else UpdateState.Error("installer ($code)")
                return@withContext
            }
            if (packageKind == PackageKind.WINDOWS_MSI) {
                _state.value = UpdateState.Installing
                val ok = runCatching {
                    ProcessBuilder("msiexec", "/i", file.path, "/passive", "/norestart").start()
                }.isSuccess
                if (ok) onExitRequested() else _state.value = UpdateState.Error("msiexec")
                return@withContext
            }
            val cmd = installCommand(file) ?: return@withContext
            val hasPkexec = probe.commandSucceeds("sh", "-c", "command -v pkexec")
            if (!hasPkexec) {
                _state.value = UpdateState.ManualCommand("sudo " + cmd.joinToString(" ") { quote(it) })
                return@withContext
            }
            _state.value = UpdateState.Installing
            val code = runCatching {
                ProcessBuilder(listOf("pkexec") + cmd).redirectErrorStream(true).start()
                    .also { it.inputStream.readBytes() }.waitFor()
            }.getOrElse { -1 }
            _state.value = if (code == 0) UpdateState.Installed else UpdateState.Error("pkexec ($code)")
        }
    }

    fun restart() {
        runCatching { ProcessBuilder("/usr/bin/c0replayer").start() }
        onExitRequested()
    }

    private fun quote(s: String) = if (s.any { it.isWhitespace() || it == '"' }) "\"" + s.replace("\"", "\\\"") + "\"" else s

    companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000

        /** System-Property fuer Tests: alternative API-Basis, nur 127.0.0.1/localhost wirksam. */
        const val API_PROPERTY = "c0re.updateApi"

        fun defaultChecker(graph: AppGraph): UpdateChecker {
            val json = C0reNetworkJson.default
            val local = UpdateChecker.localApiBaseOrNull(System.getProperty(API_PROPERTY))
            return if (local != null) UpdateChecker.withApiBase(graph.okHttp, json, local)
            else UpdateChecker(graph.okHttp, json)
        }
    }
}
