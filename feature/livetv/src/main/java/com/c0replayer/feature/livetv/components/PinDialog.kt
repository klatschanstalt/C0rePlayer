package com.c0replayer.feature.livetv.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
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

    GlassDialog(
        onDismiss = onDismiss,
        title = title,
        confirm = {
            GlassButton(onClick = { onSubmit(pin) }, enabled = canSubmit) { Text(stringResource(R.string.livetv_pin_unlock)) }
        },
        dismiss = {
            GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.livetv_cancel)) }
        },
    ) {
        val supporting = when (lastResult) {
            is PinCheck.Wrong -> pluralStringResource(R.plurals.livetv_pin_wrong, lastResult.remainingAttempts, lastResult.remainingAttempts)
            is PinCheck.LockedOut -> stringResource(R.string.livetv_pin_locked_out, LocalizedTimeFormat.format(lockFormat, lastResult.untilMs))
            else -> stringResource(R.string.livetv_pin_hint)
        }
        GlassTextField(
            value = pin,
            onValueChange = { value -> pin = value.filter(Char::isDigit).take(PIN_MAX) },
            label = stringResource(R.string.livetv_pin_label),
            leadingIcon = C0reIcons.Lock,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit(pin) }),
            isError = failed,
            supportingText = supporting,
            modifier = Modifier
                .focusRequester(focus)
                .semantics { if (failed) liveRegion = LiveRegionMode.Assertive },
        )
    }
}
