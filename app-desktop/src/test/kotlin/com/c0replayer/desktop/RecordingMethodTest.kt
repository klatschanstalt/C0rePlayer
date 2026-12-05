package com.c0replayer.desktop

import com.c0replayer.core.model.MulticastUrl
import com.c0replayer.desktop.app.RecordingMethod
import com.c0replayer.desktop.app.RecordingMethodPicker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecordingMethodTest {
    @Test
    fun rtspAndDashUseEncodeCopy() {
        assertEquals(RecordingMethod.ENCODE_COPY, RecordingMethodPicker.forUrl("rtsp://cam.example.invalid/live"))
        assertEquals(RecordingMethod.ENCODE_COPY, RecordingMethodPicker.forUrl("RTSPS://cam.example.invalid/live"))
        assertEquals(RecordingMethod.ENCODE_COPY, RecordingMethodPicker.forUrl("https://cdn.example.invalid/a/manifest.mpd?token=1"))
    }

    @Test
    fun otherStreamsUseStreamRecord() {
        assertEquals(RecordingMethod.STREAM_RECORD, RecordingMethodPicker.forUrl("https://cdn.example.invalid/live/index.m3u8"))
        assertEquals(RecordingMethod.STREAM_RECORD, RecordingMethodPicker.forUrl("udp://@239.1.1.1:5000"))
        assertEquals(RecordingMethod.STREAM_RECORD, RecordingMethodPicker.forUrl("http://h.example.invalid/live/1.ts?x=a.mpd"))
        assertEquals(RecordingMethod.STREAM_RECORD, RecordingMethodPicker.forUrl(null))
    }

    @Test
    fun copyOptionsCopyWithoutReencoding() {
        val o = RecordingMethodPicker.encodeCopyOptions("/tmp/x.mkv", "UA/1", null, "rtsp://cam.example.invalid/s").toMap()
        assertEquals("copy", o["ovc"])
        assertEquals("copy", o["oac"])
        assertEquals("/tmp/x.mkv", o["o"])
        assertEquals("UA/1", o["user-agent"])
        assertEquals("tcp", o["rtsp-transport"])
        assertTrue("referrer" !in o)
    }

    @Test
    fun ssmUrlsAreConvertedForFfmpeg() {
        assertEquals("udp://232.1.1.1:5000?sources=10.0.0.5", MulticastUrl.toFfmpegUrl("udp://10.0.0.5@232.1.1.1:5000"))
        assertEquals("udp://@239.1.1.1:5000", MulticastUrl.toFfmpegUrl("udp://@239.1.1.1:5000"))
        assertEquals("https://h.example.invalid/a.m3u8", MulticastUrl.toFfmpegUrl("https://h.example.invalid/a.m3u8"))
    }
}
