package com.c0replayer.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Profile
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment

/** Mindestlaenge des Backup-Passworts (die Datei enthaelt Zugangsdaten). */
internal const val BACKUP_PASSWORD_MIN_LENGTH = 8

/** Einzelnes Profil in der Glas-Gruppe: Klick wechselt, Stift bearbeitet, Papierkorb loescht (nicht beim Standardprofil). */
@Composable
internal fun ProfileRow(
    profile: Profile,
    active: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val name = if (profile.isDefault && profile.name == Profile.DEFAULT_NAME) stringResource(R.string.settings_profile_default_name) else profile.name
    val details = listOfNotNull(
        if (active) stringResource(R.string.settings_profile_active) else null,
        if (profile.isKids) stringResource(R.string.settings_profile_kids_label) else null,
    ).joinToString(" · ").ifEmpty { null }
    RowLayout(
        title = name,
        subtitle = details,
        icon = if (active) C0reIcons.Profile else null,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                GlassIconButton(C0reIcons.Edit, stringResource(R.string.settings_profile_edit_action), onEdit)
                if (!profile.isDefault) {
                    GlassIconButton(C0reIcons.Delete, stringResource(R.string.settings_remove), onDelete)
                }
            }
        },
        modifier = Modifier
            .settingRow(rowShape())
            .then(if (active) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) else Modifier)
            .semantics { selected = active }
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.settings_profile_select), onClick = onSelect),
    )
}

/** Anlegen ([initial] = `null`) oder Bearbeiten eines Profils. */
@Composable
internal fun ProfileEditorDialog(initial: Profile?, onSave: (name: String, isKids: Boolean) -> Unit, onDismiss: () -> Unit) {
    var name by remember {
        mutableStateOf(if (initial == null || (initial.isDefault && initial.name == Profile.DEFAULT_NAME)) "" else initial.name)
    }
    var kids by remember { mutableStateOf(initial?.isKids ?: false) }
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(if (initial == null) R.string.settings_profile_add else R.string.settings_profile_edit),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_save), { onSave(name, kids) }, name.isNotBlank()) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassTextField(
                value = name,
                onValueChange = { name = it.take(Profile.MAX_NAME_LENGTH) },
                label = stringResource(R.string.settings_profile_name),
            )
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Switch) { kids = !kids },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.settings_profile_kids_switch), Modifier.weight(1f))
                GlassSwitch(checked = kids, onCheckedChange = null)
            }
            Text(
                stringResource(R.string.settings_profile_kids_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ProfileDeleteDialog(profile: Profile, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_profile_delete_title),
        text = stringResource(R.string.settings_profile_delete_message, profile.name),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_remove), onConfirm) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    )
}

/** PIN-Abfrage zum Verlassen des Kinderprofils. */
@Composable
internal fun ProfilePinDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.settings_profile_pin_title),
    message: String = stringResource(R.string.settings_profile_pin_message),
    confirmLabel: String = stringResource(R.string.settings_save),
) {
    var pin by remember { mutableStateOf("") }
    GlassDialog(
        secure = true,
        onDismiss = onDismiss,
        title = title,
        text = message,
        confirm = { DialogConfirmButton(confirmLabel, { onConfirm(pin) }, pin.length >= 4) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        PinField(stringResource(R.string.settings_pin_current), pin) { pin = it }
    }
}

/**
 * Passwortabfrage fuer Backup. Beim Export ([confirmRepeat] = true) mit Wiederholung und Mindestlaenge,
 * beim Import nur ein Feld.
 */
@Composable
internal fun BackupPasswordDialog(
    title: String,
    hint: String,
    confirmRepeat: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = if (confirmRepeat) password.length >= BACKUP_PASSWORD_MIN_LENGTH && password == repeat else password.isNotEmpty()
    GlassDialog(
        secure = true,
        onDismiss = onDismiss,
        title = title,
        text = hint,
        confirm = { DialogConfirmButton(stringResource(R.string.settings_save), { onConfirm(password) }, valid) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassTextField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.settings_backup_password),
                secure = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            if (confirmRepeat) {
                GlassTextField(
                    value = repeat,
                    onValueChange = { repeat = it },
                    label = stringResource(R.string.settings_backup_password_repeat),
                    secure = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
        }
    }
}

@Composable
internal fun BackupRestoreDialog(
    summary: com.c0replayer.core.data.backup.BackupSummary,
    pinRequired: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    GlassDialog(
        secure = pinRequired,
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_backup_restore_title),
        text = stringResource(
            R.string.settings_backup_restore_message,
            pluralStringResource(R.plurals.settings_count_sources, summary.sources, summary.sources),
            pluralStringResource(R.plurals.settings_count_profiles, summary.profiles, summary.profiles),
            pluralStringResource(R.plurals.settings_count_category_customizations, summary.categories, summary.categories),
            pluralStringResource(R.plurals.settings_count_favorites, summary.favorites, summary.favorites),
        ),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_backup_restore_confirm), { onConfirm(pin) }, !pinRequired || pin.length >= 4) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val extras = buildList {
                if (summary.progress > 0) add(pluralStringResource(R.plurals.settings_count_progress, summary.progress, summary.progress))
                if (summary.hasParentalPin) add(stringResource(R.string.settings_backup_extra_pin))
                if (summary.hasOpenSubtitles) add(stringResource(R.string.settings_backup_extra_opensubtitles))
                if (summary.hasTrakt) add(stringResource(R.string.settings_backup_extra_trakt))
            }
            if (extras.isNotEmpty()) {
                Text(stringResource(R.string.settings_backup_extras, extras.joinToString(", ")), style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(R.string.settings_backup_scope_included), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(R.string.settings_backup_scope_excluded),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (pinRequired) {
                Text(stringResource(R.string.settings_backup_restore_pin_hint), style = MaterialTheme.typography.bodySmall)
                PinField(stringResource(R.string.settings_pin_current), pin) { pin = it }
            }
        }
    }
}
