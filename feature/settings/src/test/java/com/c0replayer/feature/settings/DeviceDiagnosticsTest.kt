package com.c0replayer.feature.settings

import com.c0replayer.core.common.diag.DiagnosticsSection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeviceDiagnosticsTest {
    @Test
    fun describesHardwareDecoderWithResolution() {
        val line = describeCodec("c2.vendor.avc.decoder", "video/avc", true, false, 4096, 2304, tunneling = true, secure = false)
        assertThat(line).isEqualTo("video/avc: c2.vendor.avc.decoder [HW] max 4096x2304 tunneling")
    }

    @Test
    fun describesSoftwareAudioDecoder() {
        val line = describeCodec("c2.android.aac.decoder", "audio/mp4a-latm", false, true, null, null, tunneling = false, secure = false)
        assertThat(line).isEqualTo("audio/mp4a-latm: c2.android.aac.decoder [SW]")
    }

    @Test
    fun reportIsSanitized() {
        val text = diagnosticsReportText(
            listOf(DiagnosticsSection("Device", listOf("Path" to "/home/erin/x", "Src" to "http://host.example/live/u/p/1.ts"))),
        )
        assertThat(text).doesNotContain("erin")
        assertThat(text).doesNotContain("host.example")
        assertThat(text).contains("== Device ==")
    }
}
