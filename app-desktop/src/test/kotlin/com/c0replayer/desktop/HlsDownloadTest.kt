package com.c0replayer.desktop

import com.c0replayer.desktop.app.HlsDownloader
import com.c0replayer.desktop.app.HlsException
import com.c0replayer.desktop.app.HlsFailure
import com.c0replayer.desktop.app.HlsParser
import com.c0replayer.desktop.app.HlsSidecar
import com.c0replayer.desktop.app.HlsVariant
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer

/** HLS-Download (VOD) gegen einen lokalen MockWebServer: Verkettung, fMP4, BYTERANGE, AES-128, Fortsetzen. */
class HlsDownloadTest {
    private lateinit var server: MockWebServer
    private lateinit var dir: File
    private val routes = ConcurrentHashMap<String, (RecordedRequest) -> MockResponse>()
    private val hits = ConcurrentHashMap<String, AtomicInteger>()
    private val seenAgents = java.util.Collections.synchronizedList(ArrayList<String?>())
    private val client = OkHttpClient()

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("hls-test").toFile()
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty().substringBefore('?')
                hits.computeIfAbsent(path) { AtomicInteger() }.incrementAndGet()
                seenAgents += request.getHeader("User-Agent")
                return routes[path]?.invoke(request) ?: MockResponse().setResponseCode(404)
            }
        }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.shutdown()
        dir.deleteRecursively()
    }

    private fun url(path: String) = server.url(path).toString()

    private fun bytesResponse(b: ByteArray) = MockResponse().setBody(Buffer().write(b))

    private fun serve(path: String, body: ByteArray) {
        routes[path] = { bytesResponse(body) }
    }

    private fun text(path: String, body: String) {
        routes[path] = { MockResponse().setHeader("Content-Type", "application/vnd.apple.mpegurl").setBody(body) }
    }

    private fun rnd(n: Int, seed: Int) = Random(seed).nextBytes(n)

    private fun downloader(parallel: Int = 3, agents: List<String> = emptyList(), maxHeight: Int? = null) =
        HlsDownloader(client, agents, null, parallel, maxHeight, retryDelayMs = 1L)

    private fun run(d: HlsDownloader, path: String, name: String = "out") =
        runBlocking { d.download(url(path), File(dir, name)) }

    private fun media(vararg lines: String, end: Boolean = true) =
        (listOf("#EXTM3U", "#EXT-X-VERSION:3", "#EXT-X-TARGETDURATION:4") + lines + (if (end) listOf("#EXT-X-ENDLIST") else emptyList()))
            .joinToString("\n")

    @Test
    fun `Media-Playlist - TS-Segmente werden byte-genau verkettet`() {
        val segs = (0 until 5).map { rnd(1000 + it * 37, it) }
        segs.forEachIndexed { i, b -> serve("/s$i.ts", b) }
        text("/m.m3u8", media(*segs.indices.flatMap { listOf("#EXTINF:4.0,", "s$it.ts") }.toTypedArray()))
        val res = run(downloader(), "/m.m3u8")
        assertEquals("ts", res.video.extension)
        assertNull(res.audio)
        assertContentEquals(segs.reduce { a, b -> a + b }, res.video.readBytes())
        assertTrue(dir.listFiles()!!.none { it.name.endsWith(".part") || it.name.endsWith(".hls") })
    }

    @Test
    fun `Master-Playlist - waehlt die Variante mit der hoechsten Bandbreite`() {
        val low = rnd(500, 1)
        val high = rnd(800, 2)
        serve("/low0.ts", low)
        serve("/high0.ts", high)
        text("/low.m3u8", media("#EXTINF:4,", "low0.ts"))
        text("/high.m3u8", media("#EXTINF:4,", "high0.ts"))
        text(
            "/master.m3u8",
            "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\nlow.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080\nhigh.m3u8\n",
        )
        assertContentEquals(high, run(downloader(), "/master.m3u8").video.readBytes())
        // Mit Hoehenlimit 480 gewinnt die kleine Variante.
        assertContentEquals(low, run(downloader(maxHeight = 480), "/master.m3u8", "out2").video.readBytes())
    }

    @Test
    fun `Master-Playlist - separate Audio-Rendition wird als zweite Datei geladen`() {
        val v = rnd(700, 3)
        val a = rnd(300, 4)
        serve("/v0.ts", v)
        serve("/a0.ts", a)
        text("/v.m3u8", media("#EXTINF:4,", "v0.ts"))
        text("/a.m3u8", media("#EXTINF:4,", "a0.ts"))
        text(
            "/master.m3u8",
            "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"aud\",NAME=\"Deutsch\",LANGUAGE=\"de\",DEFAULT=YES,AUTOSELECT=YES,URI=\"a.m3u8\"\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720,AUDIO=\"aud\"\nv.m3u8\n",
        )
        val res = run(downloader(), "/master.m3u8")
        assertContentEquals(v, res.video.readBytes())
        val audio = assertNotNull(res.audio)
        assertContentEquals(a, audio.readBytes())
        assertEquals(audio, HlsSidecar.audioFor(res.video))
    }

    @Test
    fun `fMP4 mit EXT-X-MAP - Init-Segment steht einmal vorn, Ausgabe ist mp4`() {
        val init = rnd(120, 5)
        val s0 = rnd(900, 6)
        val s1 = rnd(950, 7)
        serve("/init.mp4", init)
        serve("/s0.m4s", s0)
        serve("/s1.m4s", s1)
        text("/m.m3u8", media("#EXT-X-MAP:URI=\"init.mp4\"", "#EXTINF:4,", "s0.m4s", "#EXTINF:4,", "s1.m4s"))
        val res = run(downloader(), "/m.m3u8")
        assertEquals("mp4", res.video.extension)
        assertContentEquals(init + s0 + s1, res.video.readBytes())
        assertEquals(1, hits["/init.mp4"]!!.get())
    }

    @Test
    fun `BYTERANGE - Bereiche einer Datei, auch ohne Offset, werden korrekt geladen`() {
        val blob = rnd(3000, 8)
        routes["/blob.ts"] = { req ->
            val r = req.getHeader("Range")!!.removePrefix("bytes=").split('-')
            val from = r[0].toInt()
            val to = r[1].toInt()
            MockResponse().setResponseCode(206).setBody(Buffer().write(blob.copyOfRange(from, to + 1)))
        }
        text(
            "/m.m3u8",
            media("#EXTINF:4,", "#EXT-X-BYTERANGE:1000@0", "blob.ts", "#EXTINF:4,", "#EXT-X-BYTERANGE:1200", "blob.ts", "#EXTINF:4,", "#EXT-X-BYTERANGE:800", "blob.ts"),
        )
        assertContentEquals(blob, run(downloader(), "/m.m3u8").video.readBytes())
    }

    private fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(plain)
    }

    @Test
    fun `AES-128 - Entschluesselung mit IV aus Tag und aus Sequenznummer`() {
        val key = rnd(16, 9)
        val iv0 = rnd(16, 10)
        val p0 = rnd(2049, 11)
        val p1 = rnd(1500, 12)
        serve("/key.bin", key)
        serve("/e0.ts", encrypt(p0, key, iv0))
        // Segment 1 ohne IV im Tag: IV = Mediensequenz (hier 7 + 1 = 8).
        serve("/e1.ts", encrypt(p1, key, HlsParser.ivFromSequence(8)))
        val ivHex = "0x" + iv0.joinToString("") { "%02x".format(it) }
        text(
            "/m.m3u8",
            media(
                "#EXT-X-MEDIA-SEQUENCE:7",
                "#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\",IV=$ivHex", "#EXTINF:4,", "e0.ts",
                "#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"", "#EXTINF:4,", "e1.ts",
            ),
        )
        assertContentEquals(p0 + p1, run(downloader(), "/m.m3u8").video.readBytes())
    }

    @Test
    fun `Live-Playlist ohne ENDLIST wird abgelehnt`() {
        serve("/s0.ts", rnd(10, 1))
        text("/m.m3u8", media("#EXTINF:4,", "s0.ts", end = false))
        val e = assertFailsWith<HlsException> { run(downloader(), "/m.m3u8") }
        assertEquals(HlsFailure.LIVE, e.failure)
        assertEquals(0, hits["/s0.ts"]?.get() ?: 0)
    }

    @Test
    fun `SAMPLE-AES und DRM-Schluesselformate werden abgelehnt`() {
        serve("/s0.ts", rnd(10, 1))
        text("/m.m3u8", media("#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"k\",KEYFORMAT=\"identity\"", "#EXTINF:4,", "s0.ts"))
        assertEquals(HlsFailure.DRM, assertFailsWith<HlsException> { run(downloader(), "/m.m3u8") }.failure)
        text("/n.m3u8", media("#EXT-X-KEY:METHOD=AES-128,URI=\"skd://x\",KEYFORMAT=\"com.apple.streamingkeydelivery\"", "#EXTINF:4,", "s0.ts"))
        assertEquals(HlsFailure.DRM, assertFailsWith<HlsException> { run(downloader(), "/n.m3u8", "out2") }.failure)
    }

    @Test
    fun `Fortsetzen nach Abbruch - bereits geladene Segmente werden uebersprungen`() {
        val segs = (0 until 5).map { rnd(600 + it, 20 + it) }
        segs.forEachIndexed { i, b -> serve("/s$i.ts", b) }
        val broken = java.util.concurrent.atomic.AtomicBoolean(true)
        routes["/s2.ts"] = {
            if (broken.get()) {
                Thread.sleep(300) // Segment 0/1 koennen vorher angehaengt werden
                MockResponse().setResponseCode(500)
            } else {
                bytesResponse(segs[2])
            }
        }
        text("/m.m3u8", media(*segs.indices.flatMap { listOf("#EXTINF:4,", "s$it.ts") }.toTypedArray()))

        val e = assertFailsWith<HlsException> { run(downloader(), "/m.m3u8") }
        assertEquals(HlsFailure.NETWORK, e.failure)
        assertTrue(File(dir, "out.hls").isFile, "Sidecar muss den Fortschritt halten")
        val firstHits0 = hits["/s0.ts"]!!.get()

        broken.set(false)
        val res = run(downloader(), "/m.m3u8")
        assertContentEquals(segs.reduce { a, b -> a + b }, res.video.readBytes())
        assertEquals(firstHits0, hits["/s0.ts"]!!.get(), "Segment 0 darf nicht erneut geladen werden")
        assertEquals(1, hits["/s1.ts"]!!.get())
    }

    @Test
    fun `Segment-Wiederholung - kurzer Serverfehler wird nach Backoff ueberwunden`() {
        val b = rnd(400, 30)
        val calls = AtomicInteger()
        routes["/s0.ts"] = { if (calls.incrementAndGet() < 3) MockResponse().setResponseCode(503) else bytesResponse(b) }
        text("/m.m3u8", media("#EXTINF:4,", "s0.ts"))
        assertContentEquals(b, run(downloader(), "/m.m3u8").video.readBytes())
        assertEquals(3, calls.get())
    }

    @Test
    fun `User-Agent-Liste - bei 403 wird der naechste Eintrag verwendet`() {
        val b = rnd(100, 31)
        routes["/m.m3u8"] = { req ->
            if (req.getHeader("User-Agent") == "UA-A") MockResponse().setResponseCode(403)
            else MockResponse().setBody(media("#EXTINF:4,", "s0.ts"))
        }
        routes["/s0.ts"] = { req -> if (req.getHeader("User-Agent") == "UA-B") bytesResponse(b) else MockResponse().setResponseCode(403) }
        assertContentEquals(b, run(downloader(agents = listOf("UA-A", "UA-B")), "/m.m3u8").video.readBytes())
    }

    @Test
    fun `Parser - Variantenwahl und IV aus Sequenznummer`() {
        val v = listOf(HlsVariant("a", 1_000, 360, null), HlsVariant("b", 5_000, 1080, null), HlsVariant("c", 2_500, 720, null))
        assertEquals("b", HlsParser.pickVariant(v)!!.url)
        assertEquals("c", HlsParser.pickVariant(v, 720)!!.url)
        assertEquals("a", HlsParser.pickVariant(v, 240)!!.url)
        val iv = HlsParser.ivFromSequence(0x0102L)
        assertEquals(16, iv.size)
        assertEquals(2, iv[15].toInt())
        assertEquals(1, iv[14].toInt())
        assertTrue(HlsParser.isHlsUrl("https://h/x/y.M3U8?token=1"))
        assertTrue(HlsParser.looksLikeHls("﻿#EXTM3U\n"))
    }
}
