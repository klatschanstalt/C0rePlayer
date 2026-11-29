package com.c0replayer.feature.playerui.gesture

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext

/** Anzeige während einer laufenden Geste. */
sealed interface GestureHud {
    data class Brightness(val percent: Int) : GestureHud
    data class Volume(val percent: Int) : GestureHud
    data class Seek(val deltaMs: Long, val targetMs: Long) : GestureHud
}

/** Zugriff auf Fensterhelligkeit und Medienlautstärke des Geräts. */
class DeviceLevels(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val maxVolume: Int get() = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0

    fun brightness(): Float {
        val window = context.findActivity()?.window ?: return 0.5f
        val system = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull()
        return GestureMath.initialBrightness(window.attributes.screenBrightness, system)
    }

    fun setBrightness(level: Float) {
        val window = context.findActivity()?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = level.coerceIn(GestureMath.MIN_BRIGHTNESS, 1f) }
    }

    /** Gibt die Helligkeit wieder an das System zurück. */
    fun resetBrightness() {
        val window = context.findActivity()?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
    }

    fun volume(): Float {
        val manager = audioManager ?: return 0f
        return GestureMath.volumeLevel(manager.getStreamVolume(AudioManager.STREAM_MUSIC), maxVolume)
    }

    /** Setzt die Lautstärke und liefert den tatsächlich eingestellten (quantisierten) Pegel zurück. */
    fun setVolume(level: Float): Float {
        val manager = audioManager ?: return 0f
        val index = GestureMath.volumeIndex(level, maxVolume)
        runCatching { manager.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0) }
        return GestureMath.volumeLevel(index, maxVolume)
    }
}

@Composable
fun rememberDeviceLevels(): DeviceLevels {
    val context = LocalContext.current
    return remember(context) { DeviceLevels(context) }
}

/**
 * Touch-Gesten des Players:
 * - Einfachtipp → [onTap] (Overlay ein/aus), Doppeltipp → [onDoubleTap] (Play/Pause)
 * - Vertikal links → Helligkeit, vertikal rechts → Lautstärke
 * - Horizontal → Spulen (nur wenn [seekEnabled]); Vorschau über [onHud], Seek erst beim Loslassen über [onSeek]
 */
@Composable
fun Modifier.playerGestures(
    enabled: Boolean,
    seekEnabled: Boolean,
    levels: DeviceLevels,
    positionMs: () -> Long,
    durationMs: () -> Long,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onSeek: (Long) -> Unit,
    onHud: (GestureHud?) -> Unit,
): Modifier {
    if (!enabled) return this
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val seek by rememberUpdatedState(onSeek)
    val hud by rememberUpdatedState(onHud)
    val position by rememberUpdatedState(positionMs)
    val duration by rememberUpdatedState(durationMs)
    val canSeek by rememberUpdatedState(seekEnabled)

    return this
        .pointerInput(Unit) {
            detectTapGestures(onTap = { tap() }, onDoubleTap = { doubleTap() })
        }
        .pointerInput(levels) {
            var axis = GestureAxis.NONE
            var zone = GestureZone.LEFT
            var total = Offset.Zero
            var startLevel = 0f
            var startPosition = 0L
            var target = -1L

            detectDragGestures(
                onDragStart = { offset ->
                    axis = GestureAxis.NONE
                    total = Offset.Zero
                    target = -1L
                    zone = GestureMath.zoneFor(offset.x, size.width.toFloat())
                },
                onDragEnd = {
                    if (axis == GestureAxis.HORIZONTAL && target >= 0) seek(target)
                    hud(null)
                },
                onDragCancel = { hud(null) },
            ) { change, dragAmount ->
                change.consume()
                total += dragAmount
                if (axis == GestureAxis.NONE) {
                    axis = GestureMath.detectAxis(total.x, total.y, slop = 0f)
                    when (axis) {
                        GestureAxis.VERTICAL -> startLevel = if (zone == GestureZone.LEFT) levels.brightness() else levels.volume()
                        GestureAxis.HORIZONTAL -> startPosition = position()
                        GestureAxis.NONE -> Unit
                    }
                }
                when (axis) {
                    GestureAxis.VERTICAL -> {
                        val height = size.height.toFloat()
                        if (zone == GestureZone.LEFT) {
                            val level = GestureMath.adjustLevel(startLevel, total.y, height, min = GestureMath.MIN_BRIGHTNESS)
                            levels.setBrightness(level)
                            hud(GestureHud.Brightness(GestureMath.percent(level)))
                        } else {
                            val level = GestureMath.adjustLevel(startLevel, total.y, height)
                            val applied = levels.setVolume(level)
                            hud(GestureHud.Volume(GestureMath.percent(applied)))
                        }
                    }
                    GestureAxis.HORIZONTAL -> if (canSeek) {
                        target = GestureMath.seekTarget(startPosition, total.x, size.width.toFloat(), duration())
                        hud(GestureHud.Seek(target - startPosition, target))
                    }
                    GestureAxis.NONE -> Unit
                }
            }
        }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
