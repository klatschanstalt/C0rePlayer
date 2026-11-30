package com.c0replayer.core.designsystem.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween

/**
 * Navigations-Übergänge (NavHost `enterTransition` / `exitTransition` / `popEnterTransition` / `popExitTransition`).
 * Normal: Fade + leichtes Skalieren bzw. Gleiten; bei [C0reMotion.reducedMotion] nur sehr kurze Fades.
 * Verwendung: `enterTransition = { C0reTransitions.enter(motion) }` mit `motion = C0reTheme.motion`.
 */
object C0reTransitions {
    private const val SLIDE_DIVISOR = 12

    fun enter(motion: C0reMotion = C0reMotion()): EnterTransition =
        if (motion.reducedMotion) {
            fadeIn(motion.shortFade())
        } else {
            fadeIn(tween(motion.durationMediumMs, delayMillis = 60, easing = C0reEasing.EmphasizedDecelerate)) +
                slideInHorizontally(tween(motion.durationLongMs, easing = C0reEasing.EmphasizedDecelerate)) { it / SLIDE_DIVISOR } +
                scaleIn(tween(motion.durationLongMs, easing = C0reEasing.EmphasizedDecelerate), initialScale = 0.96f)
        }

    fun exit(motion: C0reMotion = C0reMotion()): ExitTransition =
        if (motion.reducedMotion) {
            fadeOut(motion.shortFade())
        } else {
            fadeOut(tween(motion.durationShortMs, easing = C0reEasing.EmphasizedAccelerate)) +
                scaleOut(tween(motion.durationMediumMs, easing = C0reEasing.EmphasizedAccelerate), targetScale = 0.98f)
        }

    fun popEnter(motion: C0reMotion = C0reMotion()): EnterTransition =
        if (motion.reducedMotion) {
            fadeIn(motion.shortFade())
        } else {
            fadeIn(tween(motion.durationMediumMs, delayMillis = 40, easing = C0reEasing.EmphasizedDecelerate)) +
                scaleIn(tween(motion.durationLongMs, easing = C0reEasing.EmphasizedDecelerate), initialScale = 1.03f)
        }

    fun popExit(motion: C0reMotion = C0reMotion()): ExitTransition =
        if (motion.reducedMotion) {
            fadeOut(motion.shortFade())
        } else {
            fadeOut(tween(motion.durationShortMs, easing = C0reEasing.EmphasizedAccelerate)) +
                slideOutHorizontally(tween(motion.durationMediumMs, easing = C0reEasing.EmphasizedAccelerate)) { it / SLIDE_DIVISOR }
        }
}
