package com.c0replayer.feature.settings.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdatePolicyTest {
    @Test
    fun storeInstallersDisableUpdater() {
        assertThat(UpdatePolicy.isStoreInstall("com.android.vending")).isTrue()
        assertThat(UpdatePolicy.isStoreInstall("org.fdroid.fdroid")).isTrue()
        assertThat(UpdatePolicy.isStoreInstall("org.fdroid.basic")).isTrue()
    }

    @Test
    fun sideloadInstallersKeepUpdaterActive() {
        assertThat(UpdatePolicy.isStoreInstall(null)).isFalse()
        assertThat(UpdatePolicy.isStoreInstall("com.google.android.packageinstaller")).isFalse()
        assertThat(UpdatePolicy.isStoreInstall("com.android.chrome")).isFalse()
    }

    @Test
    fun assetFollowsDistribution() {
        assertThat(UpdatePolicy.assetName("foss")).isEqualTo("C0rePlayer-android-foss.apk")
        assertThat(UpdatePolicy.assetName("play")).isEqualTo("C0rePlayer-android.apk")
    }

    @Test
    fun autoCheckAtMostEvery24Hours() {
        val now = 10L * 24 * 3_600_000
        assertThat(UpdatePolicy.isAutoCheckDue(true, 0L, now)).isTrue()
        assertThat(UpdatePolicy.isAutoCheckDue(true, now - 3_600_000, now)).isFalse()
        assertThat(UpdatePolicy.isAutoCheckDue(true, now - UpdatePolicy.AUTO_CHECK_INTERVAL_MS, now)).isTrue()
        assertThat(UpdatePolicy.isAutoCheckDue(false, 0L, now)).isFalse()
    }

    @Test
    fun versionAndNotesHelpers() {
        assertThat(UpdatePolicy.cleanVersion("2.11.1-debug")).isEqualTo("2.11.1")
        assertThat(UpdatePolicy.cleanVersion("v2.12.0")).isEqualTo("2.12.0")
        assertThat(UpdatePolicy.shortNotes("short")).isEqualTo("short")
        val long = "word ".repeat(300)
        assertThat(UpdatePolicy.shortNotes(long, 100).length).isAtMost(101)
        assertThat(UpdatePolicy.shortNotes(long, 100)).endsWith("…")
    }
}
