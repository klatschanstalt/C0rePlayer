package com.c0replayer.core.parsers.xmltv

import com.c0replayer.core.parsers.io.StreamSupport
import java.io.InputStream
import javax.inject.Inject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Event-basierter Streaming-Parser für XMLTV (auch >100 MB, optional gzip-komprimiert).
 *
 * Nutzt [XmlPullParser] statt DOM: Es wird nie der gesamte Baum aufgebaut, sondern Element für Element
 * gelesen und als lazy [Sequence] ausgegeben. Die Sequenz muss innerhalb von [parse] konsumiert werden.
 */
class XmltvParser(
    private val parserFactory: () -> XmlPullParser,
) {
    @Inject
    constructor() : this(::platformPullParser)

    /**
     * @param offsetMinutes manueller EPG-Zeitversatz (Quelle + global), wird auf Start/Ende addiert.
     * @param maxDescriptionLength begrenzt lange Beschreibungen, damit die Datenbank klein bleibt.
     */
    inline fun <R> parse(
        input: InputStream,
        offsetMinutes: Int = 0,
        maxDescriptionLength: Int = 2_000,
        stats: XmltvParseStats? = null,
        block: (Sequence<XmltvItem>) -> R,
    ): R = StreamSupport.maybeGunzip(input).use { stream ->
        block(items(stream, offsetMinutes, maxDescriptionLength, stats))
    }

    fun items(input: InputStream, offsetMinutes: Int = 0, maxDescriptionLength: Int = 2_000, stats: XmltvParseStats? = null): Sequence<XmltvItem> = sequence {
        val parser = parserFactory()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null) // Encoding aus BOM/XML-Deklaration
        val offsetMs = offsetMinutes * 60_000L

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> readChannel(parser)?.let { yield(it) }
                    "programme" -> readProgramme(parser, offsetMs, maxDescriptionLength, stats)?.let { yield(it) }
                }
            }
            event = parser.next()
        }
    }

    private fun readChannel(parser: XmlPullParser): XmltvChannel? {
        val id = parser.getAttributeValue(null, "id")?.trim()
        val names = ArrayList<String>(2)
        var icon: String? = null
        val depth = parser.depth
        while (true) {
            val event = parser.next()
            if (event == XmlPullParser.END_DOCUMENT || (event == XmlPullParser.END_TAG && parser.depth == depth)) break
            if (event != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "display-name" -> readText(parser)?.let(names::add)
                "icon" -> icon = icon ?: parser.getAttributeValue(null, "src")
                else -> skip(parser)
            }
        }
        if (id.isNullOrEmpty()) return null
        return XmltvChannel(id, names, icon)
    }

    private fun readProgramme(parser: XmlPullParser, offsetMs: Long, maxDescriptionLength: Int, stats: XmltvParseStats?): XmltvProgramme? {
        val channel = parser.getAttributeValue(null, "channel")?.trim()
        val start = XmltvTime.parse(parser.getAttributeValue(null, "start"))
        val stop = XmltvTime.parse(parser.getAttributeValue(null, "stop"))
        var title: String? = null
        var subtitle: String? = null
        var desc: String? = null
        val categories = ArrayList<String>(2)
        var icon: String? = null
        var episodeNum: String? = null
        var episodePriority = Int.MAX_VALUE
        var live = false
        var premiere = false

        val depth = parser.depth
        while (true) {
            val event = parser.next()
            if (event == XmlPullParser.END_DOCUMENT || (event == XmlPullParser.END_TAG && parser.depth == depth)) break
            if (event != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "title" -> readText(parser).let { if (title == null) title = it }
                "sub-title" -> readText(parser).let { if (subtitle == null) subtitle = it }
                "desc" -> readText(parser).let { if (desc == null) desc = it?.take(maxDescriptionLength) }
                "category" -> readText(parser)?.let(categories::add)
                "icon" -> {
                    icon = icon ?: parser.getAttributeValue(null, "src")
                    skip(parser)
                }
                "episode-num" -> {
                    val system = parser.getAttributeValue(null, "system")
                    val value = readText(parser)
                    val priority = when (system) {
                        "onscreen" -> 0
                        "xmltv_ns" -> 1
                        else -> 2
                    }
                    if (value != null && priority < episodePriority) {
                        episodeNum = if (system == "xmltv_ns") formatXmltvNs(value) ?: value else value
                        episodePriority = priority
                    }
                }
                "live" -> {
                    live = true
                    skip(parser)
                }
                "premiere" -> {
                    premiere = true
                    skip(parser)
                }
                else -> skip(parser)
            }
        }
        if (start == null) {
            stats?.let { it.failed++ } // Startzeit fehlt oder ist nicht parsebar
            return null
        }
        if (channel.isNullOrEmpty() || title.isNullOrBlank()) {
            stats?.let { it.skipped++ }
            return null
        }
        // Fehlendes oder ungültiges Ende → Standarddauer 1 h, wird beim Import ggf. durch Folgesendung gekürzt.
        val end = stop?.takeIf { it > start } ?: (start + 3_600_000L)
        return XmltvProgramme(
            channelId = channel,
            startMs = start + offsetMs,
            endMs = end + offsetMs,
            title = title.trim(),
            subtitle = subtitle,
            description = desc,
            categories = categories,
            iconUrl = icon,
            episodeNum = episodeNum,
            isLiveFlag = live,
            isPremiere = premiere,
        )
    }

    /** Liest den Textinhalt des aktuellen Elements; verschachtelte Elemente werden übersprungen. */
    private fun readText(parser: XmlPullParser): String? {
        val depth = parser.depth
        val builder = StringBuilder()
        while (true) {
            val event = parser.next()
            when {
                event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT -> builder.append(parser.text)
                event == XmlPullParser.START_TAG -> skip(parser)
                event == XmlPullParser.END_DOCUMENT -> break
                event == XmlPullParser.END_TAG && parser.depth == depth -> break
            }
        }
        return builder.toString().trim().ifEmpty { null }
    }

    private fun skip(parser: XmlPullParser) {
        if (parser.eventType != XmlPullParser.START_TAG) return
        var depth = 1
        while (depth != 0) {
            when (parser.next()) {
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    companion object {
        /** xmltv_ns "1.4.0/1" (0-basiert) → "S02E05". */
        fun formatXmltvNs(value: String): String? {
            val parts = value.split('.')
            if (parts.size < 2) return null
            val season = parts[0].substringBefore('/').trim().toIntOrNull()
            val episode = parts[1].substringBefore('/').trim().toIntOrNull()
            return when {
                season != null && episode != null -> String.format(java.util.Locale.ROOT, "S%02dE%02d", season + 1, episode + 1)
                episode != null -> String.format(java.util.Locale.ROOT, "E%02d", episode + 1)
                else -> null
            }
        }
    }
}

/**
 * XmlPull-Parser der Plattform: auf Android die eingebaute KXmlParser-Implementierung (wie `android.util.Xml`),
 * auf dem Desktop kxml2. DOCTYPE-Verarbeitung wie bei `android.util.Xml.newPullParser()`, sofern unterstützt.
 */
fun platformPullParser(): XmlPullParser = XmlPullParserFactory.newInstance().newPullParser().apply {
    try {
        setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, true)
    } catch (_: XmlPullParserException) {
        // kxml2 auf dem Desktop kennt das Feature nicht; DOCTYPE wird dort übersprungen.
    }
}
