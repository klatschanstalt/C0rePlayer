package com.c0replayer.core.common.diag

import com.c0replayer.core.common.crash.SensitiveDataRedactor

/** Ein Abschnitt des Diagnoseberichts: Schlüssel-Wert-Zeilen plus optionale Liste (Decoder, Protokolle, …). */
data class DiagnosticsSection(
    val title: String,
    val entries: List<Pair<String, String>> = emptyList(),
    val items: List<String> = emptyList(),
)

/**
 * Bereinigt Diagnosetexte vor Export/Teilen: keine Zugangsdaten (über [SensitiveDataRedactor]), keine URLs und
 * Hostnamen, keine Home-Verzeichnisse oder Benutzernamen in Pfaden.
 */
object DiagnosticsSanitizer {
    private val URL = Regex("""\b[a-z][a-z0-9+.-]*://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val HOME_PATH = Regex("""(?:/home/|/Users/|[A-Za-z]:[\\/]Users[\\/])[^/\\\s"']+""", RegexOption.IGNORE_CASE)
    private const val MIN_USER_NAME_LENGTH = 3

    fun sanitize(text: String, homeDir: String? = null, userName: String? = null): String {
        var out = SensitiveDataRedactor.redact(text)
            .replace(URL, "<url>")
            .replace(EMAIL, "<email>")
        if (!homeDir.isNullOrBlank() && homeDir.length > 1) out = out.replace(homeDir, "~")
        out = out.replace(HOME_PATH, "~")
        if (!userName.isNullOrBlank() && userName.length >= MIN_USER_NAME_LENGTH) {
            out = out.replace(Regex("""(?<![A-Za-z0-9])${Regex.escape(userName)}(?![A-Za-z0-9])"""), "<user>")
        }
        return out
    }
}

/** Formatiert Diagnoseabschnitte als Klartext oder JSON (reine Funktionen, JVM-testbar). */
object DiagnosticsFormatter {
    fun toText(title: String, sections: List<DiagnosticsSection>, sanitize: (String) -> String): String = buildString {
        appendLine(sanitize(title))
        sections.forEach { section ->
            appendLine()
            appendLine("== ${sanitize(section.title)} ==")
            section.entries.forEach { (k, v) -> appendLine("${sanitize(k)}: ${sanitize(v).replace('\n', ' ')}") }
            section.items.forEach { appendLine("- ${sanitize(it).replace('\n', ' ')}") }
        }
    }

    fun toJson(title: String, sections: List<DiagnosticsSection>, sanitize: (String) -> String): String = buildString {
        append("{\"report\":").append(quote(sanitize(title))).append(",\"sections\":[")
        sections.forEachIndexed { i, s ->
            if (i > 0) append(',')
            append("{\"title\":").append(quote(sanitize(s.title))).append(",\"entries\":{")
            s.entries.forEachIndexed { j, (k, v) ->
                if (j > 0) append(',')
                append(quote(sanitize(k))).append(':').append(quote(sanitize(v)))
            }
            append("},\"items\":[")
            s.items.forEachIndexed { j, item ->
                if (j > 0) append(',')
                append(quote(sanitize(item)))
            }
            append("]}")
        }
        append("]}")
    }

    internal fun quote(value: String): String = buildString {
        append('"')
        for (c in value) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        append('"')
    }
}
