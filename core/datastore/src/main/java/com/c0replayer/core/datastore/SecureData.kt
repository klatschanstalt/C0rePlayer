package com.c0replayer.core.datastore

import com.c0replayer.core.datastore.crypto.PinHash
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.SourceCredentials
import kotlinx.serialization.Serializable

/** Geheime Daten. Werden vollständig AES-GCM-verschlüsselt persistiert. */
@Serializable
data class SecureData(
    val credentials: Map<Long, SourceCredentials> = emptyMap(),
    /** Vollstaendige Playlist-/EPG-URLs je Quelle (koennen Zugangsdaten enthalten; Room haelt nur bereinigte Anzeige-URLs). Neu, daher mit Default. */
    val sourceUrls: Map<Long, SourceUrlSecrets> = emptyMap(),
    val parentalPin: PinHash? = null,
    val failedPinAttempts: Int = 0,
    /** Wanduhr-Zeitpunkt des Sperrendes - nur zur Anzeige bzw. fuer Altbestaende ohne Monotonie-Felder. */
    val pinLockedUntil: Long = 0,
    /** Beginn der aktuellen Sperre in elapsedRealtime (monoton, nicht ueber die Uhr verstellbar). */
    val pinLockStartElapsed: Long = 0,
    /** Dauer der aktuellen Sperre; 0 = keine (monotone) Sperre aktiv. */
    val pinLockDurationMs: Long = 0,
    /** Boot-Zaehler beim Sperrbeginn; abweichender Wert = Neustart, die Sperre beginnt dann erneut. */
    val pinLockBootCount: Int = BootClock.UNKNOWN_BOOT_COUNT,
    /** Grob geschaetzter Boot-Zeitpunkt (Wanduhr - elapsedRealtime), Fallback ohne Boot-Zaehler. */
    val pinLockBootWallMs: Long = 0,
    val openSubtitlesApiKey: String? = null,
    val openSubtitlesUsername: String? = null,
    val openSubtitlesPassword: String? = null,
    val traktClientId: String? = null,
    val traktClientSecret: String? = null,
    val traktTokens: TraktTokens? = null,
) {
    override fun toString(): String = "SecureData(***)"
}

/** Vollstaendige (ggf. geheimnistragende) URLs einer Quelle; `null` = in Room steht die echte URL. */
@Serializable
data class SourceUrlSecrets(val url: String? = null, val epgUrl: String? = null) {
    override fun toString(): String = "SourceUrlSecrets(***)"
}

@Serializable
data class TraktTokens(val accessToken: String, val refreshToken: String, val expiresAtMs: Long) {
    override fun toString(): String = "TraktTokens(***)"
}

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Intervall des automatischen Hintergrund-Abgleichs aller Quellen. */
@Serializable
enum class SyncInterval(val hours: Long) { OFF(0), H6(6), H12(12), H24(24) }

/** Nicht geheime, aber ebenfalls verschlüsselt gespeicherte Benutzer-Präferenzen. */
@Serializable
data class UserPreferences(
    val player: PlayerSettings = PlayerSettings(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Standard: Markenpalette „C0re Glass“; Dynamic Color (Android 12+) ist optional. */
    val dynamicColor: Boolean = false,
    /** Reines Schwarz für OLED-Displays im Dark Mode. */
    val oledBlack: Boolean = false,
    /** Glaseffekte (Hintergrundunschärfe); auf schwachen Geräten greift unabhängig davon der Fallback. */
    val glassEffects: Boolean = true,
    val remindersEnabled: Boolean = true,
    val reminderLeadMinutes: Int = 5,
    val hideLockedCategories: Boolean = false,
    val epgDaysToKeep: Int = 7,
    val backgroundSync: SyncInterval = SyncInterval.H12,
    val syncWifiOnly: Boolean = false,
    val lastSearchQueries: List<String> = emptyList(),
    /** Blendet fortgeschrittene Einstellungen (Puffer, Decoder, Tunneling, User-Agent …) ein. Neu, daher mit Default. */
    val expertMode: Boolean = false,
    /** Aktives Profil (v3, Standardprofil = 1). Neu, daher mit Default. */
    val activeProfileId: Long = 1L,
    /** Aktive Quelle/Playlist; 0 = alle Quellen. Neu, daher mit Default. */
    val activeSourceId: Long = 0L,
    /** Fortschritts-Marker des Backup-Restores (true = unterbrochener Restore, beim Start Rollback). Neu, daher mit Default. */
    val restoreInProgress: Boolean = false,
    /** Automatisch (höchstens alle 24 h) nach App-Updates suchen; nur für Nicht-Store-Installationen wirksam. Neu, daher mit Default. */
    val autoUpdateCheck: Boolean = true,
    /** Zeitpunkt (epoch ms) der letzten erfolgreichen Update-Prüfung. Neu, daher mit Default. */
    val lastUpdateCheckMillis: Long = 0L,
    /** Globale User-Agent-Fallback-Liste für Quellen ohne eigene Liste; leer = C0rePlayer-Standard. Neu, daher mit Default. */
    val defaultUserAgents: List<String> = emptyList(),
)
