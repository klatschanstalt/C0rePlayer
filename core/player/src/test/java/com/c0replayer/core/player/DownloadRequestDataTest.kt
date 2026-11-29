package com.c0replayer.core.player

import com.c0replayer.core.player.download.DownloadRequestData
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadRequestDataTest {

    @Test
    fun roundTrip_keepsTitleAndHeaders() {
        val data = DownloadRequestData(title = "Film · \"Teil 1\"", userAgent = "C0reTest/1.0", referrer = "https://portal.example.invalid/")
        assertThat(DownloadRequestData.decode(data.encode())).isEqualTo(data)
    }

    @Test
    fun roundTrip_withoutHeaders() {
        val data = DownloadRequestData(title = "Episode S01E01")
        assertThat(DownloadRequestData.decode(data.encode())).isEqualTo(data)
    }

    @Test
    fun legacyRequests_withPlainTitle_decodeWithoutHeaders() {
        assertThat(DownloadRequestData.decode("Alter Titel".encodeToByteArray()))
            .isEqualTo(DownloadRequestData(title = "Alter Titel"))
        assertThat(DownloadRequestData.decode("{kein json".encodeToByteArray()))
            .isEqualTo(DownloadRequestData(title = "{kein json"))
        assertThat(DownloadRequestData.decode(ByteArray(0))).isEqualTo(DownloadRequestData(title = ""))
    }
}
