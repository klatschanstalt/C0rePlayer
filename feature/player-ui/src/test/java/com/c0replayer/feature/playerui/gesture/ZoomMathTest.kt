package com.c0replayer.feature.playerui.gesture

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ZoomMathTest {

    @Test
    fun scale_isClampedToOneAndThree() {
        assertThat(ZoomMath.clampScale(0.2f)).isEqualTo(1f)
        assertThat(ZoomMath.clampScale(5f)).isEqualTo(3f)
        assertThat(ZoomMath.clampScale(1.8f)).isEqualTo(1.8f)
        assertThat(ZoomMath.clampScale(Float.NaN)).isEqualTo(1f)
    }

    @Test
    fun pinchOut_increasesScale_andIsCapped() {
        var state = ZoomState.Identity
        state = ZoomMath.apply(state, 1.5f, 0f, 0f, 1000f, 500f)
        assertThat(state.scale).isEqualTo(1.5f)
        state = ZoomMath.apply(state, 4f, 0f, 0f, 1000f, 500f)
        assertThat(state.scale).isEqualTo(3f)
    }

    @Test
    fun noPan_atScaleOne() {
        val state = ZoomMath.apply(ZoomState.Identity, 1f, 200f, -100f, 1000f, 500f)
        assertThat(state.offsetX).isEqualTo(0f)
        assertThat(state.offsetY).isEqualTo(0f)
        assertThat(state.isZoomed).isFalse()
    }

    @Test
    fun pan_isClampedToZoomedBounds() {
        // Skalierung 2: maximal (2-1)*1000/2 = 500 px bzw. 250 px.
        val state = ZoomMath.apply(ZoomState(scale = 2f), 1f, 900f, -900f, 1000f, 500f)
        assertThat(state.offsetX).isEqualTo(500f)
        assertThat(state.offsetY).isEqualTo(-250f)
    }

    @Test
    fun zoomingOut_pullsOffsetBackIntoBounds() {
        val zoomed = ZoomState(scale = 3f, offsetX = 1000f, offsetY = 0f)
        val state = ZoomMath.apply(zoomed, 0.5f, 0f, 0f, 1000f, 500f)
        assertThat(state.scale).isEqualTo(1.5f)
        assertThat(state.offsetX).isEqualTo(250f)
    }

    @Test
    fun invalidZoomChange_isIgnored() {
        val state = ZoomMath.apply(ZoomState(scale = 2f), -1f, 0f, 0f, 100f, 100f)
        assertThat(state.scale).isEqualTo(2f)
    }
}
