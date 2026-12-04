package com.c0replayer.desktop.mpv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Rendert über die libmpv-Software-Render-API (`MPV_RENDER_API_TYPE_SW`, Format `bgr0`) direkt in den
 * Pixelspeicher einer Skia-Bitmap – ohne Kopie. Doppelpuffer mit Übergabe: in einen Puffer wird erst wieder
 * geschrieben, wenn die UI den zuletzt veröffentlichten gezeichnet hat ([onFrameDrawn]); sonst wird in einen
 * Wegwerfpuffer gerendert (Frame verworfen), damit libmpv nie blockiert.
 */
class SoftwareRenderer internal constructor(
    private val lib: LibMpv,
    mpv: Pointer,
) : AutoCloseable {
    private val context: Pointer
    private val wakeup = Semaphore(0)
    private val running = AtomicBoolean(true)
    private val updateCallback = LibMpv.UpdateCallback { wakeup.release() }
    private val apiType = nativeString("sw")
    private val format = nativeString("bgr0")
    private val sizeMem = Memory(8)
    private val strideMem = Memory(8)
    private val requestedSize = AtomicLong(0)
    private val drawn = AtomicBoolean(true)

    private var buffers: Array<Bitmap>? = null
    private var bufferWidth = 0
    private var bufferHeight = 0
    private var backIndex = 0
    private var scratch: Memory? = null
    private val contextLock = Any()
    private var freed = false

    /** Zuletzt fertig gerendertes Bild; Lesen im Draw-Block löst bei jedem neuen Frame ein Neuzeichnen aus. */
    var image: ImageBitmap? by mutableStateOf(null)
        private set
    var frameNumber: Long by mutableLongStateOf(0L)
        private set

    private val renderedFrames = AtomicLong(0)
    private val droppedFrames = AtomicLong(0)
    private val renderNanos = AtomicLong(0)

    /** Gezeigt / verworfen und mittlere Renderzeit von libmpv je Frame. */
    val stats: String
        get() {
            val total = renderedFrames.get() + droppedFrames.get()
            val ms = if (total == 0L) 0.0 else renderNanos.get() / 1e6 / total
            return "${renderedFrames.get()} / ${droppedFrames.get()}, %.1f ms".format(java.util.Locale.ROOT, ms)
        }

    private val thread: Thread

    init {
        val ref = PointerByReference()
        val params = RenderParams(listOf(LibMpv.RENDER_PARAM_API_TYPE to apiType))
        check(lib.mpv_render_context_create(ref, mpv, params.memory) >= 0) { "mpv_render_context_create failed" }
        context = ref.value
        lib.mpv_render_context_set_update_callback(context, updateCallback, null)
        thread = Thread(::renderLoop, "mpv-render").apply { isDaemon = true; start() }
    }

    private val videoSize = AtomicLong(0)

    /**
     * Native Videogröße: gerendert wird in dieser Größe (höchstens 1080p), sodass libmpv nur die Farbe umrechnet und
     * das Skalieren aufs Fenster Skia beim Zeichnen übernimmt (GPU). Ohne bekannte Videogröße gilt die Fläche.
     */
    fun setVideoSize(width: Int, height: Int) {
        val packed = (width.coerceIn(0, MAX_WIDTH).toLong() shl 32) or height.coerceIn(0, MAX_HEIGHT).toLong()
        if (videoSize.getAndSet(packed) != packed) wakeup.release()
    }

    /** Größe der Zeichenfläche in Pixeln (Rückfall, solange die Videogröße unbekannt ist). */
    fun setSurfaceSize(width: Int, height: Int) {
        val w = width.coerceIn(0, MAX_WIDTH)
        val h = height.coerceIn(0, MAX_HEIGHT)
        if (requestedSize.getAndSet((w.toLong() shl 32) or h.toLong()) != ((w.toLong() shl 32) or h.toLong())) {
            wakeup.release()
        }
    }

    /** Von der UI nach dem Zeichnen von [image] aufrufen. */
    fun onFrameDrawn() {
        drawn.set(true)
    }

    private fun renderLoop() {
        while (running.get()) {
            wakeup.tryAcquire(REDRAW_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            wakeup.drainPermits()
            if (!running.get()) break
            // Render und render_context_free sind per Lock getrennt; nach close() wird nichts mehr gerendert.
            synchronized(contextLock) {
                if (!running.get() || freed) return
                val flags = lib.mpv_render_context_update(context)
                if (flags and LibMpv.RENDER_UPDATE_FRAME == 0L) return@synchronized
                val size = videoSize.get().takeIf { it != 0L } ?: requestedSize.get()
                val width = (size ushr 32).toInt()
                val height = (size and 0xFFFFFFFFL).toInt()
                if (width < 2 || height < 2) return@synchronized
                ensureBuffers(width, height)
                renderFrame(width, height)
            }
        }
    }

    private fun ensureBuffers(width: Int, height: Int) {
        if (buffers != null && width == bufferWidth && height == bufferHeight) return
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        // Alte Puffer NICHT schließen: die Oberfläche kann das zuletzt übergebene Bild noch zeichnen
        // (Zugriff nach Freigabe → SIGSEGV in Skia). Skiko gibt sie frei, sobald sie nicht mehr referenziert sind.
        buffers = Array(2) { Bitmap().apply { allocPixels(info) } }
        bufferWidth = width
        bufferHeight = height
        scratch = Memory(width.toLong() * height * BYTES_PER_PIXEL)
        drawn.set(true)
    }

    private fun renderFrame(width: Int, height: Int) {
        // Kurz auf die UI warten (sie zeichnet mit ~60 Hz), statt das Frame zu verwerfen.
        val waitUntil = System.nanoTime() + HANDOFF_WAIT_NS
        while (!drawn.get() && System.nanoTime() < waitUntil && running.get()) Thread.sleep(1)
        val canPublish = drawn.get()
        val startNs = System.nanoTime()
        val bitmap = buffers!![backIndex]
        val target: Pointer
        val stride: Long
        if (canPublish) {
            val pixmap = bitmap.peekPixels() ?: return
            target = Pointer(pixmap.addr)
            stride = bitmap.rowBytes.toLong()
        } else {
            target = scratch!!
            stride = width.toLong() * BYTES_PER_PIXEL
        }
        sizeMem.setInt(0, width)
        sizeMem.setInt(4, height)
        strideMem.setLong(0, stride)
        val params = RenderParams(
            listOf(
                LibMpv.RENDER_PARAM_SW_SIZE to sizeMem,
                LibMpv.RENDER_PARAM_SW_FORMAT to format,
                LibMpv.RENDER_PARAM_SW_STRIDE to strideMem,
                LibMpv.RENDER_PARAM_SW_POINTER to target,
            ),
        )
        if (lib.mpv_render_context_render(context, params.memory) < 0) return
        renderNanos.addAndGet(System.nanoTime() - startNs)
        if (!canPublish) {
            droppedFrames.incrementAndGet()
            return
        }
        bitmap.notifyPixelsChanged()
        drawn.set(false)
        image = bitmap.asComposeImageBitmap()
        frameNumber = renderedFrames.incrementAndGet()
        backIndex = 1 - backIndex
    }

    override fun close() {
        if (!running.compareAndSet(true, false)) return
        wakeup.release()
        thread.join(JOIN_TIMEOUT_MS)
        // Der Lock wird vom Render-Thread pro Frame gehalten: erst nach dessen Ende (oder Frame) freigeben.
        synchronized(contextLock) {
            if (freed) return
            freed = true
            lib.mpv_render_context_set_update_callback(context, null, null)
            lib.mpv_render_context_free(context)
            // Puffer bewusst nicht schließen (siehe ensureBuffers); Referenz lösen genügt.
            buffers = null
        }
    }

    private companion object {
        const val BYTES_PER_PIXEL = 4
        const val MAX_WIDTH = 1920
        const val MAX_HEIGHT = 1080
        const val REDRAW_TIMEOUT_MS = 100L
        const val JOIN_TIMEOUT_MS = 2_000L
        const val HANDOFF_WAIT_NS = 20_000_000L
    }
}
