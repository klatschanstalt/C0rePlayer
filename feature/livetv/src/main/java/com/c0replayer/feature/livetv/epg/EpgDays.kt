package com.c0replayer.feature.livetv.epg

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Ein Tag im EPG-Datumswähler.
 * @param offset Tage relativ zu heute (-1 = gestern, 0 = heute, 1 = morgen …).
 * @param startMs Mitternacht (lokale Zeitzone) des Tages.
 */
data class EpgDay(val offset: Int, val date: LocalDate, val startMs: Long, val endMs: Long)

/**
 * Reine Kalenderlogik des Datumswählers (ohne Compose, JVM-testbar). Zeitzone ist injizierbar,
 * damit Tageswechsel und Sommerzeit deterministisch geprüft werden können.
 */
object EpgDays {
    /** Höchstens so viele Tage nach heute werden angeboten. */
    const val MAX_DAYS_AHEAD = 7

    /**
     * Tage von gestern bis +[maxDaysAhead], soweit sie die Timeline [timelineStartMs]..[timelineEndMs] schneiden.
     */
    fun days(
        nowMs: Long,
        timelineStartMs: Long,
        timelineEndMs: Long,
        zone: ZoneId,
        maxDaysAhead: Int = MAX_DAYS_AHEAD,
    ): List<EpgDay> {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return (-1..maxDaysAhead).mapNotNull { offset ->
            val date = today.plusDays(offset.toLong())
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            if (end <= timelineStartMs || start >= timelineEndMs) null else EpgDay(offset, date, start, end)
        }
    }

    /** Index des Tages, der [timeMs] enthält; außerhalb aller Tage der nächstgelegene Rand (leere Liste: -1). */
    fun indexAt(days: List<EpgDay>, timeMs: Long): Int {
        if (days.isEmpty()) return -1
        val index = days.indexOfFirst { timeMs >= it.startMs && timeMs < it.endMs }
        return when {
            index >= 0 -> index
            timeMs < days.first().startMs -> 0
            else -> days.lastIndex
        }
    }

    /**
     * Sprungziel beim Antippen eines Tages: heute → jetzt; andere Tage → dieselbe Uhrzeit wie jetzt an jenem Tag
     * (Kontext bleibt erhalten, z. B. „morgen um diese Zeit“). Immer auf die Timeline begrenzt.
     */
    fun jumpTarget(day: EpgDay, nowMs: Long, zone: ZoneId, timelineStartMs: Long, timelineEndMs: Long): Long {
        val target = if (day.offset == 0) {
            nowMs
        } else {
            val nowTime = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalTime()
            day.date.atTime(nowTime).atZone(zone).toInstant().toEpochMilli()
        }
        return target.coerceIn(timelineStartMs, (timelineEndMs - 1).coerceAtLeast(timelineStartMs))
    }
}
