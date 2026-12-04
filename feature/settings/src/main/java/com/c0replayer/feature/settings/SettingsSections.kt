package com.c0replayer.feature.settings

import android.os.Build
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences

/** Bereiche der Einstellungen; jeder Bereich hat eine eigene Unterseite. Reihenfolge = Übersicht. */
enum class SettingsSection {
    APPEARANCE,
    PLAYBACK,
    SUBTITLES,
    SOURCES,
    EPG_SYNC,
    PARENTAL,
    PROFILES,
    SERVICES,
    STORAGE,
    ADVANCED,
    ABOUT,
}

/** Einzelne Optionen. Jede angezeigte Option wirkt tatsächlich (Verwendung jeweils im Kommentar). */
enum class SettingKey {
    // Erscheinungsbild – MainActivity → C0reTheme
    THEME,
    DYNAMIC_COLOR,
    OLED_BLACK,
    GLASS_EFFECTS,

    // Wiedergabe – PlayerFactory / C0rePlayerManager / PipController / Player-UI
    AUTO_PIP,
    BACKGROUND_PLAYBACK,
    SEEK_STEP,
    PREFERRED_AUDIO,
    SMART_RECONNECT,
    NIGHT_MODE,
    LOUDNESS_NORMALIZATION,
    DIALOG_BOOST,
    CHANNEL_LAYOUT,
    EXTERNAL_PLAYER_OFFER,

    // Untertitel – PlayerFactory (Sprache, an/aus) und VideoSurface (Stil)
    SUBTITLES_ENABLED,
    PREFERRED_SUBTITLES,
    SUBTITLE_SIZE,
    SUBTITLE_BACKGROUND,
    SUBTITLE_OUTLINE,
    SUBTITLE_POSITION,
    FORCED_SUBTITLES,

    // Quellen
    SOURCE_LIST,
    ADD_SOURCE,
    SYNC_ALL,
    MANAGE_CATEGORIES,

    // EPG & Sync – SyncScheduler, SourceSyncRepository, ReminderScheduler/ReminderWorker
    BACKGROUND_SYNC,
    WIFI_ONLY,
    EPG_OFFSET,
    EPG_KEEP,
    REMINDERS,
    REMINDER_LEAD,

    // Kindersicherung
    PARENTAL_PIN,
    HIDE_LOCKED_CATEGORIES,
    UNLOCK_LOCKED_CATEGORIES,

    // Profile – ProfileRepository (aktives Profil in UserPreferences.activeProfileId)
    PROFILE_LIST,
    ADD_PROFILE,

    // Dienste
    OPENSUBTITLES,
    TRAKT,

    // Speicher & Cache
    DOWNLOADS,
    CLEAR_IMAGE_CACHE,
    CLEAR_EPG,
    BACKUP_EXPORT,
    BACKUP_IMPORT,

    // Erweitert / Experte – nur mit Expertenmodus (außer dem Schalter selbst)
    EXPERT_MODE,
    DECODER,
    BUFFER,
    TUNNELING,
    FRAME_RATE,
    MAX_RECONNECTS,

    // Diagnose / Über
    APP_INFO,
    DEVICE_INFO,
    CRASH_REPORT,
    ABOUT_TEXT,
}

/**
 * Welche Optionen in [section] sichtbar sind. Reine Funktion (JVM-testbar):
 * - Dynamic Color erst ab Android 12 (API 31), weil es darunter wirkungslos wäre,
 * - OLED-Schwarz nicht im festen Hell-Modus (wirkt nur im Dunkelmodus),
 * - abhängige Optionen nur, wenn ihre Voraussetzung aktiv ist (WLAN-only, Vorlaufzeit, Reconnect-Versuche, Untertitel-Stil),
 * - fortgeschrittene Optionen (Decoder, Puffer, Tunneling, Reconnect-Versuche) nur im Expertenmodus.
 */
fun visibleSettings(
    section: SettingsSection,
    prefs: UserPreferences,
    sourceCount: Int,
    sdkInt: Int = Build.VERSION.SDK_INT,
    isPinSet: Boolean = true,
): List<SettingKey> = buildList {
    val player = prefs.player
    when (section) {
        SettingsSection.APPEARANCE -> {
            add(SettingKey.THEME)
            if (sdkInt >= Build.VERSION_CODES.S) add(SettingKey.DYNAMIC_COLOR)
            if (prefs.themeMode != ThemeMode.LIGHT) add(SettingKey.OLED_BLACK)
            add(SettingKey.GLASS_EFFECTS)
        }
        SettingsSection.PLAYBACK -> {
            add(SettingKey.AUTO_PIP)
            add(SettingKey.BACKGROUND_PLAYBACK)
            add(SettingKey.SEEK_STEP)
            add(SettingKey.PREFERRED_AUDIO)
            add(SettingKey.SMART_RECONNECT)
            add(SettingKey.NIGHT_MODE)
            add(SettingKey.LOUDNESS_NORMALIZATION)
            add(SettingKey.DIALOG_BOOST)
            add(SettingKey.CHANNEL_LAYOUT)
            add(SettingKey.EXTERNAL_PLAYER_OFFER)
        }
        SettingsSection.SUBTITLES -> {
            add(SettingKey.SUBTITLES_ENABLED)
            add(SettingKey.PREFERRED_SUBTITLES)
            add(SettingKey.FORCED_SUBTITLES)
            if (player.subtitlesEnabled) {
                add(SettingKey.SUBTITLE_SIZE)
                add(SettingKey.SUBTITLE_BACKGROUND)
                add(SettingKey.SUBTITLE_OUTLINE)
                add(SettingKey.SUBTITLE_POSITION)
            }
        }
        SettingsSection.SOURCES -> {
            add(SettingKey.SOURCE_LIST)
            add(SettingKey.ADD_SOURCE)
            if (sourceCount > 1) add(SettingKey.SYNC_ALL)
            add(SettingKey.MANAGE_CATEGORIES)
        }
        SettingsSection.EPG_SYNC -> {
            add(SettingKey.BACKGROUND_SYNC)
            if (prefs.backgroundSync != SyncInterval.OFF) add(SettingKey.WIFI_ONLY)
            add(SettingKey.EPG_OFFSET)
            add(SettingKey.EPG_KEEP)
            add(SettingKey.REMINDERS)
            if (prefs.remindersEnabled) add(SettingKey.REMINDER_LEAD)
        }
        SettingsSection.PARENTAL -> {
            add(SettingKey.PARENTAL_PIN)
            // Ausblenden und Sitzungs-Entsperrung setzen eine PIN voraus (wie auf dem Desktop).
            if (isPinSet) {
                add(SettingKey.HIDE_LOCKED_CATEGORIES)
                if (prefs.hideLockedCategories) add(SettingKey.UNLOCK_LOCKED_CATEGORIES)
            }
        }
        SettingsSection.PROFILES -> {
            add(SettingKey.PROFILE_LIST)
            add(SettingKey.ADD_PROFILE)
        }
        SettingsSection.SERVICES -> {
            add(SettingKey.OPENSUBTITLES)
            add(SettingKey.TRAKT)
        }
        SettingsSection.STORAGE -> {
            add(SettingKey.DOWNLOADS)
            add(SettingKey.CLEAR_IMAGE_CACHE)
            add(SettingKey.CLEAR_EPG)
            add(SettingKey.BACKUP_EXPORT)
            add(SettingKey.BACKUP_IMPORT)
        }
        SettingsSection.ADVANCED -> {
            add(SettingKey.EXPERT_MODE)
            if (prefs.expertMode) {
                add(SettingKey.DECODER)
                add(SettingKey.BUFFER)
                add(SettingKey.TUNNELING)
                add(SettingKey.FRAME_RATE)
                if (player.smartReconnect) add(SettingKey.MAX_RECONNECTS)
            }
        }
        SettingsSection.ABOUT -> {
            add(SettingKey.APP_INFO)
            add(SettingKey.DEVICE_INFO)
            add(SettingKey.CRASH_REPORT)
            add(SettingKey.ABOUT_TEXT)
        }
    }
}

/** Der User-Agent im Quellen-Editor ist eine Expertenoption – außer, er ist bereits gesetzt (dann nie verstecken). */
fun showSourceUserAgent(expertMode: Boolean, currentUserAgent: String): Boolean = expertMode || currentUserAgent.isNotBlank()

/** Zweispaltiges Layout (Bereichsliste links, Unterseite rechts) ab dieser Breite (Material „expanded“). */
const val SETTINGS_TWO_PANE_MIN_WIDTH_DP = 840

/** Optionen, die immer eine eigene Glas-Gruppe bilden (Theme-Kacheln, Listen, Experten-Schalter). */
private val STANDALONE_KEYS = setOf(SettingKey.THEME, SettingKey.SOURCE_LIST, SettingKey.PROFILE_LIST, SettingKey.EXPERT_MODE)

/**
 * Teilt die sichtbaren Optionen einer Seite in iOS-artige Gruppen. Reine Funktion (JVM-testbar):
 * [STANDALONE_KEYS] stehen allein, alle anderen aufeinanderfolgenden Optionen teilen sich eine Gruppe.
 */
fun settingGroups(keys: List<SettingKey>): List<List<SettingKey>> {
    val groups = mutableListOf<MutableList<SettingKey>>()
    keys.forEach { key ->
        val last = groups.lastOrNull()
        if (key in STANDALONE_KEYS || last == null || last.first() in STANDALONE_KEYS) {
            groups += mutableListOf(key)
        } else {
            last += key
        }
    }
    return groups
}
