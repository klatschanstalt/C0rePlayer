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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.c0replayer.core.datastore.PinCheck
import java.text.DateFormat
import java.util.Date

/** PIN-Abfrage für gesperrte VOD-Kategorien (gleiches Verhalten wie im Live-TV). */
@Composable
internal fun VodPinDialog(lastResult: PinCheck?, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gesperrte Kategorie") },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { value -> pin = value.filter(Char::isDigit).take(8) },
                label = { Text("PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                isError = lastResult is PinCheck.Wrong || lastResult is PinCheck.LockedOut,
                supportingText = {
                    when (lastResult) {
                        is PinCheck.Wrong -> Text("Falscher PIN – noch ${lastResult.remainingAttempts} Versuche")
                        is PinCheck.LockedOut -> Text(
                            "Zu viele Fehlversuche. Gesperrt bis ${DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(lastResult.untilMs))}",
                        )
                        else -> Unit
                    }
                },
            )
        },
        confirmButton = { TextButton(onClick = { onSubmit(pin) }, enabled = pin.length >= 4) { Text("Entsperren") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
