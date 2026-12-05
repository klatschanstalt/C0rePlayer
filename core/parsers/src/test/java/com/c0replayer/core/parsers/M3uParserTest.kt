package com.c0replayer.core.parsers

import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.parsers.m3u.M3uMapper
import com.c0replayer.core.parsers.m3u.M3uParser
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Test

class M3uParserTest {
    private val parser = M3uParser()

    private val sample = """
        ﻿#EXTM3U url-tvg="https://epg.example.invalid/a.xml.gz,https://epg.example.invalid/b.xml" catchup="shift" catchup-days="3"
        #EXTINF:-1 tvg-id="das.erste.de" tvg-name="Das Erste" tvg-logo="https://logo.example.invalid/1.png" group-title="Deutschland, HD" tvg-chno="1",Das Erste HD
        #EXTVLCOPT:http-user-agent=CustomAgent/1.0
        https://stream.example.invalid/live/1.m3u8
        #EXTINF:-1 tvg-id="sky.sport" catchup="flussonic" catchup-days="7",Sky Sport, Bundesliga
        #EXTGRP:Sport
        https://stream.example.invalid/sky/index.m3u8

        #EXTINF:7200 group-title="Filme",Ein Film (2020)
        https://stream.example.invalid/movie/u/p/42.mkv
        # Kommentar
        #EXTINF:-1,Serie S01E01
        https://stream.example.invalid/series/u/p/77.mp4
        https://stream.example.invalid/raw/ohne-extinf.ts
    """.trimIndent()

    @Test
    fun parsesHeaderAttributesAndEntries() {
        val (header, entries) = parser.parse(sample.byteInputStream()) { h, e -> h to e.toList() }
        assertThat(header.epgUrls).containsExactly("https://epg.example.invalid/a.xml.gz", "https://epg.example.invalid/b.xml")
        assertThat(entries).hasSize(5)

        val first = entries[0]
        assertThat(first.title).isEqualTo("Das Erste HD")
        assertThat(first.tvgId).isEqualTo("das.erste.de")
        assertThat(first.groupTitle).isEqualTo("Deutschland, HD")
        assertThat(first.channelNumber).isEqualTo(1)
        assertThat(first.userAgent).isEqualTo("CustomAgent/1.0")
        assertThat(first.catchup).isEqualTo("shift") // vom Header geerbt
        assertThat(first.catchupDays).isEqualTo(3)
        assertThat(first.kind).isEqualTo(ContentKind.LIVE)

        val sky = entries[1]
        assertThat(sky.title).isEqualTo("Sky Sport, Bundesliga") // Komma im Titel bleibt erhalten
        assertThat(sky.groupTitle).isEqualTo("Sport")
        assertThat(sky.catchup).isEqualTo("flussonic")
        assertThat(sky.catchupDays).isEqualTo(7)

        assertThat(entries[2].kind).isEqualTo(ContentKind.MOVIE)
        assertThat(entries[2].durationSec).isEqualTo(7200)
        assertThat(entries[3].kind).isEqualTo(ContentKind.SERIES)
        assertThat(entries[4].title).isEqualTo("ohne-extinf.ts")
    }

    @Test
    fun mapperCreatesStableIdsAndCatchupTypes() {
        val entries = parser.parse(sample.byteInputStream()) { _, e -> e.toList() }
        val channel = M3uMapper.toChannel(5L, entries[1], 1)
        assertThat(channel.catchupType).isEqualTo(CatchupType.FLUSSONIC)
        assertThat(channel.epgChannelId).isEqualTo("sky.sport")
        assertThat(channel.id).isEqualTo(M3uMapper.toChannel(5L, entries[1], 99).id)
        assertThat(channel.id).isNotEqualTo(M3uMapper.toChannel(6L, entries[1], 1).id)
        assertThat(channel.categoryId).isEqualTo(M3uMapper.categoryId(5L, ContentKind.LIVE, "Sport"))
        assertThat(M3uMapper.parseCatchupType("xc")).isEqualTo(CatchupType.XTREAM)
        assertThat(M3uMapper.parseCatchupType(null, timeshift = 48)).isEqualTo(CatchupType.SHIFT)
    }

    @Test
    fun mapperKeepsPerEntryUserAgentAndReferrer() {
        val entry = com.c0replayer.core.parsers.m3u.M3uEntry(title = "A", url = "http://h.invalid/a.ts", userAgent = " Agent/1\u0000 ", referrer = "http://ref.invalid/")
        val channel = M3uMapper.toChannel(1L, entry, 0)
        assertThat(channel.userAgent).isEqualTo("Agent/1")
        assertThat(channel.referrer).isEqualTo("http://ref.invalid/")
        val vod = M3uMapper.toVod(1L, entry.copy(kind = ContentKind.MOVIE), 0)
        assertThat(vod.userAgent).isEqualTo("Agent/1")
        assertThat(vod.referrer).isEqualTo("http://ref.invalid/")
        val plain = M3uMapper.toChannel(1L, entry.copy(userAgent = null, referrer = null), 0)
        assertThat(plain.userAgent).isNull()
        assertThat(plain.referrer).isNull()
    }

    @Test
    fun detectsGzipTransparently() {
        val bytes = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(sample.toByteArray()) } }.toByteArray()
        val count = parser.parse(bytes.inputStream()) { _, e -> e.count() }
        assertThat(count).isEqualTo(5)
    }

    @Test
    fun streamsHugePlaylistWithoutLoadingIntoMemory() {
        val channels = 150_000 // → 300.001 Zeilen
        val lines = sequence {
            yield("#EXTM3U")
            for (i in 0 until channels) {
                yield("""#EXTINF:-1 tvg-id="ch$i" tvg-logo="https://logo.example.invalid/$i.png" group-title="Gruppe ${i % 250}",Sender Nummer $i""")
                yield("https://stream.example.invalid/live/$i.ts")
            }
        }
        val input = GeneratedInputStream(lines)
        var count = 0
        var groups = HashSet<String>()
        var last: String? = null
        parser.parse(input) { _, entries ->
            for (entry in entries) {
                count++
                groups.add(entry.groupTitle!!)
                last = entry.tvgId
            }
        }
        assertThat(count).isEqualTo(channels)
        assertThat(groups).hasSize(250)
        assertThat(last).isEqualTo("ch${channels - 1}")
        assertThat(input.bytesProduced).isGreaterThan(20_000_000L)
    }
}
