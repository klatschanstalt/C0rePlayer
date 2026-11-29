package com.c0replayer.core.parsers

import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Channel
import com.c0replayer.core.parsers.catchup.CatchupUrlBuilder
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test

class CatchupUrlBuilderTest {
    private val builder = CatchupUrlBuilder(ZoneOffset.UTC)
    private val start = 1_733_076_000_000L // 2024-12-01 18:00:00 UTC
    private val end = start + 90 * 60_000L
    private val now = start + 3 * 3_600_000L

    private fun channel(type: CatchupType, url: String, source: String? = null, days: Int = 7) = Channel(
        id = 1, sourceId = 1, remoteId = "1", name = "Test", streamUrl = url,
        catchupType = type, catchupDays = days, catchupSource = source,
    )

    @Test
    fun xtream_buildsTimeshiftUrl() {
        val url = builder.build(channel(CatchupType.XTREAM, "http://host.example.invalid:8080/live/user/pass/123.ts"), start, end, now)
        assertThat(url).isEqualTo("http://host.example.invalid:8080/timeshift/user/pass/90/2024-12-01:18-00/123.ts")
        val short = builder.build(channel(CatchupType.XTREAM, "http://host.example.invalid/user/pass/55"), start, end, now)
        assertThat(short).isEqualTo("http://host.example.invalid/timeshift/user/pass/90/2024-12-01:18-00/55.ts")
    }

    @Test
    fun xtream_usesConfiguredTimeZone() {
        val berlin = CatchupUrlBuilder(ZoneId.of("Europe/Berlin"))
        val url = berlin.build(channel(CatchupType.XTREAM, "http://h.example.invalid/live/u/p/1.ts"), start, end, now)
        assertThat(url).contains("/2024-12-01:19-00/")
    }

    @Test
    fun flussonic_hlsAndTs() {
        val startSec = start / 1000
        assertThat(builder.build(channel(CatchupType.FLUSSONIC, "https://fs.example.invalid/ch1/index.m3u8?token=abc"), start, end, now))
            .isEqualTo("https://fs.example.invalid/ch1/index-$startSec-5400.m3u8?token=abc")
        assertThat(builder.build(channel(CatchupType.FLUSSONIC, "https://fs.example.invalid/ch1/mpegts"), start, end, now))
            .isEqualTo("https://fs.example.invalid/ch1/timeshift_abs-$startSec.ts")
    }

    @Test
    fun shift_appendsUtcParameters() {
        assertThat(builder.build(channel(CatchupType.SHIFT, "https://s.example.invalid/live.m3u8?a=1"), start, end, now))
            .isEqualTo("https://s.example.invalid/live.m3u8?a=1&utc=${start / 1000}&lutc=${now / 1000}")
    }

    @Test
    fun default_and_append_templates() {
        val template = "https://arch.example.invalid/ch/{Y}/{m}/{d}/{H}-{M}.m3u8?start={utc}&end={utcend}&dur={duration:60}&ts=\${timestamp}&f={utc:Y-m-d_H:M}"
        assertThat(builder.build(channel(CatchupType.DEFAULT, "https://live.example.invalid/ch.m3u8", template), start, end, now))
            .isEqualTo(
                "https://arch.example.invalid/ch/2024/12/01/18-00.m3u8?start=${start / 1000}&end=${end / 1000}&dur=90&ts=${now / 1000}&f=2024-12-01_18:00",
            )
        assertThat(builder.build(channel(CatchupType.APPEND, "https://live.example.invalid/ch.m3u8", "?offset=-{offset:1}"), start, end, now))
            .isEqualTo("https://live.example.invalid/ch.m3u8?offset=-10800")
    }

    @Test
    fun rejectsFutureOrExpiredPrograms() {
        val ch = channel(CatchupType.SHIFT, "https://s.example.invalid/live.m3u8", days = 1)
        assertThat(builder.build(ch, now + 1, now + 10, now)).isNull()
        assertThat(builder.build(ch, now - 3 * 86_400_000L, now - 3 * 86_400_000L + 1000, now)).isNull()
        assertThat(builder.build(channel(CatchupType.NONE, "https://x.example.invalid"), start, end, now)).isNull()
    }
}
