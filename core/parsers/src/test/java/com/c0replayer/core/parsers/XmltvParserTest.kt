package com.c0replayer.core.parsers

import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.xmltv.XmltvChannel
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.c0replayer.core.parsers.xmltv.XmltvProgramme
import com.c0replayer.core.parsers.xmltv.XmltvTime
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class XmltvParserTest {
    private val parser = XmltvParser()

    private val sample = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE tv SYSTEM "xmltv.dtd">
        <tv generator-info-name="test">
          <channel id="das.erste.de">
            <display-name lang="de">Das Erste</display-name>
            <display-name>ARD</display-name>
            <icon src="https://logo.example.invalid/ard.png"/>
          </channel>
          <programme start="20241201201500 +0100" stop="20241201214500 +0100" channel="das.erste.de">
            <title lang="de">Tatort</title>
            <title lang="en">Crime Scene</title>
            <sub-title>Folge &amp; Fall</sub-title>
            <desc><![CDATA[Ein <spannender> Fall.]]></desc>
            <credits><actor>Jemand</actor></credits>
            <category>Krimi</category>
            <episode-num system="xmltv_ns">0.4.0/1</episode-num>
            <icon src="https://img.example.invalid/tatort.jpg"/>
          </programme>
          <programme start="20241201183000" channel="sky.sport">
            <title>FC Bayern München vs. Borussia Dortmund</title>
            <category>Sport</category>
            <category>Fußball</category>
            <live/>
          </programme>
          <programme start="kaputt" channel="x"><title>Ungültig</title></programme>
        </tv>
    """.trimIndent()

    @Test
    fun parsesChannelsAndProgrammes() {
        val items = parser.parse(sample.byteInputStream()) { it.toList() }
        val channel = items.filterIsInstance<XmltvChannel>().single()
        assertThat(channel.displayNames).containsExactly("Das Erste", "ARD").inOrder()
        assertThat(channel.iconUrl).isEqualTo("https://logo.example.invalid/ard.png")

        val programmes = items.filterIsInstance<XmltvProgramme>()
        assertThat(programmes).hasSize(2)
        val tatort = programmes[0]
        assertThat(tatort.title).isEqualTo("Tatort")
        assertThat(tatort.subtitle).isEqualTo("Folge & Fall")
        assertThat(tatort.description).isEqualTo("Ein <spannender> Fall.")
        assertThat(tatort.episodeNum).isEqualTo("S01E05")
        assertThat(tatort.startMs).isEqualTo(XmltvTime.parse("20241201191500 +0000"))
        assertThat(tatort.endMs - tatort.startMs).isEqualTo(90 * 60_000L)

        val match = programmes[1]
        assertThat(match.isLiveFlag).isTrue()
        assertThat(match.endMs - match.startMs).isEqualTo(3_600_000L) // fehlendes stop → 1 h
        assertThat(match.categories).containsExactly("Sport", "Fußball")
    }

    @Test
    fun appliesEpgOffset() {
        val shifted = parser.parse(sample.byteInputStream(), offsetMinutes = 60) { s ->
            s.filterIsInstance<XmltvProgramme>().first()
        }
        assertThat(shifted.startMs).isEqualTo(XmltvTime.parse("20241201201500 +0000"))
    }

    @Test
    fun parsesTimeFormats() {
        assertThat(XmltvTime.parse("20240101000000 +0000")).isEqualTo(1704067200000L)
        assertThat(XmltvTime.parse("20240101010000 +0100")).isEqualTo(1704067200000L)
        assertThat(XmltvTime.parse("20231231190000 -0500")).isEqualTo(1704067200000L)
        assertThat(XmltvTime.parse("202401010000")).isEqualTo(1704067200000L)
        assertThat(XmltvTime.parse("20240101000000")).isEqualTo(1704067200000L)
        assertThat(XmltvTime.parse("invalid")).isNull()
    }

    @Test
    fun streamsLargeXmltvAndClassifiesSport() {
        val classifier = SportEventClassifier()
        val channels = 400
        val programmesPerChannel = 300 // 120.000 Sendungen
        val lines = sequence {
            yield("""<?xml version="1.0" encoding="UTF-8"?>""")
            yield("<tv>")
            for (c in 0 until channels) yield("""<channel id="c$c"><display-name>Kanal $c</display-name></channel>""")
            for (c in 0 until channels) {
                for (p in 0 until programmesPerChannel) {
                    val hour = p % 24
                    val day = 1 + p / 24
                    val start = String.format(java.util.Locale.ROOT, "202412%02d%02d0000 +0000", day, hour)
                    val sport = p % 50 == 0
                    yield("""<programme start="$start" channel="c$c">""")
                    if (sport) {
                        yield("<title>Team A vs. Team B</title><category>Sports</category><live/>")
                    } else {
                        yield("<title>Sendung $p</title><desc>${"Beschreibungstext ".repeat(20)}</desc><category>Unterhaltung</category>")
                    }
                    yield("</programme>")
                }
            }
            yield("</tv>")
        }
        val input = GeneratedInputStream(lines)
        var channelCount = 0
        var programmeCount = 0
        var sportCount = 0
        parser.parse(input) { items ->
            for (item in items) {
                when (item) {
                    is XmltvChannel -> channelCount++
                    is XmltvProgramme -> {
                        programmeCount++
                        if (classifier.classify(item).isSport) sportCount++
                    }
                }
            }
        }
        assertThat(channelCount).isEqualTo(channels)
        assertThat(programmeCount).isEqualTo(channels * programmesPerChannel)
        assertThat(sportCount).isEqualTo(channels * (programmesPerChannel / 50))
        assertThat(input.bytesProduced).isGreaterThan(50_000_000L)
    }
}
