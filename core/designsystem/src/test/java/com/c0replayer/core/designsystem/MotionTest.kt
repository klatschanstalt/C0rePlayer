package com.c0replayer.core.designsystem

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.c0replayer.core.designsystem.component.snapSliderFraction
import com.c0replayer.core.designsystem.theme.C0reMotion
import com.c0replayer.core.designsystem.theme.C0reTransitions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bewegungs-Fallback: bei reduzierter Animation keine Federn, nur Snap bzw. sehr kurze Fades. */
class MotionTest {

    @Test
    fun reducedMotionSnapsAllSpecs() {
        val m = C0reMotion(reducedMotion = true)
        assertTrue(m.standard<Float>() is SnapSpec)
        assertTrue(m.emphasized<Float>() is SnapSpec)
        assertTrue(m.spatial<Float>() is SnapSpec)
        assertTrue(m.effects<Float>() is SnapSpec)
        assertTrue(m.fade<Float>() is SnapSpec)
    }

    @Test
    fun normalMotionUsesSprings() {
        val m = C0reMotion(reducedMotion = false)
        assertTrue(m.spatial<Float>() is SpringSpec)
        assertTrue(m.effects<Float>() is SpringSpec)
        assertTrue(m.standard<Float>() is SpringSpec)
    }

    @Test
    fun reducedShortFadeIsShorterThanNormal() {
        val reduced = C0reMotion(reducedMotion = true).shortFade<Float>() as TweenSpec
        val normal = C0reMotion(reducedMotion = false).shortFade<Float>() as TweenSpec
        assertTrue(reduced.durationMillis < normal.durationMillis)
    }

    @Test
    fun transitionsBuildInBothModes() {
        listOf(C0reMotion(reducedMotion = true), C0reMotion(reducedMotion = false)).forEach { m ->
            C0reTransitions.enter(m)
            C0reTransitions.exit(m)
            C0reTransitions.popEnter(m)
            C0reTransitions.popExit(m)
        }
    }

    @Test
    fun sliderSnapsToSteps() {
        assertEquals(0.5f, snapSliderFraction(0.47f, steps = 1), 0.0001f)
        assertEquals(1f, snapSliderFraction(1.4f, steps = 3), 0.0001f)
        assertEquals(0.37f, snapSliderFraction(0.37f, steps = 0), 0.0001f)
        assertEquals(0f, snapSliderFraction(-1f, steps = 4), 0.0001f)
    }
}
