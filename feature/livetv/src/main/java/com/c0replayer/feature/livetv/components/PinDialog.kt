package com.c0replayer.feature.livetv.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.designsystem.haptics.rememberC0reHaptics
import com.c0replayer.feature.livetv.R
import java.time.format.FormatStyle

/** Mindest- und Höchstlänge des Kindersicherungs-PINs. */
private const val PIN_MIN = 4
private const val PIN_MAX = 8

/**
 * PIN-Abfrage des Tresors (Kindersicherung). Feld erhält beim Öffnen den Fokus, „Fertig“ auf der Tastatur
 * bestätigt; falsche Eingaben werden haptisch und per Live-Region (Screenreader) gemeldet und das Feld geleert.
 */
@Composable
fun PinDialog(
    title: String,
    lastResult: PinCheck?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val lockFormat = remember(locale) { LocalizedTimeFormat.time(locale, FormatStyle.MEDIUM) }
    val focus = remember { FocusRequester() }
    val haptics = rememberC0reHaptics()
    val failed = lastResult is PinCheck.Wrong || lastResult is PinCheck.LockedOut
    val canSubmit = pin.length >= PIN_MIN && lastResult !is PinCheck.LockedOut

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(lastResult) {
        if (failed) {
            haptics.reject()
            pin = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { value -> pin = value.filter(Char::isDigit).take(PIN_MAX) },
                label = { Text(stringResource(R.string.livetv_pin_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit(pin) }),
                isError = failed,
                supportingText = {
                    when (lastResult) {
                        is PinCheck.Wrong -> Text(
                            pluralStringResource(R.plurals.livetv_pin_wrong, lastResult.remainingAttempts, lastResult.remainingAttempts),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                        is PinCheck.LockedOut -> Text(
                            stringResource(R.string.livetv_pin_locked_out, LocalizedTimeFormat.format(lockFormat, lastResult.untilMs)),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                        else -> Text(stringResource(R.string.livetv_pin_hint))
                    }
                },
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { onSubmit(pin) }, enabled = canSubmit) { Text(stringResource(R.string.livetv_pin_unlock)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.livetv_cancel)) } },
    )
}
