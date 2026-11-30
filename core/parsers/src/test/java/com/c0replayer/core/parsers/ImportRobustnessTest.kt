package com.c0replayer.core.parsers

import com.c0replayer.core.parsers.io.CharsetDetector
import com.c0replayer.core.parsers.m3u.M3uParseStats
import com.c0replayer.core.parsers.m3u.M3uParser
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.c0replayer.core.parsers.xmltv.XmltvProgramme
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class ImportRobustnessTest {
    private val m3u = M3uParser()
    private val xmltv = XmltvParser()

    private fun titles(bytes: ByteArray): List<String> = m3u.parse(bytes.inputStream()) { _, entries -> entries.map { it.title }.toList() }

    private val playlist = "#EXTM3U\n#EXTINF:-1,Café Müller\nhttps://s.example.invalid/1.ts\n#EXTINF:-1,Zürich 1\nhttps://s.example.invalid/2.ts\n"

    @Test
    fun latin1Playlist_isDecodedViaFallback() {
        assertThat(titles(playlist.toByteArray(Charsets.ISO_8859_1))).containsExactly("Café Müller", "Zürich 1").inOrder()
    }

    @Test
    fun utf8Playlist_staysUtf8_andBomIsStripped() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + playlist.toByteArray(Charsets.UTF_8)
        assertThat(titles(bytes)).containsExactly("Café Müller", "Zürich 1").inOrder()
        assertThat(CharsetDetector.detect(playlist.toByteArray(Charsets.UTF_8))).isEqualTo(Charsets.UTF_8)
    }

    @Test
    fun utf16Bom_isDetected() {
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + playlist.toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + playlist.toByteArray(Charsets.UTF_16BE)
        assertThat(titles(le)).containsExactly("Café Müller", "Zürich 1").inOrder()
        assertThat(titles(be)).containsExactly("Café Müller", "Zürich 1").inOrder()
    }

    @Test
    fun brokenLines_areCountedAsSkipped() {
        val text = "#EXTM3U\n#EXTINF:-1,A\nhttps://s.example.invalid/a.ts\ngarbage line\n#EXTINF:-1,Ohne URL\n#EXTINF:-1,B\nhttps://s.example.invalid/b.ts\n"
        val stats = M3uParseStats()
        val result = m3u.parse(text.byteInputStream(), stats) { _, entries -> entries.map { it.title }.toList() }
        assertThat(result).containsExactly("A", "B").inOrder()
        assertThat(stats.skipped).isEqualTo(2)
    }

    @Test
    fun invalidUrls_areCountedAsFailed_notSkipped() {
        val text = "#EXTM3U\n#EXTINF:-1,A\nrtsp://s.example.invalid/a\n#EXTINF:-1,B\nfile:///x\n#EXTINF:-1,C\nhttp://\n#EXTINF:-1,D\nudp://@239.0.0.1:1234\n#EXTINF:-1,E\nrtmp://s.example.invalid/live\n"
        val stats = M3uParseStats()
        val result = m3u.parse(text.byteInputStream(), stats) { _, entries -> entries.map { it.title }.toList() }
        assertThat(result).containsExactly("A", "D", "E").inOrder()
        assertThat(stats.failed).isEqualTo(2)
        assertThat(stats.skipped).isEqualTo(0)
    }

    @Test
    fun hugePlaylist_streamsWithoutLoadingAll() {
        val count = 60_000 // 120k+ Zeilen
        val lines = sequence {
            yield("#EXTM3U")
            for (i in 0 until count) {
                yield("#EXTINF:-1 group-title=\"G\",Sender é$i")
                yield("https://s.example.invalid/live/$i.ts")
            }
        }
        val n = m3u.parse(GeneratedInputStream(lines)) { _, entries -> entries.count() }
        assertThat(n).isEqualTo(count)
    }

    private fun programmes(bytes: ByteArray): List<XmltvProgramme> =
        xmltv.parse(bytes.inputStream()) { items -> items.filterIsInstance<XmltvProgramme>().toList() }

    private val epg = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>\n<tv><channel id=\"a\"><display-name>A</display-name></channel>" +
        "<programme start=\"20241201201500 +0000\" stop=\"20241201214500 +0000\" channel=\"a\"><title>Tür öffnen</title></programme></tv>"

    @Test
    fun xmltv_respectsDeclaredEncoding() {
        val list = programmes(epg.toByteArray(Charsets.ISO_8859_1))
        assertThat(list).hasSize(1)
        assertThat(list[0].title).isEqualTo("Tür öffnen")
    }

    @Test
    fun xmltv_xzIsUnpacked() {
        val out = ByteArrayOutputStream()
        XZOutputStream(out, LZMA2Options()).use { it.write(epg.toByteArray(Charsets.ISO_8859_1)) }
        val list = programmes(out.toByteArray())
        assertThat(list).hasSize(1)
        assertThat(list[0].title).isEqualTo("Tür öffnen")
    }
}
