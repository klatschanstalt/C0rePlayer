package com.c0replayer.feature.settings.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow

/** Ergebnis einer PackageInstaller-Session. */
internal data class InstallResult(val status: Int, val message: String?)

/** Brücke Receiver -> [AppUpdater] (der Receiver ist nicht Hilt-injiziert). */
internal object InstallResultBus {
    val events = MutableSharedFlow<InstallResult>(extraBufferCapacity = 4)
}

/** Nicht exportierter Callback der PackageInstaller-Session (im Manifest von :app-mobile registriert). */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            if (confirm != null) {
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        InstallResultBus.events.tryEmit(InstallResult(status, message))
    }

    companion object {
        const val ACTION = "com.c0replayer.mobile.action.UPDATE_INSTALL_RESULT"
    }
}
