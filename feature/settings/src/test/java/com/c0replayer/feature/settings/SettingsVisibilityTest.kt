package com.c0replayer.feature.settings

import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.model.PlayerSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsVisibilityTest {

    private val expertKeys = listOf(SettingKey.DECODER, SettingKey.BUFFER, SettingKey.TUNNELING, SettingKey.FRAME_RATE, SettingKey.MAX_RECONNECTS)

    private fun all(prefs: UserPreferences, sdk: Int = 35, sources: Int = 1): List<SettingKey> =
        SettingsSection.entries.flatMap { visibleSettings(it, prefs, sources, sdk) }

    @Test
    fun expertOptions_hiddenByDefault() {
        val keys = all(UserPreferences())
        assertThat(UserPreferences().expertMode).isFalse()
        assertThat(keys).contains(SettingKey.EXPERT_MODE)
        assertThat(keys).containsNoneIn(expertKeys)
    }

    @Test
    fun expertOptions_appearInAdvancedSectionWhenEnabled() {
        val advanced = visibleSettings(SettingsSection.ADVANCED, UserPreferences(expertMode = true), sourceCount = 0, sdkInt = 35)
        assertThat(advanced).containsExactly(SettingKey.EXPERT_MODE, SettingKey.DECODER, SettingKey.BUFFER, SettingKey.TUNNELING, SettingKey.FRAME_RATE, SettingKey.MAX_RECONNECTS).inOrder()
        // Reconnect-Versuche nur, wenn Smart Reconnect aktiv ist (sonst wirkungslos).
        val noReconnect = UserPreferences(expertMode = true, player = PlayerSettings(smartReconnect = false))
        assertThat(visibleSettings(SettingsSection.ADVANCED, noReconnect, 0, 35)).doesNotContain(SettingKey.MAX_RECONNECTS)
    }

    @Test
    fun dynamicColor_onlyFromAndroid12() {
        assertThat(visibleSettings(SettingsSection.APPEARANCE, UserPreferences(), 0, sdkInt = 30)).doesNotContain(SettingKey.DYNAMIC_COLOR)
        assertThat(visibleSettings(SettingsSection.APPEARANCE, UserPreferences(), 0, sdkInt = 31)).contains(SettingKey.DYNAMIC_COLOR)
    }

    @Test
    fun oledBlack_hiddenInFixedLightTheme() {
        assertThat(visibleSettings(SettingsSection.APPEARANCE, UserPreferences(themeMode = ThemeMode.LIGHT), 0, 35)).doesNotContain(SettingKey.OLED_BLACK)
        assertThat(visibleSettings(SettingsSection.APPEARANCE, UserPreferences(themeMode = ThemeMode.SYSTEM), 0, 35)).contains(SettingKey.OLED_BLACK)
        assertThat(visibleSettings(SettingsSection.APPEARANCE, UserPreferences(themeMode = ThemeMode.DARK), 0, 35))
            .containsExactly(SettingKey.THEME, SettingKey.DYNAMIC_COLOR, SettingKey.OLED_BLACK, SettingKey.GLASS_EFFECTS).inOrder()
    }

    @Test
    fun dependentOptions_followTheirSwitch() {
        val off = UserPreferences(backgroundSync = SyncInterval.OFF, remindersEnabled = false)
        assertThat(visibleSettings(SettingsSection.EPG_SYNC, off, 0, 35)).containsNoneOf(SettingKey.WIFI_ONLY, SettingKey.REMINDER_LEAD)
        assertThat(visibleSettings(SettingsSection.EPG_SYNC, UserPreferences(), 0, 35)).containsAtLeast(SettingKey.WIFI_ONLY, SettingKey.REMINDER_LEAD)

        val subtitlesOff = visibleSettings(SettingsSection.SUBTITLES, UserPreferences(), 0, 35)
        assertThat(subtitlesOff).containsExactly(SettingKey.SUBTITLES_ENABLED, SettingKey.PREFERRED_SUBTITLES, SettingKey.FORCED_SUBTITLES).inOrder()
        val subtitlesOn = visibleSettings(SettingsSection.SUBTITLES, UserPreferences(player = PlayerSettings(subtitlesEnabled = true)), 0, 35)
        assertThat(subtitlesOn).containsAtLeast(SettingKey.SUBTITLE_SIZE, SettingKey.SUBTITLE_POSITION)
    }

    @Test
    fun syncAll_onlyWithSeveralSources() {
        assertThat(visibleSettings(SettingsSection.SOURCES, UserPreferences(), 1, 35)).doesNotContain(SettingKey.SYNC_ALL)
        assertThat(visibleSettings(SettingsSection.SOURCES, UserPreferences(), 2, 35)).contains(SettingKey.SYNC_ALL)
    }

    @Test
    fun profilesAndBackup_areAvailable() {
        assertThat(visibleSettings(SettingsSection.PROFILES, UserPreferences(), 0, 35))
            .containsExactly(SettingKey.PROFILE_LIST, SettingKey.ADD_PROFILE).inOrder()
        assertThat(visibleSettings(SettingsSection.STORAGE, UserPreferences(), 0, 35))
            .containsAtLeast(SettingKey.BACKUP_EXPORT, SettingKey.BACKUP_IMPORT)
    }

    @Test
    fun hideLockedCategories_needsPin_andUnlockNeedsToggle() {
        val parental = SettingsSection.PARENTAL
        assertThat(visibleSettings(parental, UserPreferences(), 0, 35, isPinSet = false)).containsExactly(SettingKey.PARENTAL_PIN)
        assertThat(visibleSettings(parental, UserPreferences(), 0, 35, isPinSet = true))
            .containsExactly(SettingKey.PARENTAL_PIN, SettingKey.HIDE_LOCKED_CATEGORIES).inOrder()
        assertThat(visibleSettings(parental, UserPreferences(hideLockedCategories = true), 0, 35, isPinSet = true))
            .containsExactly(SettingKey.PARENTAL_PIN, SettingKey.HIDE_LOCKED_CATEGORIES, SettingKey.UNLOCK_LOCKED_CATEGORIES).inOrder()
    }

    @Test
    fun everyKeyIsReachable() {
        // Mit allen Voraussetzungen aktiv taucht jede Option in genau einem Bereich auf.
        val prefs = UserPreferences(expertMode = true, hideLockedCategories = true, player = PlayerSettings(subtitlesEnabled = true))
        val keys = all(prefs, sdk = 35, sources = 2)
        assertThat(keys).containsExactlyElementsIn(SettingKey.entries)
    }

    @Test
    fun sourceUserAgent_isExpertOptionUnlessAlreadySet() {
        assertThat(showSourceUserAgent(expertMode = false, currentUserAgent = "")).isFalse()
        assertThat(showSourceUserAgent(expertMode = true, currentUserAgent = "")).isTrue()
        assertThat(showSourceUserAgent(expertMode = false, currentUserAgent = "CustomAgent/1.0")).isTrue()
    }

    @Test
    fun subtitleBackground_mapsAlphaAndKeepsColor() {
        assertThat(SubtitleBackground.of(0x00000000)).isEqualTo(SubtitleBackground.NONE)
        assertThat(SubtitleBackground.of(0x80000000)).isEqualTo(SubtitleBackground.SEMI)
        assertThat(SubtitleBackground.of(0xFF000000)).isEqualTo(SubtitleBackground.SOLID)
        assertThat(SubtitleBackground.SOLID.applyTo(0x80123456)).isEqualTo(0xFF123456)
        assertThat(SubtitleBackground.NONE.applyTo(0x80123456)).isEqualTo(0x00123456L)
    }
}
