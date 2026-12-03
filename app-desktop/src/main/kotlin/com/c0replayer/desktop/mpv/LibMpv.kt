package com.c0replayer.desktop.mpv

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.io.File

/**
 * Schlanke JNA-Bindung an die libmpv-Client-API (client.h, render.h). Nur die Funktionen, die der Desktop-Player
 * braucht. Strings werden als UTF-8 übergeben (libmpv erwartet UTF-8, auch unter Windows).
 */
@Suppress("FunctionName", "kotlin:S100")
interface LibMpv : Library {
    fun mpv_client_api_version(): NativeLong
    fun mpv_error_string(error: Int): String?
    fun mpv_free(data: Pointer)

    fun mpv_create(): Pointer?
    fun mpv_initialize(ctx: Pointer): Int
    fun mpv_terminate_destroy(ctx: Pointer)
    fun mpv_wakeup(ctx: Pointer)

    fun mpv_set_option_string(ctx: Pointer, name: String, data: String): Int
    fun mpv_set_property_string(ctx: Pointer, name: String, data: String): Int
    fun mpv_get_property_string(ctx: Pointer, name: String): Pointer?

    /** `args` muss mit `null` enden (char**-Array). */
    fun mpv_command(ctx: Pointer, args: Array<String?>): Int
    fun mpv_request_log_messages(ctx: Pointer, minLevel: String): Int
    fun mpv_wait_event(ctx: Pointer, timeout: Double): Pointer?

    fun mpv_render_context_create(res: PointerByReference, mpv: Pointer, params: Pointer): Int
    fun mpv_render_context_set_update_callback(ctx: Pointer, callback: UpdateCallback?, data: Pointer?)
    fun mpv_render_context_update(ctx: Pointer): Long
    fun mpv_render_context_render(ctx: Pointer, params: Pointer): Int
    fun mpv_render_context_free(ctx: Pointer)

    fun interface UpdateCallback : Callback {
        fun invoke(data: Pointer?)
    }

    companion object {
        const val EVENT_NONE = 0
        const val EVENT_SHUTDOWN = 1
        const val EVENT_LOG_MESSAGE = 2
        const val EVENT_END_FILE = 7
        const val EVENT_FILE_LOADED = 8
        const val EVENT_PLAYBACK_RESTART = 21

        const val END_FILE_REASON_ERROR = 4

        const val RENDER_PARAM_INVALID = 0
        const val RENDER_PARAM_API_TYPE = 1
        const val RENDER_PARAM_SW_SIZE = 17
        const val RENDER_PARAM_SW_FORMAT = 18
        const val RENDER_PARAM_SW_STRIDE = 19
        const val RENDER_PARAM_SW_POINTER = 20

        const val RENDER_UPDATE_FRAME = 1L

        /** Unterstützte Hauptversion der Client-API (libmpv 0.35+). */
        const val API_MAJOR = 2L

        /** Dateinamen, unter denen libmpv neben der App liegen kann (Windows-Build zuerst). */
        val BUNDLED_FILE_NAMES = listOf("libmpv-2.dll", "mpv-2.dll", "libmpv.so.2", "libmpv.2.dylib")

        /**
         * Lädt libmpv: zuerst aus dem App-Ressourcenordner (gebündelte DLL im Installer), sonst über den
         * Systemsuchpfad (Entwicklung unter Linux: Paket libmpv2). Wirft [UnsatisfiedLinkError], wenn nichts passt.
         */
        fun load(resourcesDir: File? = appResourcesDir()): LibMpv {
            val options = mapOf(Library.OPTION_STRING_ENCODING to "UTF-8")
            val bundled = resourcesDir?.let { dir -> BUNDLED_FILE_NAMES.map { File(dir, it) }.firstOrNull(File::isFile) }
            val lib = if (bundled != null) {
                Native.load(bundled.absolutePath, LibMpv::class.java, options)
            } else {
                Native.load("mpv", LibMpv::class.java, options)
            }
            val major = lib.mpv_client_api_version().toLong() ushr 16
            if (major != API_MAJOR) throw UnsatisfiedLinkError("libmpv client API $major.x, expected $API_MAJOR.x")
            return lib
        }

        fun appResourcesDir(): File? = System.getProperty("compose.application.resources.dir")?.let(::File)
    }
}

/** Liest einen von libmpv allozierten String und gibt ihn frei. */
internal fun LibMpv.takeString(ptr: Pointer?): String? {
    if (ptr == null) return null
    return try {
        ptr.getString(0, "UTF-8")
    } finally {
        mpv_free(ptr)
    }
}

/**
 * Baut ein nullterminiertes Array von `mpv_render_param { int type; void* data; }` (64-Bit: 16 Byte je Eintrag).
 */
internal class RenderParams(entries: List<Pair<Int, Pointer?>>) {
    val memory: Memory = Memory(((entries.size + 1) * ENTRY_SIZE).toLong()).apply { clear() }

    init {
        entries.forEachIndexed { index, (type, data) ->
            memory.setInt((index * ENTRY_SIZE).toLong(), type)
            memory.setPointer((index * ENTRY_SIZE + 8).toLong(), data)
        }
        memory.setInt((entries.size * ENTRY_SIZE).toLong(), LibMpv.RENDER_PARAM_INVALID)
    }

    companion object {
        const val ENTRY_SIZE = 16
    }
}

/** Nativer, nullterminierter UTF-8-String (für `char*`-Parameter in Render-Params). */
internal fun nativeString(value: String): Memory {
    val bytes = value.toByteArray(Charsets.UTF_8)
    return Memory((bytes.size + 1).toLong()).apply {
        write(0, bytes, 0, bytes.size)
        setByte(bytes.size.toLong(), 0)
    }
}
