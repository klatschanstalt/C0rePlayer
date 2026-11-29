package com.c0replayer.feature.vod

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.datastore.PinCheck
import java.time.format.FormatStyle

/** PIN-Abfrage für gesperrte VOD-Kategorien (gleiches Verhalten wie im Live-TV). */
@Composable
internal fun VodPinDialog(lastResult: PinCheck?, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val lockFormat = remember(locale) { LocalizedTimeFormat.time(locale, FormatStyle.MEDIUM) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vod_pin_title)) },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { value -> pin = value.filter(Char::isDigit).take(8) },
                label = { Text(stringResource(R.string.vod_pin_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                isError = lastResult is PinCheck.Wrong || lastResult is PinCheck.LockedOut,
                supportingText = {
                    when (lastResult) {
                        is PinCheck.Wrong -> Text(pluralStringResource(R.plurals.vod_pin_wrong, lastResult.remainingAttempts, lastResult.remainingAttempts))
                        is PinCheck.LockedOut -> Text(
                            stringResource(R.string.vod_pin_locked_out, LocalizedTimeFormat.format(lockFormat, lastResult.untilMs)),
                        )
                        else -> Unit
                    }
                },
            )
        },
        confirmButton = { TextButton(onClick = { onSubmit(pin) }, enabled = pin.length >= 4) { Text(stringResource(R.string.vod_pin_unlock)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.vod_cancel)) } },
    )
}
