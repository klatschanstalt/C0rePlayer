package com.c0replayer.desktop.app

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Löst Android-String-IDs (generiertes `R` der Desktop-Zwillinge, Plugin `c0re.jvm.androidstrings`) in Texte auf –
 * aus denselben `strings.xml` wie auf Android, Deutsch bei deutscher Systemsprache, sonst Englisch.
 */
class AndroidStrings(
    private val names: Map<Int, String>,
    private val resourceDir: String,
    locale: Locale = Locale.getDefault(),
) {
    private val qualifiers = if (locale.language == "de") listOf("values-de", "values") else listOf("values")
    private val tables = ConcurrentHashMap<String, Table>()

    fun get(id: Int, vararg args: Any): String {
        val name = names[id] ?: return "#$id"
        return format(lookup(name, quantity = null), args)
    }

    fun plural(id: Int, quantity: Int, vararg args: Any): String {
        val name = names[id] ?: return "#$id"
        return format(lookup(name, quantity), args)
    }

    private fun lookup(name: String, quantity: Int?): String {
        for (q in qualifiers) {
            val table = tables.getOrPut(q) { load(q) }
            val text = if (quantity == null) table.strings[name.removePrefix("string/")]
            else table.plurals[name.removePrefix("plurals/")]?.let { forms -> forms[if (quantity == 1) "one" else "other"] ?: forms["other"] }
            if (text != null) return text
        }
        return name
    }

    private fun format(text: String, args: Array<out Any>): String {
        val unescaped = text.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
        return if (args.isEmpty()) unescaped else runCatching { String.format(unescaped, *args) }.getOrDefault(unescaped)
    }

    private class Table(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>)

    private fun load(qualifier: String): Table {
        val stream = javaClass.classLoader.getResourceAsStream("$resourceDir/$qualifier/strings.xml")
            ?: return Table(emptyMap(), emptyMap())
        val doc = stream.use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
        val strings = doc.getElementsByTagName("string").let { nodes ->
            (0 until nodes.length).associate { (nodes.item(it) as Element).let { e -> e.getAttribute("name") to e.textContent } }
        }
        val plurals = doc.getElementsByTagName("plurals").let { nodes ->
            (0 until nodes.length).associate { i ->
                val e = nodes.item(i) as Element
                val items = e.getElementsByTagName("item")
                e.getAttribute("name") to (0 until items.length).associate { j ->
                    (items.item(j) as Element).let { it.getAttribute("quantity") to it.textContent }
                }
            }
        }
        return Table(strings, plurals)
    }
}
