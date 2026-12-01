package com.c0replayer.core.designsystem.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * Reduziert die [PaddingValues] auf top/bottom (start/end werden 0).
 * Wird als `contentPadding` an scrollbare Listen gereicht, damit Inhalte unter der Topbar durchscrollen.
 */
fun PaddingValues.verticalOnly(): PaddingValues =
    PaddingValues(top = calculateTopPadding(), bottom = calculateBottomPadding())

/**
 * Legt nur das horizontale Padding (start/end, inkl. Rail/Cutout) der [PaddingValues] an den Container.
 */
@Composable
fun Modifier.horizontalPadding(padding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return this.padding(
        start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction),
    )
}

/**
 * Legt nur das vertikale Padding (top/bottom) der [PaddingValues] an, z. B. für nicht scrollende Panes.
 */
fun Modifier.verticalPadding(padding: PaddingValues): Modifier =
    this.padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
