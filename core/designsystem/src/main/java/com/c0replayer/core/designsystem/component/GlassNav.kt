package com.c0replayer.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassState
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape

/** Eintrag der Glas-Navigation. [selectedIcon] ersetzt [icon] im aktiven Zustand (z. B. gefüllte Variante). */
@Immutable
class GlassNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val contentDescription: String? = null,
)

private val NavBarItemHeight = 56.dp
private val NavRailItemHeight = 64.dp
private val NavRailWidth = 80.dp

/**
 * Schwebende Glas-Pille am unteren Rand (Edge-to-Edge, [navigationBarsPadding]) mit federndem Glas-Indikator.
 * [glassState] aktiviert echte Hintergrundunschärfe (nur wenn die Gerätefähigkeit es erlaubt); ohne: deckender Fallback.
 */
@Composable
fun GlassNavBar(
    items: List<GlassNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glassState: GlassState? = null,
) {
    val shape: Shape = SmoothCornerShape(C0reTheme.radii.xl)
    val position by animateFloatAsState(selected.toFloat(), C0reTheme.motion.spatial(), label = "c0reNavIndicator")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(state = glassState, shape = shape, thickness = GlassThickness.Thick, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(C0reTheme.spacing.xs)) {
                SlidingGlassIndicator(count = items.size, position = { position }, vertical = false, shape = shape)
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    items.forEachIndexed { index, item ->
                        NavItemContent(
                            item = item,
                            selected = index == selected,
                            onClick = { onSelect(index) },
                            shape = shape,
                            modifier = Modifier.weight(1f).height(NavBarItemHeight),
                        )
                    }
                }
            }
        }
    }
}

/** Vertikale, schwebende Glas-Navigation für Tablets und TV. */
@Composable
fun GlassNavRail(
    items: List<GlassNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glassState: GlassState? = null,
) {
    val shape: Shape = SmoothCornerShape(C0reTheme.radii.xl)
    val position by animateFloatAsState(selected.toFloat(), C0reTheme.motion.spatial(), label = "c0reRailIndicator")
    Box(
        modifier = modifier
            .safeDrawingPadding()
            .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.m),
        contentAlignment = Alignment.CenterStart,
    ) {
        GlassSurface(state = glassState, shape = shape, thickness = GlassThickness.Thick, modifier = Modifier.width(NavRailWidth)) {
            Box(Modifier.padding(C0reTheme.spacing.xs)) {
                SlidingGlassIndicator(count = items.size, position = { position }, vertical = true, shape = shape)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.Top) {
                    items.forEachIndexed { index, item ->
                        NavItemContent(
                            item = item,
                            selected = index == selected,
                            onClick = { onSelect(index) },
                            shape = shape,
                            modifier = Modifier.fillMaxWidth().height(NavRailItemHeight),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItemContent(
    item: GlassNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    @Suppress("UNUSED_VARIABLE") val unusedShape = shape
    val itemShape: Shape = SmoothCornerShape(C0reTheme.radii.l)
    val tint by animateColorAsState(
        if (selected) colors.primary else colors.onSurfaceVariant,
        C0reTheme.motion.effects(),
        label = "c0reNavTint",
    )
    Column(
        modifier = modifier
            .pressScale(interaction)
            .c0reFocusIndication(shape = itemShape, borderWidth = 2.dp)
            .clip(itemShape)
            .semantics { item.contentDescription?.let { contentDescription = it } }
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = C0reTheme.spacing.xxs, start = C0reTheme.spacing.xs, end = C0reTheme.spacing.xs),
        )
    }
}
