package com.c0replayer.core.player

import com.c0replayer.core.player.recording.HlsPlaylist
import com.c0replayer.core.player.recording.HlsPlaylistParser
import com.c0replayer.core.player.recording.Recording
import com.c0replayer.core.player.recording.RecordingStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecordingTest {

    private val base = "https://cdn.example.invalid/live/channel/index.m3u8?token=abc"

    @Test
    fun master_listsVariantsWithResolvedUris() {
        val text = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.4d401e,mp4a.40.2"
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080
            https://other.example.invalid/hd.m3u8
            #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=2500000
            /abs/mid.m3u8
        """.trimIndent()
        val master = HlsPlaylistParser.parse(text, base) as HlsPlaylist.Master
        assertThat(master.protected).isFalse()
        assertThat(master.variants.map { it.bandwidth }).containsExactly(800_000L, 5_000_000L, 2_500_000L).inOrder()
        assertThat(master.variants.map { it.uri }).containsExactly(
            "https://cdn.example.invalid/live/channel/low/index.m3u8",
            "https://other.example.invalid/hd.m3u8",
            "https://cdn.example.invalid/abs/mid.m3u8",
        ).inOrder()
    }

    @Test
    fun media_hasSequenceNumbersInitSegmentAndEndList() {
        val text = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:1200
            #EXT-X-MAP:URI="init.mp4"
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:6.000,
            seg1200.m4s
            #EXTINF:5.5,Titel, mit Komma
            seg1201.m4s
            #EXT-X-ENDLIST
        """.trimIndent()
        val media = HlsPlaylistParser.parse(text, base) as HlsPlaylist.Media
        assertThat(media.targetDurationSec).isEqualTo(6.0)
        assertThat(media.protected).isFalse()
        assertThat(media.endList).isTrue()
        assertThat(media.initSegmentUri).isEqualTo("https://cdn.example.invalid/live/channel/init.mp4")
        assertThat(media.segments.map { it.sequence }).containsExactly(1200L, 1201L).inOrder()
        assertThat(media.segments.map { it.durationSec }).containsExactly(6.0, 5.5).inOrder()
    }

    @Test
    fun encryptedPlaylists_areMarkedProtected() {
        val aes = "#EXTM3U\n#EXT-X-TARGETDURATION:4\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n#EXTINF:4,\na.ts\n"
        assertThat((HlsPlaylistParser.parse(aes, base) as HlsPlaylist.Media).protected).isTrue()
        val sampleAes = "#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,KEYFORMAT=\"com.apple.streamingkeydelivery\"\n#EXTINF:4,\na.ts\n"
        assertThat((HlsPlaylistParser.parse(sampleAes, base) as HlsPlaylist.Media).protected).isTrue()
        val session = "#EXTM3U\n#EXT-X-SESSION-KEY:METHOD=AES-128,URI=\"k\"\n#EXT-X-STREAM-INF:BANDWIDTH=1\nv.m3u8\n"
        assertThat((HlsPlaylistParser.parse(session, base) as HlsPlaylist.Master).protected).isTrue()
    }

    @Test
    fun nonPlaylists_returnNull() {
        assertThat(HlsPlaylistParser.parse("<html></html>", base)).isNull()
        assertThat(HlsPlaylistParser.parse("", base)).isNull()
    }

    @Test
    fun attributes_handleQuotesAndCommas() {
        val line = "#EXT-X-STREAM-INF:CODECS=\"avc1,mp4a\",BANDWIDTH=42,NAME=\"a=b\""
        assertThat(HlsPlaylistParser.attribute(line, "BANDWIDTH")).isEqualTo("42")
        assertThat(HlsPlaylistParser.attribute(line, "codecs")).isEqualTo("avc1,mp4a")
        assertThat(HlsPlaylistParser.attribute(line, "NAME")).isEqualTo("a=b")
        assertThat(HlsPlaylistParser.attribute(line, "MISSING")).isNull()
    }

    @Test
    fun recordingMetadata_roundTripsThroughJson() {
        val recording = Recording(
            id = "1700000000000-abcd1234", title = "Tagesschau · Das Erste", channelId = 42, startedAt = 1_700_000_000_000,
            endedAt = 1_700_000_900_000, status = RecordingStatus.COMPLETED, fileName = "1700000000000-abcd1234.ts",
            sizeBytes = 123_456_789, plannedEndAt = 1_700_001_000_000, error = null,
        )
        assertThat(Recording.fromJson(recording.toJson())).isEqualTo(recording)
        val running = recording.copy(endedAt = null, status = RecordingStatus.RECORDING, plannedEndAt = null, error = "x")
        assertThat(Recording.fromJson(running.toJson())).isEqualTo(running)
        assertThat(Recording.fromJson("kaputt")).isNull()
    }

    @Test
    fun playerKey_roundTrips() {
        assertThat(Recording.idFromPlayerKey(Recording.playerKey("abc"))).isEqualTo("abc")
        assertThat(Recording.idFromPlayerKey("movie:5")).isNull()
        assertThat(Recording.idFromPlayerKey("recording:")).isNull()
        assertThat(Recording.idFromPlayerKey(null)).isNull()
    }
}
