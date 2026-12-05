package com.c0replayer.core.player.cast

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Gründe, warum ein Inhalt nicht auf das Cast-Gerät übertragen werden konnte (Lokalisierung in der UI). */
enum class CastError {
    /** MPEG-TS bzw. Live-Stream ohne erkennbares Format – vom Default Media Receiver nicht abspielbar. */
    UNSUPPORTED_FORMAT,

    /** Übergabe an das Cast-Gerät ist fehlgeschlagen (z. B. Sitzung während der Übergabe getrennt). */
    TRANSFER_FAILED,

    /** Stream braucht User-Agent/Referrer, das lokale Header-Relay konnte aber nicht starten (kein WLAN/LAN). */
    RELAY_UNAVAILABLE,
}

/** Ein auswählbares Cast-Ziel (anbieterneutral, ohne Google-Typen). */
data class CastRoute(val id: String, val name: String, val description: String? = null)

/**
 * Anbieterneutrale Cast-Schnittstelle. `:core:player` und die UI kennen nur diese Schnittstelle; die
 * Google-Cast-Implementierung liegt in `:core:cast` und wird von `:app-mobile` gebunden. [NoOpCastController]
 * ist der Standard ohne Cast (Tests, Vorschauen).
 *
 * Alle Methoden außer den Flows gehören auf den Main-Thread.
 */
interface CastController {
    /** `true`, sobald Cast initialisiert wurde und Geräte gesucht werden können. */
    val isAvailable: StateFlow<Boolean>

    /** `true`, solange eine Cast-Sitzung besteht. */
    val isCasting: StateFlow<Boolean>

    /** Letzter Cast-Fehler; die UI quittiert ihn mit [clearError]. */
    val lastError: StateFlow<CastError?>

    /** Aktuell gefundene Cast-Ziele (nur gefüllt, solange [startDiscovery] aktiv ist). */
    val routes: StateFlow<List<CastRoute>>

    /** Initialisiert den Cast-Stack (idempotent). */
    fun initialize()

    fun clearError()

    /** Startet die aktive Gerätesuche (für den Auswahldialog). */
    fun startDiscovery()

    fun stopDiscovery()

    /** Verbindet mit dem Ziel [routeId] aus [routes]. */
    fun selectRoute(routeId: String)

    /** Name des verbundenen Ziels, sonst `null`. */
    fun connectedRouteName(): String?

    /** Beendet die aktuelle Cast-Sitzung. */
    fun stopCasting()

    fun release()
}

/** Standard ohne Cast (Tests, Vorschauen): nie verfügbar, alle Aktionen sind wirkungslos. */
object NoOpCastController : CastController {
    private val availableFlow = MutableStateFlow(false).asStateFlow()
    private val castingFlow = MutableStateFlow(false).asStateFlow()
    private val errorFlow = MutableStateFlow<CastError?>(null).asStateFlow()
    private val routesFlow = MutableStateFlow<List<CastRoute>>(emptyList()).asStateFlow()

    override val isAvailable: StateFlow<Boolean> = availableFlow
    override val isCasting: StateFlow<Boolean> = castingFlow
    override val lastError: StateFlow<CastError?> = errorFlow
    override val routes: StateFlow<List<CastRoute>> = routesFlow

    override fun initialize() = Unit
    override fun clearError() = Unit
    override fun startDiscovery() = Unit
    override fun stopDiscovery() = Unit
    override fun selectRoute(routeId: String) = Unit
    override fun connectedRouteName(): String? = null
    override fun stopCasting() = Unit
    override fun release() = Unit
}
