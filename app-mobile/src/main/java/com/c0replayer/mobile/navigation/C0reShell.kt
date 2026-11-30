package com.c0replayer.mobile.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassState
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassSource
import com.c0replayer.core.designsystem.glass.rememberGlassState
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.R as DesignR

/**
 * Zustandslose App-Shell im Glas-Stil: Der Inhalt ist Glas-Quelle, die Navigation liegt als Glasfläche darüber
 * (Bottom-Bar bzw. linke Rail, siehe [NavLayout]). [content] erhält die Fläche der Navigation als Padding.
 *
 * Die NavHost-Position bleibt bei ein-/ausgeblendeter Navigation ([navigationVisible]) gleich, damit
 * Vollbild-Ziele (Player) den Zustand der Hauptziele nicht neu aufbauen.
 *
 * @param requestInitialFocus TV: Startfokus auf dem gewählten Navigationsziel.
 */
@Composable
fun C0reShell(
    layout: NavLayout,
    destinations: List<TopLevelDestination>,
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    navigationVisible: Boolean = true,
    requestInitialFocus: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val glass = rememberGlassState()
    val density = LocalDensity.current
    var navSize by remember { mutableStateOf(IntSize.Zero) }
    val contentPadding = when {
        !navigationVisible -> PaddingValues()
        layout == NavLayout.BottomBar -> PaddingValues(bottom = with(density) { navSize.height.toDp() })
        else -> PaddingValues(start = with(density) { navSize.width.toDp() })
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .glassSource(glass)
                .background(MaterialTheme.colorScheme.background),
        ) {
            content(contentPadding)
        }
        if (navigationVisible) {
            when (layout) {
                NavLayout.BottomBar -> GlassBottomBar(
                    glass = glass,
                    destinations = destinations,
                    selected = selected,
                    onSelect = onSelect,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { navSize = it },
                )
                NavLayout.Rail -> GlassRail(
                    glass = glass,
                    destinations = destinations,
                    selected = selected,
                    onSelect = onSelect,
                    requestInitialFocus = requestInitialFocus,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .onSizeChanged { navSize = it },
                )
            }
        }
    }
}

@Composable
private fun GlassBottomBar(
    glass: GlassState,
    destinations: List<TopLevelDestination>,
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(state = glass, shape = RectangleShape, thickness = GlassThickness.Regular, modifier = modifier.fillMaxWidth()) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
        ) {
            destinations.forEach { destination ->
                NavigationBarItem(
                    selected = destination == selected,
                    onClick = { onSelect(destination) },
                    // Die sichtbare Beschriftung benennt das Ziel bereits – das Icon ist rein dekorativ.
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.labelRes), maxLines = 1) },
                    modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.large),
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GlassRail(
    glass: GlassState,
    destinations: List<TopLevelDestination>,
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    requestInitialFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) runCatching { initialFocus.requestFocus() }
    }
    GlassSurface(state = glass, shape = RectangleShape, thickness = GlassThickness.Regular, modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
            header = {
                Image(
                    painter = painterResource(DesignR.drawable.c0re_logo_monochrome),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .padding(top = C0reTheme.spacing.s)
                        .size(40.dp),
                )
            },
            // D-Pad: Rückkehr aus dem Inhalt landet wieder auf dem zuletzt fokussierten Ziel.
            modifier = Modifier
                .focusRestorer()
                .focusGroup(),
        ) {
            Spacer(Modifier.weight(1f))
            destinations.forEach { destination ->
                val isSelected = destination == selected
                val focus = if (isSelected || (selected == null && destination == destinations.first())) {
                    Modifier.focusRequester(initialFocus)
                } else {
                    Modifier
                }
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelect(destination) },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.labelRes), maxLines = 1) },
                    modifier = Modifier
                        .padding(vertical = C0reTheme.spacing.xxs)
                        .c0reFocusIndication(shape = MaterialTheme.shapes.large)
                        .then(focus),
                )
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
