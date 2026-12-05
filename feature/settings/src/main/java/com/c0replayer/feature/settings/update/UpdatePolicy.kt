package com.c0replayer.feature.settings.update

import java.util.concurrent.TimeUnit

/** Reine Entscheidungslogik des In-App-Updaters (JVM-testbar). */
object UpdatePolicy {
    /** Release-Asset der Android-App. */
    const val ASSET = "C0rePlayer-android.apk"
    val AUTO_CHECK_INTERVAL_MS: Long = TimeUnit.HOURS.toMillis(24)

    /** Automatische Prüfung höchstens alle 24 h (und nur, wenn der Schalter an ist). */
    fun isAutoCheckDue(enabled: Boolean, lastCheckMillis: Long, nowMillis: Long): Boolean =
        enabled && (lastCheckMillis <= 0L || nowMillis - lastCheckMillis >= AUTO_CHECK_INTERVAL_MS || nowMillis < lastCheckMillis)

    /** Versionsname ohne Build-Suffix ("2.11.1-debug" -> "2.11.1"). */
    fun cleanVersion(versionName: String): String = versionName.trim().removePrefix("v").substringBefore('-')

    /** Release-Notizen für den Dialog kürzen (Wortgrenze, Auslassungszeichen). */
    fun shortNotes(notes: String, maxChars: Int = 600): String {
        val text = notes.trim()
        if (text.length <= maxChars) return text
        val cut = text.take(maxChars)
        val boundary = cut.lastIndexOfAny(charArrayOf(' ', '\n'))
        return (if (boundary > maxChars / 2) cut.take(boundary) else cut).trimEnd() + "…"
    }
}
