package com.c0replayer.desktop

import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.SubtitleStyle
import com.c0replayer.desktop.mpv.toMpvOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MpvPreferenceOptionsTest {
    @Test
    fun defaultsOmitLanguagesAndDisableSubtitles() {
        val o = PlayerSettings().toMpvOptions()
        assertFalse("alang" in o)
        assertFalse("slang" in o)
        assertEquals("no", o["sid"])
        assertEquals("auto-safe", o["hwdec"])
        assertEquals("3", o["sub-border-size"])
        assertEquals("1.00", o["sub-scale"])
        assertEquals("50", o["cache-secs"])
        assertEquals("15", o["demuxer-readahead-secs"])
    }

    @Test
    fun mapsCustomValues() {
        val o = PlayerSettings(
            preferredAudioLanguage = "de",
            preferredSubtitleLanguage = "en",
            subtitlesEnabled = true,
            subtitleStyle = SubtitleStyle(textSizeScale = 1.5f, backgroundColor = 0x80000000, edgeOutline = false),
            decoderMode = DecoderMode.SOFTWARE_PREFERRED,
        ).toMpvOptions()
        assertEquals("de", o["alang"])
        assertEquals("en", o["slang"])
        assertEquals("auto", o["sid"])
        assertEquals("1.50", o["sub-scale"])
        assertEquals("#80000000", o["sub-back-color"])
        assertEquals("0", o["sub-border-size"])
        assertEquals("no", o["hwdec"])
    }
}

class MpvNightAndFrameRateTest {
    @Test
    fun defaultsEnableFrameRateMatchingButNoNightMode() {
        val o = PlayerSettings().toMpvOptions()
        assertFalse("af" in o)
        assertEquals("display-resample", o["video-sync"])
        assertEquals("yes", o["interpolation"])
    }

    @Test
    fun nightModeAddsCompressor() {
        val o = PlayerSettings(nightMode = true).toMpvOptions()
        assertEquals("acompressor=threshold=-20dB:ratio=4:makeup=6dB", o["af"])
    }

    @Test
    fun frameRateOffOmitsDisplaySync() {
        val o = PlayerSettings(frameRateMode = com.c0replayer.core.model.FrameRateMode.OFF).toMpvOptions()
        assertFalse("video-sync" in o)
        assertFalse("interpolation" in o)
    }
}

class MpvHwdecModeTest {
    @org.junit.Test
    fun softwareModeUsesCopyVariants() {
        val sw = com.c0replayer.desktop.mpv.RenderMode.Software
        val nat = com.c0replayer.desktop.mpv.RenderMode.Native
        org.junit.Assert.assertEquals("auto-copy-safe", com.c0replayer.desktop.mpv.hwdecFor(sw, "auto-safe"))
        org.junit.Assert.assertEquals("auto-copy", com.c0replayer.desktop.mpv.hwdecFor(sw, "auto"))
        org.junit.Assert.assertEquals("no", com.c0replayer.desktop.mpv.hwdecFor(sw, "no"))
        org.junit.Assert.assertEquals("auto-safe", com.c0replayer.desktop.mpv.hwdecFor(nat, "auto-safe"))
    }
}

class MpvZeroCopyTest {
    @Test
    fun tunnelingUsesAllHardwareDecoders() {
        assertEquals("auto", PlayerSettings(tunneling = true).toMpvOptions()["hwdec"])
        assertEquals("auto-safe", PlayerSettings(tunneling = false).toMpvOptions()["hwdec"])
        assertEquals("auto", PlayerSettings(decoderMode = com.c0replayer.core.model.DecoderMode.HARDWARE_ONLY).toMpvOptions()["hwdec"])
    }
}
