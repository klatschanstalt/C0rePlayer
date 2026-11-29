package com.c0replayer.core.common.crash

import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Umgebungsdaten für den Kopf des Berichts (ohne personenbezogene Daten). */
data class CrashEnvironment(
    val appVersion: String,
    val androidRelease: String,
    val sdkInt: Int,
    val device: String,
)

/** Baut einen lesbaren, bereits geschwärzten Absturzbericht (reine Logik, JVM-testbar). */
object CrashReportFormatter {
    /** Begrenzt sehr lange Berichte (z. B. tiefe Cause-Ketten), damit Kopieren/Teilen zuverlässig klappt. */
    const val MAX_LENGTH = 60_000

    fun format(
        throwable: Throwable,
        threadName: String,
        environment: CrashEnvironment,
        timeMs: Long,
        fatal: Boolean,
    ): String {
        val stack = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(timeMs))
        val report = buildString {
            appendLine("C0rePlayer – ${if (fatal) "Absturzbericht" else "Fehlerbericht (nicht fatal)"}")
            appendLine("Zeit: $time")
            appendLine("App-Version: ${environment.appVersion}")
            appendLine("Android: ${environment.androidRelease} (API ${environment.sdkInt})")
            appendLine("Gerät: ${environment.device}")
            appendLine("Thread: $threadName")
            appendLine()
            append(stack.trimEnd())
        }
        return SensitiveDataRedactor.redact(report).let {
            if (it.length <= MAX_LENGTH) it else it.take(MAX_LENGTH) + "\n… (gekürzt)"
        }
    }
}
