package com.c0replayer.feature.playerui.components

import android.graphics.Color
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.c0replayer.core.model.AspectMode
import com.c0replayer.core.model.SubtitleStyle
import com.c0replayer.feature.playerui.gesture.ZoomState

/** Media3-[PlayerView] ohne eigenen Controller; Steuerung übernimmt das Compose-Overlay. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoSurface(
    player: Player?,
    aspectMode: AspectMode,
    subtitleStyle: SubtitleStyle?,
    modifier: Modifier = Modifier,
    /** Pinch-Zoom; als Lambda gelesen, damit nur die Ebene (nicht die Komposition) neu gezeichnet wird. */
    zoom: () -> ZoomState = { ZoomState.Identity },
) {
    AndroidView(
        modifier = modifier.graphicsLayer {
            val state = zoom()
            scaleX = state.scale
            scaleY = state.scale
            translationX = state.offsetX
            translationY = state.offsetY
        },
        factory = { context ->
            PlayerView(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = false
                setShutterBackgroundColor(Color.BLACK)
                setBackgroundColor(Color.BLACK)
                setKeepContentOnPlayerReset(true)
                keepScreenOn = true
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
            view.resizeMode = aspectMode.toResizeMode()
            view.subtitleView?.applyStyle(subtitleStyle)
        },
        onRelease = { view -> view.player = null },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun AspectMode.toResizeMode(): Int = when (this) {
    AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun SubtitleView.applyStyle(style: SubtitleStyle?) {
    if (style == null) {
        setUserDefaultStyle()
        setUserDefaultTextSize()
        return
    }
    setApplyEmbeddedStyles(false)
    setStyle(
        CaptionStyleCompat(
            style.textColor.toInt(),
            style.backgroundColor.toInt(),
            Color.TRANSPARENT,
            if (style.edgeOutline) CaptionStyleCompat.EDGE_TYPE_OUTLINE else CaptionStyleCompat.EDGE_TYPE_NONE,
            Color.BLACK,
            null,
        ),
    )
    setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * style.textSizeScale.coerceIn(0.5f, 3f))
    setBottomPaddingFraction(style.bottomPaddingFraction.coerceIn(0f, 0.5f))
}
