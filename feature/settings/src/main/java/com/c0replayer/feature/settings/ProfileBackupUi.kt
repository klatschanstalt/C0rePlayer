package com.c0replayer.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Profile

/** Mindestlänge des Backup-Passworts (die Datei enthält Zugangsdaten). */
internal const val BACKUP_PASSWORD_MIN_LENGTH = 8

/** Einzelnes Profil in der Liste: Klick wechselt, Stift bearbeitet, Papierkorb löscht (nicht beim Standardprofil). */
@Composable
internal fun ProfileRow(
    profile: Profile,
    active: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val iconShape = MaterialTheme.shapes.extraLarge
    val name = if (profile.isDefault && profile.name == Profile.DEFAULT_NAME) stringResource(R.string.settings_profile_default_name) else profile.name
    val details = listOfNotNull(
        if (active) stringResource(R.string.settings_profile_active) else null,
        if (profile.isKids) stringResource(R.string.settings_profile_kids_label) else null,
    ).joinToString(" · ").ifEmpty { null }
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = details?.let { { Text(it) } },
        leadingContent = if (active) {
            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
        trailingContent = {
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.settings_profile_edit_action))
                }
                if (!profile.isDefault) {
                    IconButton(onClick = onDelete, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.settings_remove))
                    }
                }
            }
        },
        modifier = Modifier
            .settingRow(shape)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.settings_profile_add else R.string.settings_profile_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(Profile.MAX_NAME_LENGTH) },
                    label = { Text(stringResource(R.string.settings_profile_name)) },
                    singleLine = true,
                )
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Switch) { kids = !kids },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.settings_profile_kids_switch), Modifier.weight(1f))
                    Switch(checked = kids, onCheckedChange = null)
                }
                Text(
                    stringResource(R.string.settings_profile_kids_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, kids) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

@Composable
internal fun ProfileDeleteDialog(profile: Profile, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_profile_delete_title)) },
        text = { Text(stringResource(R.string.settings_profile_delete_message, profile.name)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_remove)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

/** PIN-Abfrage zum Verlassen des Kinderprofils. */
@Composable
internal fun ProfilePinDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_profile_pin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(stringResource(R.string.settings_profile_pin_message), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text(stringResource(R.string.settings_pin_current)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(pin) }, enabled = pin.length >= 4) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

/**
 * Passwortabfrage für Backup. Beim Export ([confirmRepeat] = true) mit Wiederholung und Mindestlänge,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.settings_backup_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (confirmRepeat) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text(stringResource(R.string.settings_backup_password_repeat)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(password) }, enabled = valid) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

@Composable
internal fun BackupRestoreDialog(summary: com.c0replayer.core.data.backup.BackupSummary, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_backup_restore_title)) },
        text = {
            Text(stringResource(R.string.settings_backup_restore_message, summary.sources, summary.profiles, summary.categories, summary.favorites))
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_backup_restore_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}
