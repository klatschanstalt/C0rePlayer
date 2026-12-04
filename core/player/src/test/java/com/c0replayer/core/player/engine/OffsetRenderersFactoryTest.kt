package com.c0replayer.core.player.engine

import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.c0replayer.core.player.text.SubtitleOffset
import com.c0replayer.core.player.text.SubtitleOffsetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
class OffsetRenderersFactoryTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun everyTextRendererIsWrappedWithTheSubtitleOffset() {
        val factory = OffsetRenderersFactory(context, SubtitleOffset()) { ctx, _, _ -> DefaultAudioSink.Builder(ctx).build() }
        val renderers = factory.createRenderers(
            Handler(Looper.getMainLooper()),
            object : VideoRendererEventListener {},
            object : AudioRendererEventListener {},
            { _ -> },
            { _ -> },
        )
        val text = renderers.filter { it.trackType == C.TRACK_TYPE_TEXT }
        assertTrue("mindestens ein Text-Renderer erwartet", text.isNotEmpty())
        assertTrue("jeder Text-Renderer muss eingehüllt sein", text.all { it is SubtitleOffsetRenderer })
        assertTrue("kein ungehüllter TextRenderer", renderers.none { it is TextRenderer })
    }

    @Test
    fun wrapperPassesShiftedPositionToTheRealRenderer() {
        val positions = mutableListOf<Long>()
        // Renderer-Attrappe: zeichnet nur auf, mit welcher Position render() aufgerufen wird.
        val delegate = Proxy.newProxyInstance(Renderer::class.java.classLoader, arrayOf(Renderer::class.java)) { _, method, args ->
            when (method.name) {
                "render" -> { positions += args[0] as Long; null }
                "getTrackType" -> C.TRACK_TYPE_TEXT
                "getName" -> "fake"
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    java.lang.Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    else -> null
                }
            }
        } as Renderer
        val offset = SubtitleOffset()
        val wrapped = SubtitleOffsetRenderer(delegate, offset)

        wrapped.render(10_000_000L, 0)            // kein Versatz
        offset.delayMs = 500                       // Untertitel 0,5 s später
        wrapped.render(10_000_000L, 0)
        offset.delayMs = -1_500                    // Untertitel 1,5 s früher
        wrapped.render(10_000_000L, 0)

        assertEquals(listOf(10_000_000L, 9_500_000L, 11_500_000L), positions)
    }
}
