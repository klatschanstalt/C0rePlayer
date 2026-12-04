package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.c0replayer.core.designsystem.R
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Desktop-Gegenstück zu den Android-only-APIs `stringResource(Int)`/`pluralStringResource`: löst IDs des generierten
 * `R` (Plugin `c0re.jvm.androidstrings`) aus denselben `strings.xml` wie auf Android auf. Deutsch bei deutscher
 * Systemsprache, sonst Englisch.
 */
@Composable
@ReadOnlyComposable
fun stringResource(id: Int): String = DesktopStrings.get(id)

@Composable
@ReadOnlyComposable
fun stringResource(id: Int, vararg formatArgs: Any): String = DesktopStrings.get(id, *formatArgs)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int): String = DesktopStrings.plural(id, count, count)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int, vararg formatArgs: Any): String = DesktopStrings.plural(id, count, *formatArgs)

internal object DesktopStrings {
    /** Für Tests überschreibbar. */
    @Volatile
    var locale: Locale = Locale.getDefault()

    private class Table(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>)

    private val tables = ConcurrentHashMap<String, Table>()

    fun get(id: Int, vararg args: Any): String {
        val name = R.names[id] ?: return "#$id"
        return format(lookup(name, null), args)
    }

    fun plural(id: Int, quantity: Int, vararg args: Any): String {
        val name = R.names[id] ?: return "#$id"
        return format(lookup(name, quantity), args)
    }

    private fun lookup(name: String, quantity: Int?): String {
        val qualifiers = if (locale.language == "de") listOf("values-de", "values") else listOf("values")
        for (q in qualifiers) {
            val table = tables.getOrPut(q) { load(q) }
            val text = if (quantity == null) table.strings[name.removePrefix("string/")]
            else table.plurals[name.removePrefix("plurals/")]?.let { it[if (quantity == 1) "one" else "other"] ?: it["other"] }
            if (text != null) return text
        }
        return name
    }

    private fun format(text: String, args: Array<out Any>): String {
        val unescaped = text.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
        return if (args.isEmpty()) unescaped else runCatching { String.format(unescaped, *args) }.getOrDefault(unescaped)
    }

    private fun load(qualifier: String): Table {
        val stream = DesktopStrings::class.java.classLoader.getResourceAsStream("${R.RESOURCE_DIR}/$qualifier/strings.xml")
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
