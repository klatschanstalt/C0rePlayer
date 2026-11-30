package com.c0replayer.core.player.recording

import org.json.JSONObject

enum class RecordingStatus { RECORDING, COMPLETED, FAILED, PROTECTED }

/** Container der aufgenommenen Datei: MPEG-TS (TS-Streams, HLS mit TS-Segmenten) oder fragmentiertes MP4. */
enum class RecordedContainer(val extension: String) { TS("ts"), MP4("mp4") }

/**
 * Eine lokale Aufnahme. Metadaten liegen als JSON neben der Datei (`<id>.json`) – keine Datenbank-
 * Migration nötig, und Aufnahmen bleiben auch ohne App-Datenbank zuordenbar.
 */
data class Recording(
    val id: String,
    val title: String,
    val channelId: Long,
    val startedAt: Long,
    val endedAt: Long? = null,
    val status: RecordingStatus = RecordingStatus.RECORDING,
    val fileName: String,
    val sizeBytes: Long = 0,
    /** Geplantes Ende (Sendungsende + Nachlauf oder Höchstdauer). */
    val plannedEndAt: Long? = null,
    val error: String? = null,
) {
    val isPlayable: Boolean get() = status == RecordingStatus.COMPLETED && sizeBytes > 0

    fun toJson(): String = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("channelId", channelId)
        .put("startedAt", startedAt)
        .apply { endedAt?.let { put("endedAt", it) } }
        .put("status", status.name)
        .put("fileName", fileName)
        .put("sizeBytes", sizeBytes)
        .apply { plannedEndAt?.let { put("plannedEndAt", it) } }
        .apply { error?.let { put("error", it) } }
        .toString()

    companion object {
        /** Schlüssel für die Player-Navigation (`progressKey`), damit keine eigene Route nötig ist. */
        const val PLAYER_KEY_PREFIX = "recording:"

        fun playerKey(id: String) = PLAYER_KEY_PREFIX + id

        fun idFromPlayerKey(key: String?): String? = key?.takeIf { it.startsWith(PLAYER_KEY_PREFIX) }?.removePrefix(PLAYER_KEY_PREFIX)?.takeIf { it.isNotBlank() }

        fun fromJson(text: String): Recording? = try {
            val json = JSONObject(text)
            Recording(
                id = json.getString("id"),
                title = json.optString("title"),
                channelId = json.optLong("channelId"),
                startedAt = json.optLong("startedAt"),
                endedAt = json.optLong("endedAt", -1).takeIf { it >= 0 },
                status = runCatching { RecordingStatus.valueOf(json.optString("status")) }.getOrDefault(RecordingStatus.FAILED),
                fileName = json.getString("fileName"),
                sizeBytes = json.optLong("sizeBytes"),
                plannedEndAt = json.optLong("plannedEndAt", -1).takeIf { it >= 0 },
                error = json.optString("error").takeIf { it.isNotEmpty() },
            )
        } catch (_: Exception) {
            null
        }
    }
}

/** Was aufgenommen werden soll. */
data class RecordingRequest(
    val channelId: Long,
    val title: String,
    val url: String,
    val userAgent: String?,
    val referrer: String?,
    /** Absoluter Endzeitpunkt (ms seit Epoch). */
    val endAtMs: Long,
)
