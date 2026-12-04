package com.c0replayer.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FormatTest {
    @Test
    fun formatsTime() {
        assertEquals("0:00", formatTime(0.0))
        assertEquals("0:00", formatTime(-3.0))
        assertEquals("0:00", formatTime(Double.NaN))
        assertEquals("1:05", formatTime(65.9))
        assertEquals("1:02:05", formatTime(3725.4))
    }

    @Test
    fun acceptsNetworkSchemes() {
        assertEquals("https://example.invalid/live.m3u8", normalizeMediaInput("  https://example.invalid/live.m3u8 "))
        assertEquals("rtsp://example.invalid/cam", normalizeMediaInput("rtsp://example.invalid/cam"))
        assertEquals("udp://@239.0.0.1:1234", normalizeMediaInput("udp://@239.0.0.1:1234"))
    }

    @Test
    fun rejectsInvalidInput() {
        assertNull(normalizeMediaInput(""))
        assertNull(normalizeMediaInput("   "))
        assertNull(normalizeMediaInput("https://"))
        assertNull(normalizeMediaInput("javascript://alert"))
        assertNull(normalizeMediaInput("C:\\missing.mkv") { false })
    }

    @Test
    fun acceptsExistingLocalFiles() {
        assertEquals("C:\\Videos\\film.mkv", normalizeMediaInput("\"C:\\Videos\\film.mkv\"") { true })
        assertEquals("file:///C:/Videos/film.mkv", normalizeMediaInput("file:///C:/Videos/film.mkv"))
    }

    @Test
    fun libmpvApiVersions() {
        fun v(major: Long, minor: Long) = (major shl 16) or minor
        kotlin.test.assertTrue(com.c0replayer.desktop.mpv.LibMpv.isSupported(v(2, 0)))
        kotlin.test.assertTrue(com.c0replayer.desktop.mpv.LibMpv.isSupported(v(1, 109)))
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.LibMpv.isSupported(v(1, 108)))
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.LibMpv.isSupported(v(3, 0)))
    }

    @Test
    fun hardwareDecoderProbesAreNotShownAsErrors() {
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("ffmpeg", "Cannot load libcuda.so.1"))
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("vd", "Failed to open hardware decoder"))
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("ffmpeg", "AVHWFramesContext: Error creating an internal frame pool"))
        kotlin.test.assertFalse(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("ffmpeg", "libva: vaGetDriverNames() failed with unknown libva error"))
        kotlin.test.assertTrue(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("stream", "Failed to open http://example.invalid/live.ts."))
        kotlin.test.assertTrue(com.c0replayer.desktop.mpv.MpvPlayer.isUserFacing("cplayer", "Failed to recognize file format."))
    }
}
