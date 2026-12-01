package com.c0replayer.core.common.net

import com.c0replayer.core.common.AppError
import java.net.ConnectException
import java.net.SocketTimeoutException

/** Android-17-Regeln fuer den Zugriff auf das lokale Netz (reine Logik, JVM-testbar). */
object LocalNetworkPolicy {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    const val ENFORCED_FROM_SDK = 37

    /** Fester Fehlertext; die UI ersetzt ihn durch eine uebersetzte Ressource. */
    const val DENIED_MESSAGE = "Zugriff auf lokales Netzwerk nicht erlaubt"

    fun isEnforced(sdkInt: Int): Boolean = sdkInt >= ENFORCED_FROM_SDK

    /** Auf API < 37 immer gewaehrt, sonst gemaess Laufzeit-Permission. */
    fun isGranted(sdkInt: Int, permissionGranted: Boolean): Boolean = !isEnforced(sdkInt) || permissionGranted

    fun needsPermission(sdkInt: Int, url: String, permissionGranted: Boolean): Boolean =
        !isGranted(sdkInt, permissionGranted) && LocalNetworkAddress.isLocalUrl(url)

    /** Liefert [DENIED_MESSAGE]-Fehler, wenn [t] bei lokalem Ziel ohne Berechtigung (EPERM/Timeout) auftrat, sonst null. */
    fun mapError(sdkInt: Int, url: String, permissionGranted: Boolean, t: Throwable): AppError? {
        if (!needsPermission(sdkInt, url, permissionGranted)) return null
        val chain = generateSequence(t) { it.cause }.take(8).toList()
        val hit = chain.any {
            it is SocketTimeoutException || it is ConnectException ||
                it.message?.let { m -> m.contains("EPERM") || m.contains("Operation not permitted", ignoreCase = true) } == true
        }
        return if (hit) AppError.Network(DENIED_MESSAGE, t) else null
    }
}

/** Zentraler Zugang zur Local-Network-Berechtigung (Implementierung in :app-mobile). */
interface LocalNetworkGate {
    /** `null` = nicht relevant (API < 37), sonst gewaehrt/nicht gewaehrt. */
    val status: kotlinx.coroutines.flow.StateFlow<Boolean?>

    /** Fragt bei Bedarf (Erklaerdialog, dann System-Dialog) und liefert, ob der Zugriff erlaubt ist. */
    suspend fun ensureGranted(): Boolean

    /** [ensureGranted] nur, wenn [url] ein lokales Ziel ist; sonst `true`. */
    suspend fun ensureFor(url: String): Boolean

    fun openAppSettings()

    /** Fehlermeldung bei lokalem Ziel ohne Berechtigung, sonst null. */
    fun mapError(url: String, t: Throwable): AppError?
}
