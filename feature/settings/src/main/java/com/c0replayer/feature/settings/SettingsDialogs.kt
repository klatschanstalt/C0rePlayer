package com.c0replayer.feature.settings

import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.window.DialogWindowProvider
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SourceConfig

/** Primaere Dialogaktion als Glas-Button. */
@Composable
internal fun DialogConfirmButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    GlassButton(onClick = onClick, enabled = enabled) { Text(text) }
}

/** Abbrechen/Schliessen als unaufdringlicher Glas-Button. */
@Composable
internal fun DialogDismissButton(text: String = stringResource(R.string.settings_cancel), onClick: () -> Unit) {
    GlassButton(onClick = onClick, style = GlassButtonStyle.Ghost) { Text(text) }
}

/** Setzt FLAG_SECURE auf das umgebende Dialog-Fenster (kein Screenshot/keine Aufnahme); wirkungslos ausserhalb eines Dialogs. */
@Composable
internal fun SecureDialogWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val provider = (view as? DialogWindowProvider) ?: (view.parent as? DialogWindowProvider)
        provider?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { }
    }
}

@Composable
internal fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    GlassTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = label,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

@Composable
internal fun DeleteSourceDialog(source: SourceConfig, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_delete_source_title),
        text = stringResource(R.string.settings_delete_source_message, source.name),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_remove), onConfirm) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    )
}

@Composable
internal fun PinSettingsDialog(isPinSet: Boolean, onSave: (String, String?) -> Unit, onClear: (String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = newPin.length in 4..8 && newPin == confirm && (!isPinSet || current.length >= 4)
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(if (isPinSet) R.string.settings_pin_change else R.string.settings_pin_set),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_save), { onSave(newPin, current.ifEmpty { null }) }, valid) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            if (isPinSet) PinField(stringResource(R.string.settings_pin_current), current) { current = it }
            PinField(stringResource(R.string.settings_pin_new), newPin) { newPin = it }
            PinField(stringResource(R.string.settings_pin_repeat), confirm) { confirm = it }
            if (isPinSet) {
                GlassButton(onClick = { onClear(current) }, enabled = current.length >= 4, style = GlassButtonStyle.Secondary) {
                    Text(stringResource(R.string.settings_pin_disable))
                }
            }
        }
    }
}

@Composable
internal fun CredentialsDialog(title: String, hint: String, fields: List<Pair<String, Boolean>>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val values = remember { mutableStateOf(List(fields.size) { "" }) }
    GlassDialog(
        onDismiss = onDismiss,
        title = title,
        text = hint,
        confirm = { DialogConfirmButton(stringResource(R.string.settings_save), { onSave(values.value) }) },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            fields.forEachIndexed { index, (label, secret) ->
                GlassTextField(
                    value = values.value[index],
                    onValueChange = { v -> values.value = values.value.toMutableList().also { it[index] = v } },
                    label = label,
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                )
            }
            Text(
                stringResource(R.string.settings_credentials_clear_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TraktDialog(
    connected: Boolean,
    configured: Boolean,
    login: TraktLoginState,
    onSaveClient: (String, String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_trakt),
        confirm = {
            when {
                connected -> DialogConfirmButton(stringResource(R.string.settings_trakt_disconnect), onDisconnect)
                configured && login !is TraktLoginState.AwaitingUser -> DialogConfirmButton(stringResource(R.string.settings_trakt_connect), onConnect)
                else -> DialogConfirmButton(stringResource(R.string.settings_close), onDismiss)
            }
        },
        dismiss = if (connected || (configured && login !is TraktLoginState.AwaitingUser)) {
            { DialogDismissButton(stringResource(R.string.settings_close), onDismiss) }
        } else {
            null
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            when {
                login is TraktLoginState.AwaitingUser -> {
                    Text(stringResource(R.string.settings_trakt_open_url, login.verificationUrl), style = MaterialTheme.typography.bodyMedium)
                    Text(login.userCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
                connected -> Text(stringResource(R.string.settings_trakt_connected_message), style = MaterialTheme.typography.bodyMedium)
                else -> {
                    Text(stringResource(R.string.settings_trakt_setup_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    GlassTextField(clientId, { clientId = it }, label = stringResource(R.string.settings_trakt_client_id))
                    GlassTextField(
                        clientSecret,
                        { clientSecret = it },
                        label = stringResource(R.string.settings_trakt_client_secret),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    GlassButton(onClick = { onSaveClient(clientId, clientSecret) }, enabled = clientId.isNotBlank(), style = GlassButtonStyle.Secondary) {
                        Text(stringResource(R.string.settings_trakt_save_client))
                    }
                }
            }
            if (login is TraktLoginState.Failed) InfoNote(login.message)
        }
    }
}

