package com.c0replayer.core.parsers

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * Android kompiliert Regex mit ICU, Unit-Tests laufen dagegen mit java.util.regex. ICU lehnt
 * geschweifte Klammern ab, die weder maskiert noch Teil einer Mengenangabe (`{2}`, `{1,40}`) oder
 * eines Escapes wie `\p{L}` sind – die JVM akzeptiert sie. Dieser Test prüft deshalb alle
 * Regex-Literale im Produktivcode statisch, damit ein solcher Fehler nicht erst auf dem Gerät auffällt.
 */
class IcuRegexCompatibilityTest {

    @Test
    fun checker_detectsUnescapedBraces() {
        assertThat(icuBraceProblem("""\$?\{([A-Za-z-]+)(?::([^}]*))?}""")).isNotNull()
        assertThat(icuBraceProblem("""a{b""")).isNotNull()
        assertThat(icuBraceProblem("""\$?\{([A-Za-z-]+)(?::([^}]*))?\}""")).isNull()
        assertThat(icuBraceProblem("""^tt\d{5,10}$""")).isNull()
        assertThat(icuBraceProblem("""\p{L}[\p{L}\d.'\s]{1,40}\p{InCombiningDiacriticalMarks}+x{2,}""")).isNull()
    }

    @Test
    fun allProductionRegexLiterals_areIcuCompatible() {
        val sources = projectRoot().walkTopDown()
            .onEnter { it.name != "build" && it.name != "test" && !it.name.startsWith(".") }
            .filter { it.isFile && it.extension == "kt" && "${File.separator}src${File.separator}main${File.separator}" in it.path }
            .toList()
        assertThat(sources).isNotEmpty()

        val patterns = sources.flatMap { file -> extractRegexLiterals(file.readText()).map { file to it } }
        assertThat(patterns.size).isAtLeast(5)

        val problems = patterns.mapNotNull { (file, pattern) ->
            icuBraceProblem(pattern)?.let { "${file.relativeTo(projectRoot())}: $it in /$pattern/" }
        }
        assertThat(problems).isEmpty()
    }

    private fun projectRoot(): File {
        var dir: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (dir != null && !File(dir, "settings.gradle.kts").exists()) dir = dir.parentFile
        return checkNotNull(dir) { "Projektwurzel nicht gefunden" }
    }

    /** Liefert die Muster von `Regex(<literal> + <literal>…)` und `<literal>.toRegex()`. */
    private fun extractRegexLiterals(source: String): List<String> {
        // Ohne Alternation in der Schleife: java.util.regex würde sonst pro Zeichen rekursiv
        // backtracken und bei langen Strings einen StackOverflowError werfen.
        val literal = """(?:"{3}[\s\S]*?"{3}|"[^"\\\n]*+(?:\\.[^"\\\n]*+)*+")"""
        val ctor = Regex("""\bRegex\(\s*($literal(?:\s*\+\s*$literal)*)""")
        val ext = Regex("""($literal)\.toRegex\(""")
        val part = Regex(literal)
        return (ctor.findAll(source) + ext.findAll(source)).map { match ->
            // Kotlin-String-Templates (`${...}`) sind zur Laufzeit eingesetzter Text, keine Regex-Klammern.
            part.findAll(match.groupValues[1]).joinToString("") { decode(it.value) }.replace(template, "X")
        }.toList()
    }

    private val template = Regex("""(?<!\\)\$\{[^}]*}""")

    private fun decode(literal: String): String =
        if (literal.startsWith("\"\"\"")) {
            literal.removeSurrounding("\"\"\"")
        } else {
            val body = literal.removeSurrounding("\"")
            buildString {
                var i = 0
                while (i < body.length) {
                    val c = body[i]
                    if (c == '\\' && i + 1 < body.length) {
                        append(
                            when (val n = body[i + 1]) {
                                'n' -> '\n'
                                't' -> '\t'
                                else -> n
                            },
                        )
                        i += 2
                    } else {
                        append(c)
                        i++
                    }
                }
            }
        }

    /** Gibt eine Beschreibung zurück, wenn das Muster für ICU ungültige geschweifte Klammern enthält. */
    private fun icuBraceProblem(pattern: String): String? {
        val quantifier = Regex("""\{\d+(,\d*)?\}""")
        var classDepth = 0
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' -> {
                    val next = pattern.getOrNull(i + 1)
                    i += if (next in listOf('p', 'P', 'N', 'x') && pattern.getOrNull(i + 2) == '{') {
                        val close = pattern.indexOf('}', i + 3)
                        if (close < 0) return "offenes \\$next{ an Index $i"
                        close - i + 1
                    } else {
                        2
                    }
                    continue
                }
                c == '[' -> classDepth++
                c == ']' && classDepth > 0 -> classDepth--
                classDepth > 0 -> Unit
                c == '{' -> {
                    val match = quantifier.find(pattern, i)?.takeIf { it.range.first == i }
                        ?: return "unmaskierte '{' an Index $i"
                    i += match.value.length
                    continue
                }
                c == '}' -> return "unmaskierte '}' an Index $i"
            }
            i++
        }
        return null
    }
}
