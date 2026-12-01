package com.c0replayer.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassDefaults
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassEffect
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Stil eines [GlassButton]: Primary = gefüllt (Akzent), Secondary = Glas, Ghost = nur Text. */
enum class GlassButtonStyle { Primary, Secondary, Ghost }

private const val DISABLED_ALPHA = 0.38f

/** Ghost-Rand vollstaendig innerhalb der Bounds (Inset um halbe Strichbreite). */
private fun DrawScope.drawGhostBorder(color: Color) {
    val stroke = 1.5.dp.toPx()
    val half = stroke / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
        cornerRadius = CornerRadius((size.height - stroke) / 2f),
        style = Stroke(stroke),
    )
}

/** Pillen-Button mit Lichtkante, federndem Eindrücken, Blau-Glow beim Drücken und D-Pad-Fokus. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Primary,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape: Shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glow by animateFloatAsState(if (pressed) 1f else 0f, C0reTheme.motion.effects(), label = "c0reButtonGlow")
    val contentColor = when (style) {
        GlassButtonStyle.Primary -> colors.onPrimary
        GlassButtonStyle.Secondary -> colors.onSurface
        GlassButtonStyle.Ghost -> colors.primary
    }
    val primaryColor = colors.primary.copy(alpha = 0.6f)
    val glassStyle = GlassDefaults.style(GlassThickness.Thin)
    val fill = when (style) {
        GlassButtonStyle.Primary -> Modifier.clip(shape).background(colors.primary)
        GlassButtonStyle.Secondary -> Modifier.glassEffect(null, glassStyle, shape)
        GlassButtonStyle.Ghost -> Modifier.clip(shape)
    }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .pressScale(interaction)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .then(fill)
            .then(if (style == GlassButtonStyle.Ghost) Modifier.drawBehind { drawGhostBorder(primaryColor) } else Modifier)
            .glassHighlight(shape = shape, glowAlpha = { glow })
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = C0reTheme.spacing.xl - C0reTheme.spacing.xs, vertical = C0reTheme.spacing.s + C0reTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            if (leadingIcon != null) {
                Icon(imageVector = leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Runder Glas-Button (48 dp) mit beliebigem Inhalt; [contentDescription] ist für Screenreader Pflicht bei reinen Icons. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val shape: Shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glow by animateFloatAsState(if (pressed) 1f else 0f, C0reTheme.motion.effects(), label = "c0reIconButtonGlow")
    val glassStyle = GlassDefaults.style(GlassThickness.Thin)
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .size(48.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .pressScale(interaction)
                .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
                .glassEffect(null, glassStyle, shape)
                .glassHighlight(shape = shape, glowAlpha = { glow })
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Komfort-Variante von [GlassIconButton] für ein einzelnes Icon. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    GlassIconButton(onClick = onClick, modifier = modifier, enabled = enabled, contentDescription = contentDescription) {
        Icon(imageVector = icon, contentDescription = null, tint = tint.takeIf { it != Color.Unspecified } ?: LocalContentColor.current, modifier = Modifier.size(24.dp))
    }
}

/** Filter-Chip aus Glas; ausgewählt = getönte Fläche mit Lichtkante. */
@Composable
fun GlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shape: Shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val glassStyle = GlassDefaults.style(GlassThickness.Thin)
    val containerColor by animateColorAsState(
        if (selected) colors.primaryContainer else Color.Transparent,
        C0reTheme.motion.effects(),
        label = "c0reChipContainer",
    )
    val contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface
    Row(
        modifier = modifier
            // Sichtbar 36 dp, Touch-Fläche 48 dp (Android-Richtlinie): reserviert den Platz, Compose erweitert den
            // Treffbereich des selectable-Elements in diese Fläche.
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 36.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .pressScale(interaction)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .glassEffect(null, glassStyle, shape)
            .background(containerColor, shape)
            .glassHighlight(shape = shape, glowAlpha = { if (selected) 0.5f else 0f })
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = C0reTheme.spacing.m + C0reTheme.spacing.xs, vertical = C0reTheme.spacing.xs + C0reTheme.spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs + C0reTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            if (leadingIcon != null) {
                Icon(imageVector = leadingIcon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = contentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Glas-Indikator, der per Feder zwischen [count] gleich großen Plätzen gleitet. Muss in einem Box-Container stehen,
 * dessen Größe dem Item-Bereich entspricht (zusammen mit dem Item-Row/-Column). [position] wird in der Draw-Phase gelesen.
 */
@Composable
internal fun BoxScope.SlidingGlassIndicator(
    count: Int,
    position: () -> Float,
    vertical: Boolean,
    shape: Shape,
) {
    if (count <= 0) return
    val colors = MaterialTheme.colorScheme
    val tint = colors.primary.copy(alpha = INDICATOR_ALPHA)
    Box(Modifier.matchParentSize()) {
        Box(
            Modifier
                .then(
                    if (vertical) Modifier.fillMaxWidth().fillMaxHeight(1f / count)
                    else Modifier.fillMaxHeight().fillMaxWidth(1f / count),
                )
                .graphicsLayer {
                    if (vertical) translationY = size.height * position() else translationX = size.width * position()
                }
                .clip(shape)
                .background(tint)
                .glassHighlight(shape = shape, edgeAlpha = 0.6f),
        )
    }
}

internal const val INDICATOR_ALPHA = 0.22f

/** Anteil von `onPrimaryContainer` am ausgewählten Text (siehe [selectedOnIndicator]): hell abdunkeln, dunkel aufhellen. */
private const val SELECTED_ON_INDICATOR_LIGHT = 0.4f
private const val SELECTED_ON_INDICATOR_DARK = 0.2f

/**
 * Text-/Icon-Farbe für das ausgewählte Element auf dem [SlidingGlassIndicator] (Navigation, Segment-Tabs).
 * Reines `primary` auf dem 22-%-Indikator erreicht hell nur ~3,6:1 und dunkel ~4,49:1; die Mischung Richtung
 * `onPrimaryContainer` bleibt im Blau und hält WCAG AA (4,5:1) ein (ColorContrastTest).
 */
internal fun ColorScheme.selectedOnIndicator(): Color = lerp(
    primary,
    onPrimaryContainer,
    if (background.luminance() > 0.5f) SELECTED_ON_INDICATOR_LIGHT else SELECTED_ON_INDICATOR_DARK,
)

/** Segmentierte Tabs im Glas-Pill mit federndem Indikator. */
@Composable
fun GlassSegmentedTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape: Shape = CircleShape
    val glassStyle = GlassDefaults.style(GlassThickness.Thin)
    val position by animateFloatAsState(selected.toFloat(), C0reTheme.motion.spatial(), label = "c0reSegmentIndicator")
    Box(
        modifier = modifier
            .glassEffect(null, glassStyle, shape)
            .padding(C0reTheme.spacing.xs),
    ) {
        SlidingGlassIndicator(count = tabs.size, position = { position }, vertical = false, shape = shape)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selected
                val interaction = remember { MutableInteractionSource() }
                val textColor by animateColorAsState(
                    if (isSelected) colors.selectedOnIndicator() else colors.onSurfaceVariant,
                    C0reTheme.motion.effects(),
                    label = "c0reSegmentText",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .pressScale(interaction)
                        .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
                        .clip(shape)
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = title, style = MaterialTheme.typography.labelLarge, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
