package com.c0replayer.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Auswahlmöglichkeit des [GlassMultiSelectPicker]: [value] ist der gespeicherte Wert, [label] die Anzeige. */
data class MultiSelectOption(val value: String, val label: String)

/** Beschriftungen des [GlassMultiSelectPicker]; ohne Angabe kommen sie aus den Designsystem-Ressourcen. */
data class MultiSelectTexts(
    val reset: String,
    val done: String,
    val orderHint: String,
    val customLabel: String,
    val add: String,
    val moveUp: (String) -> String,
    val moveDown: (String) -> String,
    val remove: (String) -> String,
)

@Composable
private fun defaultMultiSelectTexts(): MultiSelectTexts {
    val up = stringResource(R.string.c0re_multi_move_up, "%s")
    val down = stringResource(R.string.c0re_multi_move_down, "%s")
    val remove = stringResource(R.string.c0re_multi_remove, "%s")
    return MultiSelectTexts(
        reset = stringResource(R.string.c0re_multi_reset),
        done = stringResource(R.string.c0re_multi_done),
        orderHint = stringResource(R.string.c0re_multi_order_hint),
        customLabel = stringResource(R.string.c0re_multi_custom_label),
        add = stringResource(R.string.c0re_multi_add),
        moveUp = { up.replace("%s", it) },
        moveDown = { down.replace("%s", it) },
        remove = { remove.replace("%s", it) },
    )
}

/** Reine Listenlogik des [GlassMultiSelectPicker] (JVM-testbar). */
object MultiSelectLogic {
    fun toggle(selected: List<String>, value: String, maxEntries: Int): List<String> =
        if (value in selected) selected - value else if (selected.size >= maxEntries) selected else selected + value

    fun move(selected: List<String>, index: Int, delta: Int): List<String> {
        val target = index + delta
        if (index !in selected.indices || target !in selected.indices) return selected
        return selected.toMutableList().apply { add(target, removeAt(index)) }
    }

    fun addCustom(selected: List<String>, raw: String, sanitize: (String) -> String?, maxEntries: Int): List<String> {
        val value = sanitize(raw) ?: return selected
        return if (value in selected || selected.size >= maxEntries) selected else selected + value
    }
}

/**
 * Mehrfachauswahl mit Reihenfolge als Auswahlfeld: Der Auslöser zeigt die Auswahl („VLC +2“), der Dialog bietet
 * Vorgaben zum Ein-/Ausschalten, Umsortieren (hoch/runter), Entfernen und einen eigenen Wert. Funktioniert mit
 * Touch, D-Pad und Tastatur (alles fokussierbare Zeilen/Buttons). [selected] ist die geordnete Liste.
 */
@Composable
fun GlassMultiSelectPicker(
    options: List<MultiSelectOption>,
    selected: List<String>,
    onSelectedChange: (List<String>) -> Unit,
    title: String,
    emptyLabel: String,
    modifier: Modifier = Modifier,
    maxEntries: Int = 8,
    sanitizeCustom: (String) -> String? = { it.trim().ifEmpty { null } },
    texts: MultiSelectTexts? = null,
) {
    val tx = texts ?: defaultMultiSelectTexts()
    var open by remember { mutableStateOf(false) }
    val labelOf: (String) -> String = { value -> options.firstOrNull { it.value == value }?.label ?: value }
    val summary = if (selected.isEmpty()) {
        emptyLabel
    } else {
        labelOf(selected.first()).take(28) + if (selected.size > 1) " +${selected.size - 1}" else ""
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GlassDropdownPill(label = summary, onClick = { open = true })
    }
    if (open) {
        var custom by remember { mutableStateOf("") }
        GlassDialog(
            onDismiss = { open = false },
            title = title,
            dismiss = {
                GlassButton(onClick = { onSelectedChange(emptyList()) }, style = GlassButtonStyle.Ghost) {
                    Text(tx.reset)
                }
            },
            confirm = { GlassButton(onClick = { open = false }) { Text(tx.done) } },
        ) {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
            ) {
                Text(
                    text = if (selected.isEmpty()) emptyLabel else tx.orderHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = C0reTheme.spacing.xs),
                )
                selected.forEachIndexed { index, value ->
                    val name = labelOf(value)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${index + 1}. $name",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = tx.moveUp(name),
                            enabled = index > 0,
                            onClick = { onSelectedChange(MultiSelectLogic.move(selected, index, -1)) },
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = tx.moveDown(name),
                            enabled = index < selected.lastIndex,
                            onClick = { onSelectedChange(MultiSelectLogic.move(selected, index, 1)) },
                        )
                        GlassIconButton(
                            icon = C0reIcons.Close,
                            contentDescription = tx.remove(name),
                            onClick = { onSelectedChange(selected - value) },
                        )
                    }
                }
                options.forEach { option ->
                    GlassToggleRow(
                        label = option.label,
                        checked = option.value in selected,
                        onCheckedChange = { onSelectedChange(MultiSelectLogic.toggle(selected, option.value, maxEntries)) },
                    )
                }
                GlassTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = tx.customLabel,
                    modifier = Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.s),
                    onImeAction = {
                        onSelectedChange(MultiSelectLogic.addCustom(selected, custom, sanitizeCustom, maxEntries))
                        custom = ""
                    },
                )
                GlassButton(
                    onClick = {
                        onSelectedChange(MultiSelectLogic.addCustom(selected, custom, sanitizeCustom, maxEntries))
                        custom = ""
                    },
                    enabled = sanitizeCustom(custom) != null && selected.size < maxEntries,
                ) { Text(tx.add) }
            }
        }
    }
}
