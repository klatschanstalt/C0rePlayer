package com.c0replayer.core.designsystem.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Animiert jede Rolle des Farbschemas zum Ziel (flüssiger Light/Dark-Wechsel). Mit `snap()` (reduzierte
 * Bewegung) kostet das praktisch nichts; beim ersten Aufbau startet jede Rolle direkt im Zielwert.
 */
@Composable
internal fun animateC0reColorScheme(target: ColorScheme, spec: AnimationSpec<Color>): ColorScheme {
    @Composable
    fun Color.anim(label: String): Color = animateColorAsState(this, spec, label = label).value
    return target.copy(
        primary = target.primary.anim("primary"),
        onPrimary = target.onPrimary.anim("onPrimary"),
        primaryContainer = target.primaryContainer.anim("primaryContainer"),
        onPrimaryContainer = target.onPrimaryContainer.anim("onPrimaryContainer"),
        inversePrimary = target.inversePrimary.anim("inversePrimary"),
        secondary = target.secondary.anim("secondary"),
        onSecondary = target.onSecondary.anim("onSecondary"),
        secondaryContainer = target.secondaryContainer.anim("secondaryContainer"),
        onSecondaryContainer = target.onSecondaryContainer.anim("onSecondaryContainer"),
        tertiary = target.tertiary.anim("tertiary"),
        onTertiary = target.onTertiary.anim("onTertiary"),
        tertiaryContainer = target.tertiaryContainer.anim("tertiaryContainer"),
        onTertiaryContainer = target.onTertiaryContainer.anim("onTertiaryContainer"),
        background = target.background.anim("background"),
        onBackground = target.onBackground.anim("onBackground"),
        surface = target.surface.anim("surface"),
        onSurface = target.onSurface.anim("onSurface"),
        surfaceVariant = target.surfaceVariant.anim("surfaceVariant"),
        onSurfaceVariant = target.onSurfaceVariant.anim("onSurfaceVariant"),
        surfaceTint = target.surfaceTint.anim("surfaceTint"),
        inverseSurface = target.inverseSurface.anim("inverseSurface"),
        inverseOnSurface = target.inverseOnSurface.anim("inverseOnSurface"),
        error = target.error.anim("error"),
        onError = target.onError.anim("onError"),
        errorContainer = target.errorContainer.anim("errorContainer"),
        onErrorContainer = target.onErrorContainer.anim("onErrorContainer"),
        outline = target.outline.anim("outline"),
        outlineVariant = target.outlineVariant.anim("outlineVariant"),
        surfaceBright = target.surfaceBright.anim("surfaceBright"),
        surfaceDim = target.surfaceDim.anim("surfaceDim"),
        surfaceContainerLowest = target.surfaceContainerLowest.anim("surfaceContainerLowest"),
        surfaceContainerLow = target.surfaceContainerLow.anim("surfaceContainerLow"),
        surfaceContainer = target.surfaceContainer.anim("surfaceContainer"),
        surfaceContainerHigh = target.surfaceContainerHigh.anim("surfaceContainerHigh"),
        surfaceContainerHighest = target.surfaceContainerHighest.anim("surfaceContainerHighest"),
    )
}
