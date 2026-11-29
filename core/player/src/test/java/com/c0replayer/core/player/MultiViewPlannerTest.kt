package com.c0replayer.core.player

import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.player.download.OfflineDownloadManager
import com.c0replayer.core.player.multiview.DecoderInventory
import com.c0replayer.core.player.multiview.DecoderPreference
import com.c0replayer.core.player.multiview.MultiViewPlanner
import com.google.common.truth.Truth.assertThat
import androidx.media3.exoplayer.offline.Download
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MultiViewPlannerTest {
    private class FakeInventory(val hw: Int, val sw: Boolean) : DecoderInventory {
        override fun hardwareInstances(mime: String) = hw
        override fun hasSoftwareDecoder(mime: String) = sw
    }

    @Test
    fun slotZero_alwaysHardwareUnlimited() {
        val plan = MultiViewPlanner(FakeInventory(hw = 0, sw = false)).plan(0, 0, 1)!!
        assertThat(plan.decoder).isEqualTo(DecoderPreference.HARDWARE)
        assertThat(plan.isUnlimited).isTrue()
    }

    @Test
    fun additionalSlots_useFreeHardwareThenFallBackToSoftware() {
        val planner = MultiViewPlanner(FakeInventory(hw = 2, sw = true))
        val slot1 = planner.plan(1, hardwareSlotsInUse = 0, totalSlots = 2)!!
        assertThat(slot1.decoder).isEqualTo(DecoderPreference.HARDWARE)
        assertThat(slot1.maxVideoHeight).isEqualTo(720)

        val slot2 = planner.plan(2, hardwareSlotsInUse = 1, totalSlots = 3)!!
        assertThat(slot2.decoder).isEqualTo(DecoderPreference.HARDWARE)
        assertThat(slot2.maxVideoHeight).isEqualTo(540)

        val slot3 = planner.plan(3, hardwareSlotsInUse = 2, totalSlots = 4)!!
        assertThat(slot3.decoder).isEqualTo(DecoderPreference.SOFTWARE)
        assertThat(slot3.maxVideoHeight).isEqualTo(360)
        assertThat(slot3.maxVideoBitrate).isAtMost(1_000_000)
    }

    @Test
    fun optimisticHardwareCounts_areCapped() {
        val planner = MultiViewPlanner(FakeInventory(hw = 32, sw = false))
        assertThat(planner.plan(3, hardwareSlotsInUse = 3, totalSlots = 4)).isNull()
    }

    @Test
    fun downloadHelpers_mapStatesAndMimeTypes() {
        assertThat(OfflineDownloadManager.mapState(Download.STATE_COMPLETED)).isEqualTo(DownloadState.COMPLETED)
        assertThat(OfflineDownloadManager.mapState(Download.STATE_STOPPED)).isEqualTo(DownloadState.PAUSED)
        assertThat(OfflineDownloadManager.mimeTypeFor("https://x.example.invalid/a/master.m3u8?t=1")).isEqualTo("application/x-mpegURL")
        assertThat(OfflineDownloadManager.mimeTypeFor("https://x.example.invalid/film.mkv")).isNull()
    }
}
