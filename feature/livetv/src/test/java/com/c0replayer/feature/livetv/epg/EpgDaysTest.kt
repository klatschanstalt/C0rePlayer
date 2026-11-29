package com.c0replayer.feature.livetv.epg

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test

class EpgDaysTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val hour = 3_600_000L
    private val day = 24 * hour

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    // 2026-11-29 20:15 lokale Zeit; Timeline wie im EpgViewModel: ab jetzt - 1 Tag, 8 Tage lang.
    private val now = at("2026-11-29T20:15:00")
    private val timelineStart = now - day
    private val timelineEnd = timelineStart + 8 * day

    @Test
    fun days_coverYesterdayToSevenDaysAhead() {
        val days = EpgDays.days(now, timelineStart, timelineEnd, zone)
        assertThat(days.map { it.offset }).containsExactly(-1, 0, 1, 2, 3, 4, 5, 6, 7).inOrder()
        assertThat(days.first().date).isEqualTo(LocalDate.of(2026, 11, 28))
        assertThat(days[1].startMs).isEqualTo(at("2026-11-29T00:00:00"))
        assertThat(days[1].endMs).isEqualTo(at("2026-11-30T00:00:00"))
    }

    @Test
    fun days_areClippedToTimeline() {
        // Timeline beginnt erst heute: kein „Gestern“; endet morgen früh: nichts nach morgen.
        val days = EpgDays.days(now, at("2026-11-29T06:00:00"), at("2026-11-30T03:00:00"), zone)
        assertThat(days.map { it.offset }).containsExactly(0, 1).inOrder()
    }

    @Test
    fun days_handleDaylightSavingChange() {
        // Umstellung auf Winterzeit am 25.10.2026: dieser Tag hat 25 Stunden.
        val dstNow = at("2026-10-24T12:00:00")
        val days = EpgDays.days(dstNow, dstNow - day, dstNow + 7 * day, zone)
        val dstDay = days.first { it.date == LocalDate.of(2026, 10, 25) }
        assertThat(dstDay.endMs - dstDay.startMs).isEqualTo(25 * hour)
    }

    @Test
    fun indexAt_findsContainingDayOrNearestEdge() {
        val days = EpgDays.days(now, timelineStart, timelineEnd, zone)
        assertThat(EpgDays.indexAt(days, now)).isEqualTo(1)
        assertThat(EpgDays.indexAt(days, at("2026-11-30T00:00:00"))).isEqualTo(2)
        assertThat(EpgDays.indexAt(days, at("2026-11-29T23:59:59"))).isEqualTo(1)
        assertThat(EpgDays.indexAt(days, 0L)).isEqualTo(0)
        assertThat(EpgDays.indexAt(days, Long.MAX_VALUE)).isEqualTo(days.lastIndex)
        assertThat(EpgDays.indexAt(emptyList(), now)).isEqualTo(-1)
    }

    @Test
    fun jumpTarget_todayIsNowOtherDaysKeepTimeOfDay() {
        val days = EpgDays.days(now, timelineStart, timelineEnd, zone)
        val today = days.first { it.offset == 0 }
        val tomorrow = days.first { it.offset == 1 }
        assertThat(EpgDays.jumpTarget(today, now, zone, timelineStart, timelineEnd)).isEqualTo(now)
        assertThat(EpgDays.jumpTarget(tomorrow, now, zone, timelineStart, timelineEnd)).isEqualTo(at("2026-11-30T20:15:00"))
    }

    @Test
    fun jumpTarget_isClampedToTimeline() {
        val days = EpgDays.days(now, timelineStart, timelineEnd, zone)
        // Gestern 20:15 liegt vor dem Timeline-Beginn (jetzt - 24 h = gestern 20:15 → genau der Rand).
        val yesterday = days.first { it.offset == -1 }
        assertThat(EpgDays.jumpTarget(yesterday, now, zone, timelineStart, timelineEnd)).isAtLeast(timelineStart)
        // Letzter Tag: Ziel darf das Timeline-Ende nicht überschreiten.
        val last = days.last()
        assertThat(EpgDays.jumpTarget(last, now, zone, timelineStart, timelineEnd)).isLessThan(timelineEnd)
    }
}
