package com.c0replayer.mobile.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.net.LocalNetworkGate
import com.c0replayer.core.common.net.LocalNetworkPolicy
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Sichtbarer Dialogzustand der Local-Network-Abfrage. */
enum class LocalNetworkPrompt { EXPLAIN, DENIED }

/**
 * Zentrale, Activity-gebundene Steuerung der Android-17-Berechtigung ACCESS_LOCAL_NETWORK.
 * Die Activity registriert den Launcher ([attach]) und leitet das Ergebnis an [onPermissionResult]; auf API < 37
 * ist der Zugriff immer gewaehrt ([status] = null). Dialoge rendert [LocalNetworkDialogs].
 */
@Singleton
class LocalNetworkPermissionController @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocalNetworkGate {
    private val sdk = Build.VERSION.SDK_INT
    private val _status = MutableStateFlow(computeStatus())
    override val status: StateFlow<Boolean?> = _status.asStateFlow()

    private val _prompt = MutableStateFlow<LocalNetworkPrompt?>(null)
    val prompt: StateFlow<LocalNetworkPrompt?> = _prompt.asStateFlow()

    private val mutex = Mutex()
    private var launcher: (() -> Unit)? = null
    private var pending: CompletableDeferred<Boolean>? = null

    private fun systemGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, LocalNetworkPolicy.PERMISSION) == PackageManager.PERMISSION_GRANTED

    private fun computeStatus(): Boolean? =
        if (LocalNetworkPolicy.isEnforced(sdk)) systemGranted() else null

    private fun isGrantedNow(): Boolean = LocalNetworkPolicy.isGranted(sdk, systemGranted())

    /** Beim Zurueckkehren in die App (z. B. aus den Einstellungen) aufrufen. */
    fun refresh() { _status.value = computeStatus() }

    fun attach(launch: () -> Unit) { launcher = launch }

    fun detach() {
        launcher = null
        finish(false)
    }

    fun onPermissionResult(granted: Boolean) {
        refresh()
        if (!granted) _prompt.value = LocalNetworkPrompt.DENIED
        pending?.complete(granted)
        pending = null
        if (granted) _prompt.value = null
    }

    fun onExplainConfirmed() {
        val l = launcher
        if (l == null) finish(false) else {
            _prompt.value = null
            l()
        }
    }

    fun onExplainDismissed() = finish(false)

    fun dismissDenied() { _prompt.value = null }

    private fun finish(result: Boolean) {
        _prompt.value = null
        pending?.complete(result)
        pending = null
    }

    override suspend fun ensureGranted(): Boolean {
        if (isGrantedNow()) return true
        return mutex.withLock {
            refresh()
            if (isGrantedNow()) return@withLock true
            val deferred = CompletableDeferred<Boolean>()
            pending = deferred
            _prompt.value = LocalNetworkPrompt.EXPLAIN
            deferred.await()
        }
    }

    override suspend fun ensureFor(url: String): Boolean =
        if (LocalNetworkPolicy.needsPermission(sdk, url, systemGranted())) ensureGranted() else true

    override fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    override fun mapError(url: String, t: Throwable): AppError? =
        LocalNetworkPolicy.mapError(sdk, url, systemGranted(), t)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocalNetworkModule {
    @Binds
    abstract fun bindGate(impl: LocalNetworkPermissionController): LocalNetworkGate
}
