package com.c0replayer.feature.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassSegmentedTabs
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape
import androidx.compose.ui.res.stringResource

/** Gemeinsame Zeilen-Optik: kleiner Innenabstand, sichtbarer D-Pad-Fokus (ohne Skalierung in Gruppen), Clip fuer Ripple. */
internal fun Modifier.settingRow(shape: Shape): Modifier = this
    .padding(horizontal = 4.dp, vertical = 2.dp)
    .c0reFocusIndication(shape = shape, focusedScale = 1f)
    .clip(shape)

@Composable
internal fun rowShape(): Shape = SmoothCornerShape(C0reTheme.radii.m)

/** iOS-artige Sektion: eine grosszuegig abgerundete Glasflaeche mit Zeilen und feinen Trennlinien. */
@Composable
internal fun GlassGroup(rows: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    GlassSurface(
        state = null,
        shape = SmoothCornerShape(C0reTheme.radii.l),
        thickness = GlassThickness.Regular,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
    ) {
        Column(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, row ->
                if (index > 0) GroupDivider()
                row()
            }
        }
    }
}

@Composable
internal fun GroupDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = C0reTheme.spacing.l)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}

/** Runde Glas-Kachel mit Icon; [busy] zeichnet einen animierten Fortschrittsring darum. */
@Composable
internal fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, busy: Boolean = false) {
    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        GlassSurface(state = null, shape = CircleShape, thickness = GlassThickness.Thin, modifier = Modifier.size(36.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp).align(Alignment.Center))
        }
        if (busy) CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun RowLayout(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        if (icon != null) IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun ChevronIcon() {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ClickRow(title: String, subtitle: String?, icon: ImageVector?, onClick: () -> Unit) {
    RowLayout(
        title = title,
        subtitle = subtitle,
        icon = icon,
        trailing = { ChevronIcon() },
        modifier = Modifier.settingRow(rowShape()).clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
internal fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // Eine einzige Fokus-/Klickflaeche fuer die ganze Zeile; der Schalter selbst ist nur Anzeige (Rolle "Switch").
    RowLayout(
        title = title,
        subtitle = subtitle,
        trailing = { GlassSwitch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.settingRow(rowShape()).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
internal fun InfoRow(title: String, value: String) {
    // Fokussierbar, damit D-Pad-Nutzer (TV) auch reine Infozeilen erreichen und die Liste mitscrollt.
    RowLayout(
        title = title,
        subtitle = value,
        modifier = Modifier.settingRow(rowShape()).semantics(mergeDescendants = true) {}.focusable(),
    )
}

@Composable
internal fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
    )
}

/** Hinweis im Blau-/Info-Stil (Icon + Text, kein Rot) - z. B. Klartext-Warnung oder Fehlermeldung. */
@Composable
internal fun InfoNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        Icon(C0reIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

/** Kleine Statuspille (Importbericht) in Blau oder Grau. */
@Composable
internal fun InfoPill(text: String, accent: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = if (accent) colors.primary else colors.onSurfaceVariant
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.xs),
    )
}

@Composable
internal fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, steps: Int = 0, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableStateOf(value) }
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        GlassSlider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            valueRange = range,
            steps = steps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(
        Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        val labels = options.map { it.second }
        if (options.size <= 3 && labels.sumOf { it.length } <= SEGMENT_MAX_CHARS) {
            GlassSegmentedTabs(
                tabs = labels,
                selected = options.indexOfFirst { it.first == selected }.coerceAtLeast(0),
                onSelect = { onSelect(options[it].first) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                options.forEach { (value, label) ->
                    GlassChip(selected = value == selected, onClick = { onSelect(value) }, label = label)
                }
            }
        }
    }
}

private const val SEGMENT_MAX_CHARS = 30

@Composable
internal fun LanguageRow(label: String, value: String?, onChange: (String?) -> Unit) {
    var text by remember(value) { mutableStateOf(value.orEmpty()) }
    GlassTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter(Char::isLetter).take(3).lowercase()
            onChange(text.ifEmpty { null })
        },
        label = label,
        modifier = Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
    )
}

/** Theme-Auswahl (System/Hell/Dunkel/OLED) als animierte Glas-Kacheln mit Mini-Vorschau. */
@Composable
internal fun ThemeTiles(title: String, mode: ThemeMode, oled: Boolean, onSelect: (ThemeMode, Boolean?) -> Unit) {
    val tiles = listOf(
        ThemeTile(ThemeMode.SYSTEM, null, R.string.settings_theme_system, ThemePreview.SYSTEM),
        ThemeTile(ThemeMode.LIGHT, null, R.string.settings_theme_light, ThemePreview.LIGHT),
        ThemeTile(ThemeMode.DARK, false, R.string.settings_theme_dark, ThemePreview.DARK),
        ThemeTile(ThemeMode.DARK, true, R.string.settings_theme_oled, ThemePreview.OLED),
    )
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            tiles.forEach { tile ->
                val isSelected = when {
                    tile.preview == ThemePreview.OLED -> mode == ThemeMode.DARK && oled
                    tile.preview == ThemePreview.DARK -> mode == ThemeMode.DARK && !oled
                    else -> mode == tile.mode
                }
                ThemeTileItem(
                    label = stringResource(tile.labelRes),
                    preview = tile.preview,
                    selected = isSelected,
                    onClick = { onSelect(tile.mode, tile.oled) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private class ThemeTile(val mode: ThemeMode, val oled: Boolean?, val labelRes: Int, val preview: ThemePreview)

private enum class ThemePreview { SYSTEM, LIGHT, DARK, OLED }

private val PreviewLight = Color(0xFFF4F6FA)
private val PreviewDark = Color(0xFF1C2029)
private val PreviewBlack = Color(0xFF000000)

@Composable
private fun ThemeTileItem(label: String, preview: ThemePreview, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val motion = C0reTheme.motion
    val shape = SmoothCornerShape(C0reTheme.radii.m)
    val border by animateColorAsState(if (selected) colors.primary else colors.outlineVariant, motion.effects(), label = "themeTileBorder")
    val scale by animateFloatAsState(if (selected) 1.04f else 1f, motion.spatial(), label = "themeTileScale")
    Column(
        modifier
            .c0reFocusIndication(shape = shape, focusedScale = 1f)
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(C0reTheme.spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.8f)
                .scale(scale)
                .clip(shape)
                .border(if (selected) 3.dp else 1.dp, border, shape),
        ) {
            when (preview) {
                ThemePreview.SYSTEM -> Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxSize().background(PreviewLight))
                    Box(Modifier.weight(1f).fillMaxSize().background(PreviewDark))
                }
                ThemePreview.LIGHT -> Box(Modifier.fillMaxSize().background(PreviewLight))
                ThemePreview.DARK -> Box(Modifier.fillMaxSize().background(PreviewDark))
                ThemePreview.OLED -> Box(Modifier.fillMaxSize().background(PreviewBlack))
            }
            // Mini-Layout: Titelpille und zwei Zeilen in Akzentblau bzw. Grau.
            Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.s), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                Box(Modifier.fillMaxWidth(0.6f).height(6.dp).clip(CircleShape).background(colors.primary))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.5f)))
                Box(Modifier.fillMaxWidth(0.8f).height(4.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.35f)))
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(C0reTheme.spacing.xs)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .padding(5.dp),
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
