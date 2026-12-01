package com.c0replayer.mobile.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.GlassNavBar
import com.c0replayer.core.designsystem.component.GlassNavItem
import com.c0replayer.core.designsystem.component.GlassNavRail
import com.c0replayer.core.designsystem.glass.glassSource
import com.c0replayer.core.designsystem.glass.rememberGlassState
import com.c0replayer.core.designsystem.theme.C0reTheme

/**
 * Zustandslose App-Shell im Liquid-Glass-Stil: [AmbientBackground] ist App-Hintergrund und Glas-Quelle, die Navigation
 * schwebt als [GlassNavBar] (unten) bzw. [GlassNavRail] (links) darüber, siehe [NavLayout]. [content] erhält die Fläche
 * der Navigation als Padding, damit keine Bedienelemente verdeckt werden.
 *
 * Die NavHost-Position bleibt bei ein-/ausgeblendeter Navigation ([navigationVisible]) gleich, damit
 * Vollbild-Ziele (Player) den Zustand der Hauptziele nicht neu aufbauen.
 *
 * @param requestInitialFocus TV: Startfokus auf der Navigation (Fokus-Restorer wählt das zuletzt aktive Ziel).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun C0reShell(
    layout: NavLayout,
    destinations: List<TopLevelDestination>,
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    navigationVisible: Boolean = true,
    requestInitialFocus: Boolean = false,
    overlay: @Composable (Modifier) -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val glass = rememberGlassState()
    val density = LocalDensity.current
    val reduced = C0reTheme.motion.reducedMotion
    var navSize by remember { mutableStateOf(IntSize.Zero) }
    val contentPadding = when {
        !navigationVisible -> PaddingValues()
        layout == NavLayout.BottomBar -> PaddingValues(bottom = with(density) { navSize.height.toDp() })
        else -> PaddingValues(start = with(density) { navSize.width.toDp() })
    }
    val items = destinations.map { GlassNavItem(label = stringResource(it.labelRes), icon = it.icon) }
    val selectedIndex = destinations.indexOf(selected).coerceAtLeast(0)
    val onSelectIndex: (Int) -> Unit = { index -> destinations.getOrNull(index)?.let(onSelect) }

    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus, navigationVisible) {
        if (requestInitialFocus && navigationVisible) runCatching { initialFocus.requestFocus() }
    }

    Box(modifier.fillMaxSize()) {
        AmbientBackground(Modifier.fillMaxSize().glassSource(glass)) {
            content(contentPadding)
        }
        if (navigationVisible) {
            // Miniplayer: über dem Inhalt, direkt oberhalb der Navigationsleiste (Rail: rechts daneben).
            val railInsets = if (layout == NavLayout.Rail) Modifier.navigationBarsPadding() else Modifier
            overlay(
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(railInsets)
                    .padding(contentPadding)
                    .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.s),
            )
        }
        when (layout) {
            NavLayout.BottomBar -> AnimatedVisibility(
                visible = navigationVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = if (reduced) fadeIn() else fadeIn() + slideInVertically { it / 2 },
                exit = if (reduced) fadeOut() else fadeOut() + slideOutVertically { it / 2 },
            ) {
                GlassNavBar(
                    items = items,
                    selected = selectedIndex,
                    onSelect = onSelectIndex,
                    glassState = glass,
                    modifier = Modifier
                        .onSizeChanged { navSize = it }
                        .focusRequester(initialFocus)
                        .focusRestorer()
                        .focusGroup(),
                )
            }
            NavLayout.Rail -> AnimatedVisibility(
                visible = navigationVisible,
                modifier = Modifier.align(Alignment.CenterStart),
                enter = railEnter(reduced),
                exit = railExit(reduced),
            ) {
                GlassNavRail(
                    items = items,
                    selected = selectedIndex,
                    onSelect = onSelectIndex,
                    glassState = glass,
                    modifier = Modifier
                        .fillMaxHeight()
                        .onSizeChanged { navSize = it }
                        // D-Pad: Rückkehr aus dem Inhalt landet wieder auf dem zuletzt fokussierten Ziel.
                        .focusRequester(initialFocus)
                        .focusRestorer()
                        .focusGroup(),
                )
            }
        }
    }
}

private fun railEnter(reduced: Boolean): EnterTransition =
    if (reduced) fadeIn() else fadeIn() + slideInHorizontally { -it / 2 }

private fun railExit(reduced: Boolean): ExitTransition =
    if (reduced) fadeOut() else fadeOut() + slideOutHorizontally { -it / 2 }
