package com.c0replayer.core.player

import androidx.media3.common.MimeTypes
import com.c0replayer.core.player.engine.StreamMimeResolver
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StreamMimeResolverTest {

    @Test
    fun explicitMimeType_isNormalizedAndWins() {
        assertThat(StreamMimeResolver.resolve("https://cdn.example.invalid/a.mp4", "application/x-mpegURL; charset=utf-8"))
            .isEqualTo(MimeTypes.APPLICATION_M3U8)
        assertThat(StreamMimeResolver.resolve("https://cdn.example.invalid/a", "application/dash+xml"))
            .isEqualTo(MimeTypes.APPLICATION_MPD)
    }

    @Test
    fun genericExplicitMimeType_fallsBackToUrl() {
        assertThat(StreamMimeResolver.resolve("https://cdn.example.invalid/live/index.m3u8", "application/octet-stream"))
            .isEqualTo(MimeTypes.APPLICATION_M3U8)
    }

    @Test
    fun schemes_mapToRtspAndTs() {
        assertThat(StreamMimeResolver.resolve("rtsp://cam.example.invalid:554/stream1")).isEqualTo(MimeTypes.APPLICATION_RTSP)
        assertThat(StreamMimeResolver.resolve("udp://@239.0.0.1:1234")).isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.resolve("RTP://239.0.0.1:5000")).isEqualTo(MimeTypes.VIDEO_MP2T)
    }

    @Test
    fun extensions_ignoreQueryFragmentAndCase() {
        assertThat(StreamMimeResolver.resolve("https://cdn.example.invalid/vod/Movie.MKV?token=a.m3u8#t=5"))
            .isEqualTo(MimeTypes.VIDEO_MATROSKA)
        assertThat(StreamMimeResolver.resolve("https://cdn.example.invalid/x/manifest.mpd")).isEqualTo(MimeTypes.APPLICATION_MPD)
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/live/u/p/1.ts")).isEqualTo(MimeTypes.VIDEO_MP2T)
    }

    @Test
    fun queryHints_detectType() {
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/play?id=5&extension=m3u8"))
            .isEqualTo(MimeTypes.APPLICATION_M3U8)
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/play?output=ts")).isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/play?type=live")).isNull()
    }

    @Test
    fun xtreamPaths_withoutExtension_areTs() {
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid:8080/live/user/pass/12345", isLive = true))
            .isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/timeshift/user/pass/60/2026-11-30:20-00/123"))
            .isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/user/pass/12345", isLive = true))
            .isEqualTo(MimeTypes.VIDEO_MP2T)
        // Gleiche Kurzform bei VOD ist zu unspezifisch.
        assertThat(StreamMimeResolver.resolve("http://iptv.example.invalid/user/pass/12345", isLive = false)).isNull()
    }

    @Test
    fun unknownUrls_returnNull() {
        assertThat(StreamMimeResolver.resolve("https://media.example.invalid/Videos/abc/stream")).isNull()
        assertThat(StreamMimeResolver.resolve("https://media.example.invalid")).isNull()
        assertThat(StreamMimeResolver.resolve("https://media.example.invalid/live.ts/channel")).isNull()
    }

    @Test
    fun contentTypes_mapIncludingVariants() {
        assertThat(StreamMimeResolver.fromContentType("audio/mpegurl")).isEqualTo(MimeTypes.APPLICATION_M3U8)
        assertThat(StreamMimeResolver.fromContentType("Video/MP2T")).isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.fromContentType("video/x-matroska")).isEqualTo(MimeTypes.VIDEO_MATROSKA)
        assertThat(StreamMimeResolver.fromContentType("application/octet-stream")).isNull()
        assertThat(StreamMimeResolver.fromContentType("text/plain")).isNull()
        assertThat(StreamMimeResolver.fromContentType(null)).isNull()
    }

    @Test
    fun sniff_detectsPlaylistTsAndMpd() {
        assertThat(StreamMimeResolver.sniff("#EXTM3U\n#EXT-X-VERSION:3".toByteArray())).isEqualTo(MimeTypes.APPLICATION_M3U8)
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "#EXTM3U".toByteArray()
        assertThat(StreamMimeResolver.sniff(bom)).isEqualTo(MimeTypes.APPLICATION_M3U8)
        assertThat(StreamMimeResolver.sniff(byteArrayOf(0x47, 0x40, 0x00, 0x10))).isEqualTo(MimeTypes.VIDEO_MP2T)
        assertThat(StreamMimeResolver.sniff("<?xml version=\"1.0\"?><MPD xmlns=".toByteArray())).isEqualTo(MimeTypes.APPLICATION_MPD)
        assertThat(StreamMimeResolver.sniff("<html>".toByteArray())).isNull()
        assertThat(StreamMimeResolver.sniff(ByteArray(0))).isNull()
    }
}
