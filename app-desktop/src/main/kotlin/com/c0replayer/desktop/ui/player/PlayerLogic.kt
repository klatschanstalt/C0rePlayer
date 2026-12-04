package com.c0replayer.desktop.ui.player

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import java.util.Locale

/** Audio-Verzögerung im Player: Bereich und Schrittweite wie auf Android (−2000…+2000 ms). */
object AudioDelayLogic {
    const val MIN_MS = -2000
    const val MAX_MS = 2000
    const val STEP_MS = 50

    fun clamp(ms: Int): Int = ms.coerceIn(MIN_MS, MAX_MS)

    fun step(currentMs: Int, deltaMs: Int): Int = clamp(currentMs + deltaMs)

    /** mpv-Wert für `audio-delay` (Sekunden, Punkt als Dezimaltrenner). */
    fun toMpvSeconds(ms: Int): String = String.format(Locale.ROOT, "%.3f", clamp(ms) / 1000.0)

    /** Liest mpvs `audio-delay` (Sekunden) in ms; ungültig → 0. */
    fun fromMpvSeconds(text: String?): Int = clamp(Math.round((text?.toDoubleOrNull() ?: 0.0) * 1000.0).toInt())

    fun label(ms: Int): String = String.format(Locale.ROOT, "%+d ms", ms)
}

/** Wiedergabegeschwindigkeit (0,5–2,0; nicht bei Live). */
object SpeedLogic {
    val STEPS: List<Double> = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0)
    const val DEFAULT = 1.0

    /** Nächste Stufe in [direction] (±1); an den Enden unverändert. */
    fun step(current: Double, direction: Int): Double {
        val index = STEPS.indexOfFirst { kotlin.math.abs(it - current) < 0.001 }.let { if (it < 0) STEPS.indexOf(DEFAULT) else it }
        return STEPS[(index + direction).coerceIn(0, STEPS.lastIndex)]
    }

    fun toMpv(speed: Double): String = String.format(Locale.ROOT, "%.2f", speed.coerceIn(STEPS.first(), STEPS.last()))

    fun label(speed: Double): String = if (speed % 1.0 == 0.0) "${speed.toInt()}x" else "${speed}x"
}

/** Bildmodi des Players; Abbildung auf mpv-Optionen (`keepaspect`, `panscan`, `video-aspect-override`). */
enum class ZoomMode(val keepAspect: Boolean, val panscan: Double, val aspectOverride: String) {
    FIT(true, 0.0, "-1"),
    FILL(false, 0.0, "-1"),
    ZOOM(true, 1.0, "-1"),
    RATIO_16_9(true, 0.0, "16:9"),
    RATIO_4_3(true, 0.0, "4:3"),
    ;

    /** Alle zu setzenden mpv-Eigenschaften (immer vollständig, damit ein Wechsel nichts Altes hinterlässt). */
    fun mpvOptions(): List<Pair<String, String>> = listOf(
        "keepaspect" to if (keepAspect) "yes" else "no",
        "panscan" to String.format(Locale.ROOT, "%.1f", panscan),
        "video-aspect-override" to aspectOverride,
    )

    fun next(): ZoomMode = entries[(ordinal + 1) % entries.size]
}

/** Sleep-Timer-Zustand (rein, ohne Uhr: Zeit wird übergeben). [step] = Index in [MINUTES] bzw. `MINUTES.size` für „Ende der Folge“. */
data class SleepTimerState(val endsAtMs: Long? = null, val atEndOfItem: Boolean = false, val step: Int = -1) {
    val active: Boolean get() = endsAtMs != null || atEndOfItem

    fun startMinutes(minutes: Int, nowMs: Long): SleepTimerState =
        SleepTimerState(endsAtMs = nowMs + minutes * 60_000L, step = MINUTES.indexOf(minutes))

    fun endOfItem(): SleepTimerState = SleepTimerState(atEndOfItem = true, step = MINUTES.size)

    fun cancel(): SleepTimerState = SleepTimerState()

    fun remainingMs(nowMs: Long): Long? = endsAtMs?.let { (it - nowMs).coerceAtLeast(0) }

    /** Minuten-Timer abgelaufen; „Ende der Folge“ wird vom Aufrufer beim Dateiende ausgelöst. */
    fun isExpired(nowMs: Long): Boolean = endsAtMs?.let { nowMs >= it } ?: false

    /** Taste T: Aus → 15 → 30 → 45 → 60 → 90 → (Ende der Folge, nur VOD) → Aus. */
    fun cycle(nowMs: Long, allowEndOfItem: Boolean): SleepTimerState {
        val count = MINUTES.size + if (allowEndOfItem) 1 else 0
        val next = if (active) step + 1 else 0
        return when {
            next >= count -> cancel()
            next < MINUTES.size -> startMinutes(MINUTES[next], nowMs)
            else -> endOfItem()
        }
    }

    companion object {
        val MINUTES: List<Int> = listOf(15, 30, 45, 60, 90)
    }
}

/** Senderwechsel innerhalb der aktuellen Liste (Reihenfolge wie im Live-Browser) mit „Zurück“-Verlauf. */
object ChannelNav {
    /** Nachbar von [currentId] in Richtung [step] (zyklisch); `null`, wenn kein Wechsel möglich ist. */
    fun neighbor(channels: List<Channel>, currentId: Long, step: Int): Channel? {
        if (step == 0 || channels.size < 2) return null
        val index = channels.indexOfFirst { it.id == currentId }
        if (index < 0) return channels.first()
        return channels[Math.floorMod(index + step, channels.size)]
    }

    fun label(channel: Channel): String = listOfNotNull(channel.number?.toString(), channel.name).joinToString("  ")
}

/** Merkt den zuvor gespielten Sender für „Zurück“ (letzter Kanal). */
class ZapHistory {
    var previousId: Long? = null
        private set
    private var currentId: Long? = null

    /** Meldet den nun gespielten Sender; bei gleichem Sender bleibt der Vorgänger erhalten. */
    fun onPlayed(id: Long) {
        if (id == currentId) return
        previousId = currentId
        currentId = id
    }
}

/** „Jetzt/Weiter“ aus einer Programmliste (beliebige Reihenfolge). */
object NowNext {
    fun pick(programs: List<EpgProgram>, nowMs: Long): Pair<EpgProgram?, EpgProgram?> {
        val sorted = programs.sortedBy { it.startMs }
        val now = sorted.lastOrNull { it.startMs <= nowMs && it.endMs > nowMs }
        val next = sorted.firstOrNull { it.startMs >= (now?.endMs ?: nowMs) && it.startMs > nowMs }
        return now to next
    }
}

/** Eine wählbare Videovariante (HLS-Stufe) aus mpvs `track-list`. */
data class VideoVariant(val id: Int, val label: String, val selected: Boolean, val height: Int)

object VideoVariants {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }

    /** Videospuren aus der JSON-`track-list`, höchste Auflösung zuerst; Fehler → leere Liste. */
    fun parse(text: String?): List<VideoVariant> {
        if (text.isNullOrBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { element ->
            val o = element as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            fun str(key: String) = (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (str("type") != "video") return@mapNotNull null
            val id = str("id")?.toIntOrNull() ?: return@mapNotNull null
            val height = str("demux-h")?.toIntOrNull() ?: 0
            val width = str("demux-w")?.toIntOrNull() ?: 0
            val bitrate = (str("hls-bitrate") ?: str("demux-bitrate"))?.toLongOrNull()
            val size = when {
                height > 0 -> "${height}p"
                width > 0 -> "${width}px"
                else -> str("title") ?: "#$id"
            }
            val rate = bitrate?.takeIf { it > 0 }?.let { String.format(Locale.ROOT, "%.1f Mbit/s", it / 1_000_000.0) }
            VideoVariant(id, listOfNotNull(size, rate, str("codec")).joinToString(" · "), str("selected") == "true", height)
        }.sortedByDescending { it.height }
    }
}
