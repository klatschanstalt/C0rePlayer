package com.c0replayer.feature.vod

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassTextField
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
    val supporting = when (lastResult) {
        is PinCheck.Wrong -> pluralStringResource(R.plurals.vod_pin_wrong, lastResult.remainingAttempts, lastResult.remainingAttempts)
        is PinCheck.LockedOut -> stringResource(R.string.vod_pin_locked_out, LocalizedTimeFormat.format(lockFormat, lastResult.untilMs))
        else -> null
    }
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.vod_pin_title),
        dismiss = { GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.vod_cancel)) } },
        confirm = {
            GlassButton(onClick = { onSubmit(pin) }, enabled = pin.length >= 4) { Text(stringResource(R.string.vod_pin_unlock)) }
        },
    ) {
        GlassTextField(
            value = pin,
            onValueChange = { value -> pin = value.filter(Char::isDigit).take(8) },
            label = stringResource(R.string.vod_pin_label),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = lastResult is PinCheck.Wrong || lastResult is PinCheck.LockedOut,
            supportingText = supporting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
