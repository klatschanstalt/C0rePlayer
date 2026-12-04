package com.c0replayer.core.player

import com.c0replayer.core.player.engine.DecoderSelection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DecoderSelectionTest {

    private data class Codec(val name: String, val hardware: Boolean, val softwareOnly: Boolean)

    private val hw = Codec("c2.vendor.avc.decoder", hardware = true, softwareOnly = false)
    private val sw = Codec("c2.android.avc.decoder", hardware = false, softwareOnly = true)

    @Test
    fun hardwareOnly_dropsSoftwareDecoders() {
        assertThat(DecoderSelection.hardwareOnly(listOf(sw, hw)) { it.hardware }).containsExactly(hw)
    }

    @Test
    fun hardwareOnly_withoutHardwareYieldsEmptyListInsteadOfSoftwareFallback() {
        assertThat(DecoderSelection.hardwareOnly(listOf(sw)) { it.hardware }).isEmpty()
    }

    @Test
    fun softwarePreferred_putsSoftwareFirstAndKeepsHardwareAsFallback() {
        assertThat(DecoderSelection.softwarePreferred(listOf(hw, sw)) { it.softwareOnly }).containsExactly(sw, hw).inOrder()
    }

    @Test
    fun isVideo_onlyForVideoMimeTypes() {
        assertThat(DecoderSelection.isVideo("video/avc")).isTrue()
        assertThat(DecoderSelection.isVideo("audio/ac3")).isFalse()
    }
}
