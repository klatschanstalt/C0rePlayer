package com.c0replayer.desktop.external

import com.c0replayer.core.common.url.ExternalPlaybackUrls
import com.c0replayer.desktop.app.DesktopSettings

/**
 * Übergabe einer Stream-URL an einen externen Player. Nur mit ausdruecklicher Einwilligung des Nutzers
 * (Dialog [ExternalPlayerConsentDialog]); die URL wird nie geloggt.
 *
 * Ablauf: [offer] liefert [OfferResult.Ready]; die UI zeigt den Dialog (falls [OfferResult.Ready.needsConsent])
 * und ruft bei Bestaetigung [launch] auf.
 */
class ExternalPlayerLauncher(
    private val settings: DesktopSettings,
    private val system: ExternalPlayerSystem = JvmExternalPlayerSystem,
) {
    sealed interface OfferResult {
        /**
         * Startbereit. [credentialsWarning] = URL enthält Zugangsdaten. [needsConsent] ist `false` nur, wenn der
         * Nutzer für diese Sitzung nicht mehr fragen lassen will und die URL keine Zugangsdaten enthält.
         */
        data class Ready(
            val player: ExternalPlayer,
            val url: String,
            val headers: Map<String, String>,
            val credentialsWarning: Boolean,
            val needsConsent: Boolean,
        ) : OfferResult {
            // Die URL darf nie in Logs/Fehlermeldungen landen.
            override fun toString(): String = "Ready(player=${player.name}, credentialsWarning=$credentialsWarning)"
        }

        /** Kein externer Player erkannt oder konfiguriert. */
        data object NoPlayer : OfferResult

        /** URL ist für die Übergabe nicht zulässig (Schema, Argument-Injection). */
        data object InvalidUrl : OfferResult
    }

    @Volatile private var detected: List<ExternalPlayer>? = null
    @Volatile private var sessionConsent = false

    /** Soll bei nicht abspielbaren Streams ein externer Player angeboten werden (Einstellung, Standard aus)? */
    val offerOnPlaybackError: Boolean get() = settings.externalPlayerOffer

    /** Erkannte und benutzerdefinierte Player. Fuehrt ggf. Hilfsprozesse aus: nicht auf dem UI-Thread aufrufen. */
    fun players(refresh: Boolean = false): List<ExternalPlayer> {
        val base = detected.takeUnless { refresh } ?: ExternalPlayerDetector.detect(system).also { detected = it }
        val custom = settings.externalPlayerCustomPaths.mapNotNull { ExternalPlayerCommand.customPlayer(it, system) }
        return (base + custom).distinctBy { it.id }
    }

    /** Standard-Player gemäß Einstellung, sonst der erste erkannte. */
    fun defaultPlayer(): ExternalPlayer? {
        val all = players()
        return all.firstOrNull { it.id == settings.externalPlayerDefault } ?: all.firstOrNull()
    }

    /** Bereitet die Übergabe vor (blockierend wegen der Erkennung; auf einem IO-Thread aufrufen). */
    fun offer(url: String, headers: Map<String, String> = emptyMap()): OfferResult {
        if (!ExternalPlaybackUrls.isLaunchable(url)) return OfferResult.InvalidUrl
        val player = defaultPlayer() ?: return OfferResult.NoPlayer
        val credentials = ExternalPlaybackUrls.containsCredentials(url)
        return OfferResult.Ready(player, url, headers, credentials, needsConsent = credentials || !sessionConsent)
    }

    /** Nach der Einwilligung: startet den Player. [dontAskAgainThisSession] merkt sich die Wahl nur im Speicher. */
    fun launch(ready: OfferResult.Ready, dontAskAgainThisSession: Boolean = false): Result<Unit> {
        if (dontAskAgainThisSession) sessionConsent = true
        val command = ExternalPlayerCommand.build(ready.player, ready.url, ready.headers).getOrElse { return Result.failure(it) }
        return try {
            system.start(command)
            Result.success(Unit)
        } catch (e: Exception) {
            // Meldung bewusst ohne Kommandozeile/URL.
            Result.failure(IllegalStateException("External player could not be started (${e.javaClass.simpleName})"))
        }
    }

    fun setDefault(player: ExternalPlayer?) {
        settings.externalPlayerDefault = player?.id
    }

    /** Fuegt einen benutzerdefinierten Player hinzu; `null`, wenn der Pfad keine ausführbare Datei ist. */
    fun addCustom(path: String): ExternalPlayer? {
        val player = ExternalPlayerCommand.customPlayer(path, system) ?: return null
        settings.externalPlayerCustomPaths = settings.externalPlayerCustomPaths + player.executable
        return player
    }

    fun removeCustom(player: ExternalPlayer) {
        settings.externalPlayerCustomPaths = settings.externalPlayerCustomPaths.filterNot { it == player.executable }
        if (settings.externalPlayerDefault == player.id) settings.externalPlayerDefault = null
    }

    fun setOfferOnPlaybackError(enabled: Boolean) {
        settings.externalPlayerOffer = enabled
    }
}
