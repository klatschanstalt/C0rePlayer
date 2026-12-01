package com.c0replayer.core.parsers

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * Schutz gegen Rückfall in hart codierte UI-Texte: Alle sichtbaren Texte gehören in `strings.xml`
 * (Standard Englisch in `values/`, Deutsch in `values-de/`). Der Test durchsucht die Compose-Oberflächen
 * unter `feature/<modul>/src/main` und `app-mobile/src/main/java` statisch nach Aufrufen wie
 * `Text("…")`, `text = "…"`, `contentDescription = "…"` oder `title = "…"` mit einem String-Literal,
 * das nach Entfernen von Template-Ausdrücken (`$name`, `${…}`) noch mindestens einen Buchstaben enthält.
 * Leere Strings und reine Symbole/Trenner (`"•"`, `" · "`, `"–"`, `":"`) bleiben erlaubt.
 */
class HardcodedUiTextTest {

    @Test
    fun checker_flagsHardcodedTextAndIgnoresSymbolsAndTemplates() {
        assertThat(findHardcodedTexts("""Text("Speichern")""")).containsExactly("Speichern")
        assertThat(findHardcodedTexts("""label = { Text( "PIN" ) }""")).containsExactly("PIN")
        assertThat(findHardcodedTexts("""Icon(icon, contentDescription = "Zurück")""")).containsExactly("Zurück")
        assertThat(findHardcodedTexts("""TopAppBar(title = "Downloads")""")).containsExactly("Downloads")
        assertThat(findHardcodedTexts("""ListItem(text = "Noch ${'$'}{count} Sender")""")).containsExactly("Noch ${'$'}{count} Sender")

        assertThat(findHardcodedTexts("""Text("")""")).isEmpty()
        assertThat(findHardcodedTexts("""Text(" · ")""")).isEmpty()
        assertThat(findHardcodedTexts("""Text("–"); Text(":"); Text("•")""")).isEmpty()
        assertThat(findHardcodedTexts("""Text("${'$'}it")""")).isEmpty()
        assertThat(findHardcodedTexts("""Row(text = "${'$'}{a.label()} · ${'$'}{b.size()}")""")).isEmpty()
        assertThat(findHardcodedTexts("""Text(stringResource(R.string.save))""")).isEmpty()
        assertThat(findHardcodedTexts("""// Text("Kommentar")""")).isEmpty()
        assertThat(findHardcodedTexts(""" * Beispiel: Text("KDoc")""")).isEmpty()
        assertThat(findHardcodedTexts("Text(\n    \"Mehrzeilig\",\n)")).containsExactly("Mehrzeilig")
    }

    @Test
    fun uiSources_containNoHardcodedTexts() {
        val root = projectRoot()
        val featureSources = File(root, "feature").listFiles().orEmpty()
            .map { File(it, "src${File.separator}main") }
        val sources = (featureSources + File(root, "app-mobile${File.separator}src${File.separator}main${File.separator}java"))
            .filter { it.isDirectory }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
        assertThat(sources.size).isAtLeast(20)

        val problems = sources.flatMap { file ->
            val path = file.relativeTo(root).invariantSeparatorsPath
            findHardcodedTexts(file.readText())
                .filterNot { literal -> ALLOWLIST[path]?.contains(literal) == true }
                .map { literal -> "$path: \"$literal\"" }
        }
        assertThat(problems).isEmpty()
    }

    private fun projectRoot(): File {
        var dir: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (dir != null && !File(dir, "settings.gradle.kts").exists()) dir = dir.parentFile
        return checkNotNull(dir) { "Projektwurzel nicht gefunden" }
    }

    /**
     * Liefert die Literale aller verdächtigen Aufrufe in [source]. Kommentarzeilen werden vorher entfernt; das
     * Literal darf auf der Folgezeile stehen (`Text(\n    "…",`).
     */
    private fun findHardcodedTexts(source: String): List<String> {
        val code = source.lineSequence()
            .filterNot { line -> line.trimStart().let { it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") } }
            .joinToString("\n")
        return UI_CALL.findAll(code)
            .map { it.groupValues[1] }
            .filter { literal -> containsLetter(stripTemplates(literal)) }
            .toList()
    }

    private fun stripTemplates(literal: String): String =
        literal.replace(TEMPLATE_BLOCK, "").replace(TEMPLATE_NAME, "").replace(ESCAPE, "")

    private fun containsLetter(text: String): Boolean = text.any { it.isLetter() }

    private companion object {
        const val QUOTE = "\""

        /** Einfaches String-Literal ohne Zeilenumbruch; Escapes (`\"`) werden übersprungen. */
        const val LITERAL = QUOTE + """((?:[^"\\\n]|\\.)*)""" + QUOTE

        /** `Text("…")` sowie benannte Parameter `text`, `contentDescription`, `title` mit Literal. */
        val UI_CALL = Regex("""(?:\bText\(\s*|\b(?:text|contentDescription|title)\s*=\s*)$LITERAL""")

        /** `${…}`-Ausdrücke (ohne verschachtelte Klammern – für UI-Code ausreichend). */
        val TEMPLATE_BLOCK = Regex("""\$\{[^}]*\}""")
        val TEMPLATE_NAME = Regex("""\$[A-Za-z_][A-Za-z0-9_]*""")
        val ESCAPE = Regex("""\\.""")

        /**
         * Bewusste Ausnahmen, je mit Begründung: Pfad (relativ zur Projektwurzel) → erlaubte Literale.
         * Markennamen und technische Bezeichner gehören trotzdem bevorzugt als `translatable="false"` in
         * `strings.xml`; hier nur eintragen, wenn das nachweislich nicht möglich ist.
         */
        val ALLOWLIST: Map<String, Set<String>> = mapOf(
            // Derzeit keine Ausnahmen nötig.
        )
    }
}
