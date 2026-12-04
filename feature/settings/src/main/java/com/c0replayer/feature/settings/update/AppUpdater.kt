package com.c0replayer.feature.settings.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.network.update.AvailableRelease
import com.c0replayer.core.network.update.UpdateChecker
import com.c0replayer.core.network.update.UpdateDownloader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand des In-App-Updaters. */
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val release: AvailableRelease) : UpdateStatus
    /** [progress] 0..1, oder negativ, wenn die Gesamtgröße unbekannt ist. */
    data class Downloading(val release: AvailableRelease, val progress: Float) : UpdateStatus
    data class ReadyToInstall(val release: AvailableRelease) : UpdateStatus
    data class Installing(val release: AvailableRelease) : UpdateStatus
    /** Die Berechtigung "Unbekannte Apps installieren" fehlt; Systemeinstellung wurde geöffnet. */
    data class NeedsInstallPermission(val release: AvailableRelease) : UpdateStatus
    data class Error(val message: String, val release: AvailableRelease? = null) : UpdateStatus
    /** Store-Installation: Updates kommen über den Store ([store] = Installer-Paket). */
    data class Unsupported(val store: String?) : UpdateStatus
}

/**
 * Updater für Installationen außerhalb von Stores (GitHub-APK). Prüft die neueste Version, lädt das variantenpassende
 * APK (SHA-256-geprüft) und installiert es über eine [PackageInstaller]-Session mit Systembestätigung.
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val buildInfo: AppBuildInfo,
    private val checker: UpdateChecker,
    private val downloader: UpdateDownloader,
    private val preferences: UserPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _status = MutableStateFlow<UpdateStatus>(initialStatus())
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()
    private var job: Job? = null

    val currentVersion: String get() = buildInfo.versionName

    init {
        scope.launch {
            InstallResultBus.events.collect { result -> onInstallResult(result) }
        }
    }

    private fun installer(): String? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    private fun initialStatus(): UpdateStatus {
        val installer = installer()
        return if (UpdatePolicy.isStoreInstall(installer)) UpdateStatus.Unsupported(installer) else UpdateStatus.Idle
    }

    val isSupported: Boolean get() = _status.value !is UpdateStatus.Unsupported

    /** Sucht nach einem Update. [manual] = false: nur, wenn Schalter an und die letzte Prüfung über 24 h her ist. */
    fun check(manual: Boolean) {
        if (!isSupported) return
        val busy = _status.value
        if (busy is UpdateStatus.Checking || busy is UpdateStatus.Downloading || busy is UpdateStatus.Installing) return
        job = scope.launch {
            val prefs = preferences.preferences.first()
            val now = System.currentTimeMillis()
            if (!manual && !UpdatePolicy.isAutoCheckDue(prefs.autoUpdateCheck, prefs.lastUpdateCheckMillis, now)) return@launch
            if (manual) _status.value = UpdateStatus.Checking
            when (val result = checker.latest()) {
                is AppResult.Success -> {
                    preferences.update { it.copy(lastUpdateCheckMillis = now) }
                    val release = result.data
                    _status.value = if (UpdateChecker.isNewer(UpdatePolicy.cleanVersion(buildInfo.versionName), release.version)) {
                        UpdateStatus.Available(release)
                    } else {
                        UpdateStatus.UpToDate
                    }
                }
                is AppResult.Error -> _status.value = if (manual) UpdateStatus.Error(result.message) else UpdateStatus.Idle
            }
        }
    }

    /** Lädt das APK zur [UpdateStatus.Available]-Version und startet die Installation. */
    fun downloadAndInstall() {
        val release = when (val s = _status.value) {
            is UpdateStatus.Available -> s.release
            is UpdateStatus.NeedsInstallPermission -> s.release
            is UpdateStatus.Error -> s.release
            else -> null
        } ?: return
        if (!context.packageManager.canRequestPackageInstalls()) {
            _status.value = UpdateStatus.NeedsInstallPermission(release)
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return
        }
        job = scope.launch {
            val assetName = UpdatePolicy.assetName(buildInfo.distribution)
            _status.value = UpdateStatus.Downloading(release, -1f)
            val dir = File(context.cacheDir, "updates")
            val target = withContext(Dispatchers.IO) {
                dir.deleteRecursively()
                dir.mkdirs()
                File(dir, assetName)
            }
            val result = downloader.download(release, assetName, target) { done, total ->
                if (total > 0) _status.value = UpdateStatus.Downloading(release, (done.toFloat() / total).coerceIn(0f, 1f))
            }
            when (result) {
                is AppResult.Success -> {
                    _status.value = UpdateStatus.ReadyToInstall(release)
                    install(result.data, release)
                }
                is AppResult.Error -> _status.value = UpdateStatus.Error(result.message, release)
            }
        }
    }

    private suspend fun install(apk: File, release: AvailableRelease) {
        _status.value = UpdateStatus.Installing(release)
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                    .apply { setSize(apk.length()) }
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    apk.inputStream().use { input ->
                        session.openWrite("c0replayer-update.apk", 0, apk.length()).use { out ->
                            input.copyTo(out)
                            session.fsync(out)
                        }
                    }
                    val callback = Intent(InstallResultReceiver.ACTION)
                        .setPackage(context.packageName)
                        .setClass(context, InstallResultReceiver::class.java)
                    val pending = PendingIntent.getBroadcast(
                        context, id, callback,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    )
                    session.commit(pending.intentSender)
                }
            }.isSuccess
        }
        if (!ok) _status.value = UpdateStatus.Error("Install session failed", release)
    }

    private fun onInstallResult(result: InstallResult) {
        val release = (_status.value as? UpdateStatus.Installing)?.release
        when (result.status) {
            PackageInstaller.STATUS_SUCCESS -> _status.value = UpdateStatus.Idle
            PackageInstaller.STATUS_PENDING_USER_ACTION -> Unit // Bestätigungsdialog wurde vom Receiver gestartet.
            else -> if (release != null) _status.value = UpdateStatus.Error(result.message ?: "Install failed (${result.status})", release)
        }
    }

    /** Zurück in den Ruhezustand (Dialog "Später", Fehler quittiert). */
    fun dismiss() {
        val s = _status.value
        if (s is UpdateStatus.Available || s is UpdateStatus.Error || s is UpdateStatus.NeedsInstallPermission) _status.value = UpdateStatus.Idle
    }

    suspend fun setAutoCheck(enabled: Boolean) = preferences.update { it.copy(autoUpdateCheck = enabled) }
}
