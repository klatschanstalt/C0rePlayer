package com.c0replayer.feature.settings

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import com.c0replayer.core.common.diag.DiagnosticsSanitizer
import com.c0replayer.core.common.diag.DiagnosticsSection

/** Lokalisierte Abschnittstitel (aus String-Ressourcen, in der Composable gelesen). */
internal data class DiagnosticsTitles(
    val device: String,
    val display: String,
    val ffmpeg: String,
    val videoDecoders: String,
    val audioDecoders: String,
)

/** Zeile je Decoder im Inventar; reine Funktion (JVM-testbar). */
internal fun describeCodec(
    name: String,
    mime: String,
    hardware: Boolean,
    software: Boolean,
    maxWidth: Int?,
    maxHeight: Int?,
    tunneling: Boolean,
    secure: Boolean,
): String = buildString {
    append(mime).append(": ").append(name)
    append(if (hardware) " [HW]" else if (software) " [SW]" else " [?]")
    if (maxWidth != null && maxHeight != null && maxWidth > 0 && maxHeight > 0) append(" max ").append(maxWidth).append('x').append(maxHeight)
    if (tunneling) append(" tunneling")
    if (secure) append(" secure")
}

internal object DeviceDiagnosticsCollector {
    /** Media3-FFmpeg-Erweiterung ohne Compile-Abhängigkeit (liegt nur in :app-mobile): per Reflection abfragen. */
    fun ffmpegStatus(): Pair<Boolean, String?> = try {
        val cls = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
        val available = cls.getMethod("isAvailable").invoke(null) as? Boolean ?: false
        val version = if (available) runCatching { cls.getMethod("getVersion").invoke(null) as? String }.getOrNull() else null
        available to version
    } catch (_: Throwable) {
        false to null
    }

    private fun hdrNames(types: IntArray): List<String> = types.map {
        when (it) {
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
            Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
            Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
            else -> "type $it"
        }
    }

    @Suppress("DEPRECATION")
    private fun displayEntries(context: Context): List<Pair<String, String>> {
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return emptyList()
        val mode = display.mode
        val hdr = display.hdrCapabilities?.supportedHdrTypes?.let(::hdrNames).orEmpty()
        return listOf(
            "Resolution" to "${mode.physicalWidth}x${mode.physicalHeight}",
            "Refresh rate" to "%.1f Hz".format(java.util.Locale.ROOT, mode.refreshRate),
            "HDR" to if (hdr.isEmpty()) "none" else hdr.joinToString(", "),
            "Wide colour gamut" to display.isWideColorGamut.toString(),
        )
    }

    private fun codecLines(video: Boolean): List<String> {
        val infos = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }.getOrNull().orEmpty()
        val lines = mutableListOf<String>()
        for (info in infos) {
            if (info.isEncoder) continue
            for (mime in info.supportedTypes) {
                if (mime.startsWith("video/") != video || !(mime.startsWith("video/") || mime.startsWith("audio/"))) continue
                val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
                val v = if (video) caps.videoCapabilities else null
                lines += describeCodec(
                    name = info.name,
                    mime = mime,
                    hardware = info.isHardwareAccelerated,
                    software = info.isSoftwareOnly,
                    maxWidth = v?.supportedWidths?.upper,
                    maxHeight = v?.supportedHeights?.upper,
                    tunneling = video && caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_TunneledPlayback),
                    secure = video && caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_SecurePlayback),
                )
            }
        }
        return lines.sorted()
    }

    fun collect(context: Context, appVersion: String, titles: DiagnosticsTitles): List<DiagnosticsSection> {
        val am = context.getSystemService(ActivityManager::class.java)
        val device = DiagnosticsSection(
            titles.device,
            listOf(
                "App" to appVersion,
                "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                "Security patch" to Build.VERSION.SECURITY_PATCH,
                "ABI" to Build.SUPPORTED_ABIS.joinToString(", "),
                "SoC" to if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else "n/a",
                "CPU cores" to Runtime.getRuntime().availableProcessors().toString(),
                "Low-RAM device" to (am?.isLowRamDevice ?: false).toString(),
            ),
        )
        val (ffmpegOk, ffmpegVersion) = ffmpegStatus()
        val ffmpeg = DiagnosticsSection(
            titles.ffmpeg,
            listOf("Available" to ffmpegOk.toString()) + listOfNotNull(ffmpegVersion?.let { "Version" to it }),
        )
        return listOf(
            device,
            DiagnosticsSection(titles.display, displayEntries(context)),
            ffmpeg,
            DiagnosticsSection(titles.videoDecoders, items = codecLines(video = true)),
            DiagnosticsSection(titles.audioDecoders, items = codecLines(video = false)),
        )
    }

    fun sanitize(text: String): String = DiagnosticsSanitizer.sanitize(text)
}
