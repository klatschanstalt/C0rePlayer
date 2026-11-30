package com.c0replayer.feature.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingGroupsTest {

    @Test
    fun standaloneKeysFormOwnGroups() {
        val groups = settingGroups(
            listOf(SettingKey.THEME, SettingKey.DYNAMIC_COLOR, SettingKey.OLED_BLACK, SettingKey.GLASS_EFFECTS),
        )
        assertThat(groups).containsExactly(
            listOf(SettingKey.THEME),
            listOf(SettingKey.DYNAMIC_COLOR, SettingKey.OLED_BLACK, SettingKey.GLASS_EFFECTS),
        ).inOrder()
    }

    @Test
    fun sourcesAreSeparatedFromActions() {
        val groups = settingGroups(
            listOf(SettingKey.SOURCE_LIST, SettingKey.ADD_SOURCE, SettingKey.SYNC_ALL, SettingKey.MANAGE_CATEGORIES),
        )
        assertThat(groups).hasSize(2)
        assertThat(groups[0]).containsExactly(SettingKey.SOURCE_LIST)
    }

    @Test
    fun emptyInputGivesNoGroups() {
        assertThat(settingGroups(emptyList())).isEmpty()
    }
}
