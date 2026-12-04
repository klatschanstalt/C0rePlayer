package com.c0replayer.desktop.app

import com.c0replayer.core.common.crash.SensitiveDataRedactor
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Baut einen lesbaren, bereits bereinigten Absturzbericht (reine Logik, JVM-testbar). */
object DesktopCrashReportFormatter {
    /** Begrenzt sehr lange Berichte (z. B. tiefe Cause-Ketten), damit Kopieren und Speichern zuverlässig klappen. */
    const val MAX_LENGTH = 60_000

    fun format(throwable: Throwable, threadName: String, version: String, timeMs: Long, fatal: Boolean): String {
        val stack = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(timeMs))
        val report = buildString {
            appendLine("C0rePlayer Desktop – ${if (fatal) "Absturzbericht" else "Fehlerbericht (nicht fatal)"}")
            appendLine("Zeit: $time")
            appendLine("App-Version: $version")
            appendLine("System: ${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")})")
            appendLine("Java: ${System.getProperty("java.version")}")
            appendLine("Thread: $threadName")
            appendLine()
            append(stack.trimEnd())
        }
        return SensitiveDataRedactor.redact(report).let {
            if (it.length <= MAX_LENGTH) it else it.take(MAX_LENGTH) + "\n… (gekürzt)"
        }
    }
}

/**
 * Lokales Absturzprotokoll des Desktops (Gegenstück zu `CrashReporter` auf Android): hängt sich vor den bisherigen
 * Uncaught-Exception-Handler, speichert den bereinigten Bericht der letzten Ausnahme in [file] und reicht sie
 * unverändert weiter. Es gibt keinen Upload; der Nutzer kann den Bericht in den Einstellungen ansehen, kopieren,
 * speichern und löschen.
 */
class DesktopCrashLog(private val file: File, private val version: String, private val nowMs: () -> Long = System::currentTimeMillis) {
    fun record(throwable: Throwable, fatal: Boolean, threadName: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(DesktopCrashReportFormatter.format(throwable, threadName, version, nowMs(), fatal), Charsets.UTF_8)
        }
    }

    fun read(): String? = runCatching { file.takeIf { it.isFile }?.readText(Charsets.UTF_8) }.getOrNull()

    fun delete() {
        runCatching { file.delete() }
    }

    fun install() {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            record(throwable, fatal = true, threadName = thread.name)
            previous?.uncaughtException(thread, throwable) ?: throwable.printStackTrace()
        }
    }

    companion object {
        @Volatile
        private var installed = false

        /** Gemeinsame Instanz der laufenden App (Datei `crash-report.txt` im Datenordner). */
        @Volatile
        var current: DesktopCrashLog? = null
            private set

        fun installFor(dataDir: File, version: String): DesktopCrashLog =
            DesktopCrashLog(File(dataDir, "crash-report.txt"), version).also {
                current = it
                it.install()
            }
    }
}
