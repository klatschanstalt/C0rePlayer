package com.c0replayer.core.player

import androidx.media3.common.MimeTypes
import com.c0replayer.core.player.cast.CastManager.Companion.castMimeTypeFor
import com.c0replayer.core.player.cast.CastMimeResult
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CastMimeTypeTest {
    private fun supported(mime: String) = CastMimeResult.Supported(mime)

    @Test
    fun adaptiveFormats_areDetectedByExtension() {
        assertThat(castMimeTypeFor("https://cdn.example.invalid/live/master.m3u8?token=a", null, isLive = true))
            .isEqualTo(supported(MimeTypes.APPLICATION_M3U8))
        assertThat(castMimeTypeFor("https://cdn.example.invalid/vod/manifest.MPD", null, isLive = false))
            .isEqualTo(supported(MimeTypes.APPLICATION_MPD))
    }

    @Test
    fun progressiveFormats_areDetectedByExtension() {
        assertThat(castMimeTypeFor("https://vod.example.invalid/movie/1.mp4", null, isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_MP4))
        assertThat(castMimeTypeFor("https://vod.example.invalid/movie/1.mkv#t=10", null, isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_MATROSKA))
        assertThat(castMimeTypeFor("https://vod.example.invalid/movie/1.webm", null, isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_WEBM))
    }

    @Test
    fun vodWithoutExtension_defaultsToMp4() {
        assertThat(castMimeTypeFor("https://media.example.invalid/Videos/abc/stream", null, isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_MP4))
    }

    @Test
    fun mpegTs_isNotCastable() {
        assertThat(castMimeTypeFor("http://iptv.example.invalid/live/user/pass/123.ts", null, isLive = true))
            .isEqualTo(CastMimeResult.Unsupported)
        assertThat(castMimeTypeFor("http://iptv.example.invalid/timeshift/1.ts", null, isLive = false))
            .isEqualTo(CastMimeResult.Unsupported)
        // Xtream-Live ohne Endung liefert MPEG-TS
        assertThat(castMimeTypeFor("http://iptv.example.invalid/user/pass/123", null, isLive = true))
            .isEqualTo(CastMimeResult.Unsupported)
        assertThat(castMimeTypeFor("http://iptv.example.invalid/x/1.m3u8", MimeTypes.VIDEO_MP2T, isLive = true))
            .isEqualTo(CastMimeResult.Unsupported)
        assertThat(castMimeTypeFor("rtsp://cam.example.invalid/1", MimeTypes.APPLICATION_RTSP, isLive = true))
            .isEqualTo(CastMimeResult.Unsupported)
    }

    @Test
    fun explicitMimeType_winsOverExtension() {
        assertThat(castMimeTypeFor("http://iptv.example.invalid/user/pass/123", "application/vnd.apple.mpegurl", isLive = true))
            .isEqualTo(supported(MimeTypes.APPLICATION_M3U8))
        assertThat(castMimeTypeFor("https://vod.example.invalid/a.bin", " video/mp4 ", isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_MP4))
    }

    @Test
    fun dotInHostOrDirectory_isNotTreatedAsExtension() {
        assertThat(castMimeTypeFor("http://iptv.example.invalid/live.ts/user/123", null, isLive = true))
            .isEqualTo(CastMimeResult.Unsupported) // Live ohne Endung im letzten Segment → MPEG-TS angenommen
        assertThat(castMimeTypeFor("https://vod.example.invalid", null, isLive = false))
            .isEqualTo(supported(MimeTypes.VIDEO_MP4))
    }
}
