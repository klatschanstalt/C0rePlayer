package com.c0replayer.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassDefaults
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassEffect
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

private const val DISABLED_ALPHA_LAYOUT = 0.38f
private val RowMinHeight = 52.dp
private val RowShape = RoundedCornerShape(14.dp)
private val SectionShape = RoundedCornerShape(20.dp)
private val RowInset = 16.dp

/** Seitenkopf: zentrierter Titel, links runder Glas-Zurück-Button (nur mit [onBack]), rechts [actions]. */
@Composable
fun GlassHeaderBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(horizontal = C0reTheme.spacing.m),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 112.dp).semantics { heading() },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                GlassIconButton(
                    icon = C0reIcons.Back,
                    contentDescription = stringResource(R.string.c0re_back),
                    onClick = onBack,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** Große Glas-Pille als Auswahl-Auslöser (z. B. Kategorie): Text einzeilig, rechts Chevron. */
@Composable
fun GlassDropdownPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape: Shape = CircleShape
    val style = GlassDefaults.style(GlassThickness.Regular)
    Row(
        modifier = modifier
            .widthIn(max = 280.dp)
            .pressScale(interaction)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .glassEffect(null, style, shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = C0reTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(C0reTheme.spacing.s))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(C0reTheme.spacing.s))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Flache, volle Suchleiste als Auslöser (öffnet die Suche; kein Eingabefeld). */
@Composable
fun GlassSearchBar(
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape: Shape = CircleShape
    val style = GlassDefaults.style(GlassThickness.Thin)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .glassEffect(null, style, shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = C0reTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = C0reIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(C0reTheme.spacing.s))
        Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Gruppierter Abschnitt: kleine Überschrift, abgerundeter Glas-Container, optionale Fußnote. */
@Composable
fun GlassSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footnote: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = GlassDefaults.style(GlassThickness.Regular)
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = RowInset, bottom = C0reTheme.spacing.s)
                    .semantics { heading() },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassEffect(null, style, SectionShape),
            content = content,
        )
        if (footnote != null) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = RowInset, end = RowInset, top = C0reTheme.spacing.s),
            )
        }
    }
}

/** Dezenter, eingerückter Trenner zwischen Zeilen einer [GlassSection]. */
@Composable
fun GlassSectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = RowInset),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun RowLead(icon: ImageVector?) {
    if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(C0reTheme.spacing.m))
    }
}

@Composable
private fun RowLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

private fun Modifier.rowBase(enabled: Boolean): Modifier = this
    .fillMaxWidth()
    .alpha(if (enabled) 1f else DISABLED_ALPHA_LAYOUT)

private fun Modifier.rowFocus(): Modifier = c0reFocusIndication(shape = RowShape, borderWidth = 2.dp, focusedScale = 1f)

private val RowVerticalPadding = 8.dp

private fun Modifier.rowPadding(): Modifier = this
    .heightIn(min = RowMinHeight)
    .padding(horizontal = RowInset, vertical = RowVerticalPadding)

/** Navigationszeile: Icon, Text, optionaler Wert, Chevron. */
@Composable
fun GlassNavRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingText: String? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .rowBase(enabled)
            .pressScale(interaction, pressedScale = 0.99f)
            .rowFocus()
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .rowPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLead(icon)
        RowLabel(label, Modifier.weight(1f))
        if (trailingText != null) {
            Spacer(Modifier.width(C0reTheme.spacing.s))
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Schalterzeile; die ganze Zeile ist toggelbar. */
@Composable
fun GlassToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .rowBase(enabled)
            .pressScale(interaction, pressedScale = 0.99f)
            .rowFocus()
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .rowPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLead(icon)
        RowLabel(label, Modifier.weight(1f))
        Spacer(Modifier.width(C0reTheme.spacing.m))
        // Reine Anzeige: das Umschalten übernimmt die Zeile.
        GlassSwitch(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** Auswahlzeile mit rundem Auswahlpunkt rechts. */
@Composable
fun GlassRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .rowBase(true)
            .pressScale(interaction, pressedScale = 0.99f)
            .rowFocus()
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .rowPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLead(icon)
        RowLabel(label, Modifier.weight(1f))
        Spacer(Modifier.width(C0reTheme.spacing.m))
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(BorderStroke(2.dp, if (selected) colors.primary else colors.outline), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(colors.primary))
            }
        }
    }
}

/** Volle Breite: "−  Wert  +". */
@Composable
fun GlassStepper(
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    decrementEnabled: Boolean = true,
    incrementEnabled: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = RowInset, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        GlassIconButton(onClick = onDecrement, enabled = decrementEnabled, contentDescription = stringResource(R.string.c0re_decrease)) {
            Text("−", style = MaterialTheme.typography.titleLarge, color = LocalContentColor.current)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = C0reTheme.spacing.s),
        )
        GlassIconButton(onClick = onIncrement, enabled = incrementEnabled, contentDescription = stringResource(R.string.c0re_increase)) {
            Text("+", style = MaterialTheme.typography.titleLarge, color = LocalContentColor.current)
        }
    }
}

enum class ChecklistState { Pending, Running, Done, Failed }

/** Schrittliste: Häkchen (Done), Spinner (Running), grauer Kreis (Pending), Info-Icon (Failed, nie Rot). */
@Composable
fun GlassChecklist(
    steps: List<Pair<String, ChecklistState>>,
    modifier: Modifier = Modifier,
) {
    GlassChecklistContent(steps, modifier, animateSpinner = true)
}

@Composable
internal fun GlassChecklistContent(
    steps: List<Pair<String, ChecklistState>>,
    modifier: Modifier = Modifier,
    animateSpinner: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        steps.forEach { (text, state) ->
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    when (state) {
                        ChecklistState.Done -> Icon(C0reIcons.Check, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                        ChecklistState.Failed -> Icon(C0reIcons.Info, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        ChecklistState.Running -> if (animateSpinner) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.primary)
                        } else {
                            CircularProgressIndicator(progress = { 0.3f }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.primary)
                        }
                        ChecklistState.Pending -> Box(Modifier.size(18.dp).border(BorderStroke(2.dp, colors.outline), CircleShape))
                    }
                }
                Spacer(Modifier.width(C0reTheme.spacing.m))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state == ChecklistState.Pending) colors.onSurfaceVariant else colors.onSurface,
                )
            }
        }
    }
}

/** Kompakte Info-Zeile: Icon, Bezeichnung, Wert rechts. */
@Composable
fun GlassInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(horizontal = RowInset, vertical = C0reTheme.spacing.xs)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(C0reTheme.spacing.m))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(C0reTheme.spacing.s))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
