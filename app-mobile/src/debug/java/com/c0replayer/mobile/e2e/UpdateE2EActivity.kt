package com.c0replayer.mobile.e2e

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.c0replayer.feature.settings.update.AppUpdater
import com.c0replayer.feature.settings.update.UpdateStatus
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Debug-only Auslöser des Updater-Ende-zu-Ende-Tests: prüft manuell auf Updates und startet bei verfügbarer neuerer
 * Version Download + Installation. Fortschritt als `E2E_STATUS ...` im logcat (Tag [TAG]). Bleibt offen, damit die
 * Systembestätigung des PackageInstallers aus dem Vordergrund startet.
 */
@AndroidEntryPoint
class UpdateE2EActivity : ComponentActivity() {
    @Inject lateinit var updater: AppUpdater

    private var installTriggered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            updater.status.collect { status ->
                Log.i(TAG, "E2E_STATUS ${describe(status)}")
                if (status is UpdateStatus.Available && !installTriggered) {
                    installTriggered = true
                    updater.downloadAndInstall()
                }
            }
        }
        updater.check(manual = true)
    }

    private fun describe(s: UpdateStatus): String = when (s) {
        is UpdateStatus.Available -> "Available ${s.release.version}"
        is UpdateStatus.Downloading -> "Downloading"
        is UpdateStatus.ReadyToInstall -> "ReadyToInstall"
        is UpdateStatus.Installing -> "Installing"
        is UpdateStatus.Error -> "Error ${s.message}"
        is UpdateStatus.NeedsInstallPermission -> "NeedsInstallPermission"
        is UpdateStatus.Unsupported -> "Unsupported"
        UpdateStatus.Idle -> "Idle"
        UpdateStatus.Checking -> "Checking"
        UpdateStatus.UpToDate -> "UpToDate"
    }

    companion object {
        const val TAG = "C0reUpdateE2E"
    }
}
