package com.c0replayer.desktop.ui.settings

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.c0replayer.core.designsystem.component.GlassRadioRow
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassSectionDivider
import com.c0replayer.core.designsystem.component.GlassStepper
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Glas-Gruppe mit feinen Trennlinien zwischen den Zeilen (wie `GlassGroup` auf Android). */
@Composable
internal fun SettingsGroup(title: String? = null, footnote: String? = null, rows: List<@Composable () -> Unit>) {
    GlassSection(title = title, footnote = footnote) {
        rows.forEachIndexed { index, row ->
            if (index > 0) GlassSectionDivider()
            row()
        }
    }
}

/** Zahlenwert als Stepper "- Wert +" (Schrittweite = Bereich / (steps + 1)). */
@Composable
internal fun StepperRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, steps: Int, onChange: (Float) -> Unit) {
    val step = (range.endInclusive - range.start) / (steps + 1)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        GlassStepper(
            modifier = Modifier.width(STEPPER_WIDTH),
            value = label,
            onDecrement = { onChange((value - step).coerceIn(range)) },
            onIncrement = { onChange((value + step).coerceIn(range)) },
            decrementEnabled = value - step >= range.start - step / 2,
            incrementEnabled = value + step <= range.endInclusive + step / 2,
        )
    }
}

@Composable
internal fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        )
        options.forEach { (value, label) ->
            GlassRadioRow(label = label, selected = value == selected, onClick = { onSelect(value) })
        }
    }
}

/** Sprachcode (2-3 Buchstaben, ISO 639), leer = keine Praeferenz. */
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

@Composable
internal fun InfoText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
    )
}

/** Einbettung der bestehenden Abschnitte (Profile, PIN, Backup, Updates) in Glas-Optik. */
@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    GlassSection {
        Column(Modifier.fillMaxWidth().padding(C0reTheme.spacing.l)) { content() }
    }
}

internal val SectionIcons: Map<SettingsSection, ImageVector> = mapOf(
    SettingsSection.SOURCES to C0reIcons.Add,
    SettingsSection.CATEGORIES to C0reIcons.LiveTv,
    SettingsSection.EPG_SYNC to C0reIcons.Epg,
    SettingsSection.APPEARANCE to C0reIcons.Settings,
    SettingsSection.PLAYBACK to C0reIcons.Play,
    SettingsSection.SUBTITLES to C0reIcons.Subtitles,
    SettingsSection.ADVANCED to C0reIcons.Speed,
    SettingsSection.PARENTAL to C0reIcons.Lock,
    SettingsSection.PROFILES to C0reIcons.Profile,
    SettingsSection.SERVICES to C0reIcons.Cast,
    SettingsSection.STORAGE to C0reIcons.Download,
    SettingsSection.UPDATES to C0reIcons.Refresh,
    SettingsSection.ABOUT to C0reIcons.Info,
)

/** Bereiche der Einstellungen (Gliederung wie Android; Quellen oeffnen den eigenen Quellen-Bereich). */
internal enum class SettingsSection { SOURCES, CATEGORIES, EPG_SYNC, APPEARANCE, PLAYBACK, SUBTITLES, ADVANCED, PARENTAL, PROFILES, SERVICES, STORAGE, UPDATES, ABOUT }

private val STEPPER_WIDTH = 240.dp

/** Nur unter Android verfuegbare Einstellung: sichtbar, aber deaktiviert, mit kurzem Grund. */
@Composable
internal fun AndroidOnlyRow(label: String, reason: String, androidOnly: String) {
    Column {
        com.c0replayer.core.designsystem.component.GlassToggleRow(label, false, {}, enabled = false)
        InfoText("$androidOnly - $reason")
    }
}
