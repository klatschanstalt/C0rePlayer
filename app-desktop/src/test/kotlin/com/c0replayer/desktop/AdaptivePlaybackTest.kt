package com.c0replayer.desktop

import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.playback.AdaptivePlaybackPolicy
import com.c0replayer.desktop.playback.FailureCategory
import com.c0replayer.desktop.playback.FailureClassifier
import com.c0replayer.desktop.playback.FailureSignal
import com.c0replayer.desktop.playback.PlaybackConfigStore
import com.c0replayer.desktop.playback.PolicyDecision
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdaptivePlaybackTest {
    private fun classify(vararg lines: String, hw: Boolean = false, code: Int = 0, vo: Boolean = false, stalled: Boolean = false) =
        FailureClassifier.classify(FailureSignal(code, lines.toList(), hw, vo, stalled))

    @Test
    fun classifiesHttpAndNetwork() {
        assertEquals(FailureCategory.HTTP_AUTH, classify("[error] ffmpeg: http: HTTP error 401 Unauthorized"))
        assertEquals(FailureCategory.HTTP_AUTH, classify("[error] ffmpeg: HTTP error 403 Forbidden"))
        assertEquals(FailureCategory.NOT_FOUND, classify("[error] ffmpeg: HTTP error 404 Not Found"))
        assertEquals(FailureCategory.NETWORK, classify("[error] ffmpeg: HTTP error 503 Service Unavailable"))
        assertEquals(FailureCategory.NETWORK, classify("[error] ffmpeg: tcp: Connection timed out"))
        assertEquals(FailureCategory.NETWORK, classify("[error] ffmpeg: tcp: Connection refused"))
    }

    @Test
    fun classifiesFormatDecoderRenderer() {
        assertEquals(FailureCategory.UNSUPPORTED_FORMAT, classify("[error] demux: Failed to recognize file format."))
        assertEquals(FailureCategory.UNSUPPORTED_FORMAT, classify(code = -17))
        assertEquals(FailureCategory.DECODER_HW, classify("[error] ffmpeg/video: Failed setup for format vaapi: hwaccel initialisation returned error.", hw = true))
        assertEquals(FailureCategory.DECODER_HW, classify("[error] vd: Error while decoding frame!", hw = true))
        assertEquals(FailureCategory.RENDERER, classify("[fatal] vo/gpu: Failed to initialize OpenGL"))
        assertEquals(FailureCategory.RENDERER, classify("[fatal] cplayer: Error opening/initializing the selected video_out (--vo) device"))
        assertEquals(FailureCategory.RENDERER, classify(vo = true))
        assertEquals(FailureCategory.RENDERER, classify(code = -18))
    }

    @Test
    fun classifiesStallAndUnknown() {
        assertEquals(FailureCategory.STALL, classify(stalled = true))
        assertEquals(FailureCategory.UNKNOWN, classify("[error] cplayer: something odd"))
        // Dekodierfehler ohne aktiven Hardware-Decoder ist kein DECODER_HW.
        assertFalse(classify("[error] vd: Error while decoding frame!", hw = false) == FailureCategory.DECODER_HW)
    }

    @Test
    fun hwdecChainEndsAtNo() {
        val p = AdaptivePlaybackPolicy("auto-safe", RenderMode.Native)
        val first = p.onFailure(FailureCategory.DECODER_HW)
        assertEquals("auto-copy-safe", assertIs<PolicyDecision.Retry>(first).hwdec)
        val second = p.onFailure(FailureCategory.DECODER_HW)
        assertEquals("no", assertIs<PolicyDecision.Retry>(second).hwdec)
        val third = assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.DECODER_HW))
        assertTrue(third.offer.offerExternal)
    }

    @Test
    fun stepLimitApplies() {
        val p = AdaptivePlaybackPolicy("auto-safe", RenderMode.Native, maxSteps = 1)
        assertIs<PolicyDecision.Retry>(p.onFailure(FailureCategory.DECODER_HW))
        assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.DECODER_HW))
    }

    @Test
    fun noRetryForTerminalCategories() {
        val p = AdaptivePlaybackPolicy("auto-safe", RenderMode.Native)
        assertTrue(assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.UNSUPPORTED_FORMAT)).offer.offerExternal)
        assertFalse(assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.HTTP_AUTH)).offer.offerExternal)
        assertFalse(assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.NOT_FOUND)).offer.offerExternal)
        assertEquals(0, p.steps)
    }

    @Test
    fun networkStallUnknownDelegate() {
        val p = AdaptivePlaybackPolicy("auto-safe", RenderMode.Native)
        listOf(FailureCategory.NETWORK, FailureCategory.STALL, FailureCategory.UNKNOWN).forEach {
            assertEquals(PolicyDecision.Delegate, p.onFailure(it))
        }
        assertEquals(0, p.steps)
    }

    @Test
    fun rendererSwitchesToSoftwareOnce() {
        val p = AdaptivePlaybackPolicy("auto-safe", RenderMode.Native)
        val d = assertIs<PolicyDecision.Retry>(p.onFailure(FailureCategory.RENDERER))
        assertTrue(d.switchToSoftwareRender)
        assertEquals("no", d.hwdec)
        assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.RENDERER))
    }

    @Test
    fun diagnosisIsTrimmed() {
        val p = AdaptivePlaybackPolicy("no", RenderMode.Software)
        val offer = assertIs<PolicyDecision.GiveUp>(p.onFailure(FailureCategory.UNSUPPORTED_FORMAT, "x".repeat(1000))).offer
        assertTrue(offer.diagnosis.length < 260)
    }

    @Test
    fun storeUsesHashAndLru() {
        val dir = kotlin.io.path.createTempDirectory("c0re-store").toFile()
        try {
            val file = File(dir, "cfg.txt")
            val store = PlaybackConfigStore(file, maxEntries = 3)
            val url = "http://example.invalid/live/secret-token/1.ts"
            store.put(url, "no")
            assertEquals("no", store.get(url))
            assertFalse(file.readText().contains("secret-token"))
            assertTrue(file.readText().startsWith(PlaybackConfigStore.hash(url)))
            store.put("u2", "a"); store.put("u3", "b")
            store.get(url) // url zuletzt benutzt
            store.put("u4", "c") // u2 fliegt raus
            assertNull(store.get("u2"))
            assertEquals("no", store.get(url))
            assertEquals(3, store.size())
            // Neu laden aus Datei
            val reloaded = PlaybackConfigStore(file, maxEntries = 3)
            assertEquals("c", reloaded.get("u4"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun storeCapsAt500() {
        val dir = kotlin.io.path.createTempDirectory("c0re-store").toFile()
        try {
            val store = PlaybackConfigStore(File(dir, "cfg.txt"))
            repeat(520) { store.put("u$it", "no") }
            assertEquals(500, store.size())
            assertNull(store.get("u0"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
