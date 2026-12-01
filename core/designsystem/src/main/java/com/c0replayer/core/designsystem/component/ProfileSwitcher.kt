package com.c0replayer.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Ein Profil in der Auswahl; [isDefault] = Standardprofil (Name wird übersetzt angezeigt). */
data class ProfileChoice(val id: Long, val name: String, val isKids: Boolean, val isDefault: Boolean = false)

/** Warum eine PIN abgefragt wird. */
enum class ProfilePinIssue { Required, Wrong, LockedOut }

/** Offene PIN-Abfrage für den Wechsel zu Profil [targetId]. */
data class ProfilePinUi(val targetId: Long, val issue: ProfilePinIssue)

/** Reine Hilfen (JVM-testbar). */
object ProfileSwitcherLogic {
    const val PIN_MIN = 4
    const val PIN_MAX = 8

    fun sanitizePin(raw: String): String = raw.filter { it in '0'..'9' }.take(PIN_MAX)

    fun canSubmit(pin: String, issue: ProfilePinIssue): Boolean = pin.length >= PIN_MIN && issue != ProfilePinIssue.LockedOut
}

@Composable
private fun ProfileChoice.displayName(): String = if (isDefault) stringResource(R.string.c0re_profile_default_name) else name

@Composable
private fun isTelevisionUi(): Boolean =
    (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

/** Runder Glas-Avatar des aktiven Profils (Initialen bzw. Kinder-Symbol) für Top-Bars. */
@Composable
fun ProfileSwitcherButton(active: ProfileChoice?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = active?.displayName().orEmpty()
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        contentDescription = if (active == null) stringResource(R.string.c0re_profile_switch) else stringResource(R.string.c0re_profile_active, name),
    ) {
        if (active?.isKids == true) {
            Icon(C0reIcons.Kids, contentDescription = null, modifier = Modifier.size(24.dp))
        } else if (active == null) {
            Icon(C0reIcons.Profile, contentDescription = null, modifier = Modifier.size(24.dp))
        } else {
            Text(initialsOf(name), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ProfileRow(profile: ProfileChoice, active: Boolean, onClick: () -> Unit) {
    val name = profile.displayName()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { selected = active }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = C0reTheme.spacing.xl, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileSwitcherButton(active = profile, onClick = onClick)
        Spacer(Modifier.width(C0reTheme.spacing.m))
        Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (active) Icon(C0reIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/** Profil-Auswahl: Bottom-Sheet, auf Android TV ein Dialog. Das aktive Profil trägt ein Häkchen. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitcherSheet(
    profiles: List<ProfileChoice>,
    activeId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    television: Boolean = isTelevisionUi(),
) {
    val title = stringResource(R.string.c0re_profile_sheet_title)
    val list: @Composable () -> Unit = {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            profiles.forEach { ProfileRow(it, active = it.id == activeId, onClick = { onSelect(it.id) }) }
        }
    }
    if (television) {
        GlassDialog(
            onDismiss = onDismiss,
            title = title,
            modifier = modifier,
            confirm = { GlassButton(onClick = onDismiss) { Text(stringResource(R.string.c0re_profile_close)) } },
        ) { list() }
    } else {
        GlassBottomSheet(
            onDismiss = onDismiss,
            modifier = modifier,
            title = { Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
        ) { list() }
    }
}

/** PIN-Abfrage (maskiert, Ziffern) mit Hinweis im Info-Stil (kein Rot). */
@Composable
fun ProfilePinDialog(issue: ProfilePinIssue, onSubmit: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var pin by remember(issue) { mutableStateOf("") }
    val message = stringResource(
        when (issue) {
            ProfilePinIssue.Required -> R.string.c0re_profile_pin_required
            ProfilePinIssue.Wrong -> R.string.c0re_profile_pin_wrong
            ProfilePinIssue.LockedOut -> R.string.c0re_profile_pin_locked
        },
    )
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.c0re_profile_pin_title),
        text = message,
        modifier = modifier,
        secure = true,
        dismiss = { GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.c0re_profile_pin_cancel)) } },
        confirm = {
            GlassButton(onClick = { onSubmit(pin) }, enabled = ProfileSwitcherLogic.canSubmit(pin, issue)) {
                Text(stringResource(R.string.c0re_profile_pin_confirm))
            }
        },
    ) {
        GlassTextField(
            value = pin,
            onValueChange = { pin = ProfileSwitcherLogic.sanitizePin(it) },
            label = stringResource(R.string.c0re_profile_pin_label),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Avatar-Button samt Auswahl und PIN-Dialog für die Top-Bars. Zustandslos bis auf „Auswahl offen“;
 * Wechsel und PIN-Prüfung liegen im ViewModel ([onSwitch], [pin], [onSubmitPin], [onDismissPin]).
 */
@Composable
fun ProfileSwitcher(
    profiles: List<ProfileChoice>,
    activeId: Long?,
    pin: ProfilePinUi?,
    onSwitch: (Long) -> Unit,
    onSubmitPin: (Long, String) -> Unit,
    onDismissPin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    ProfileSwitcherButton(active = profiles.firstOrNull { it.id == activeId }, onClick = { open = true }, modifier = modifier)
    if (open) {
        ProfileSwitcherSheet(
            profiles = profiles,
            activeId = activeId,
            onSelect = { id ->
                open = false
                if (id != activeId) onSwitch(id)
            },
            onDismiss = { open = false },
        )
    }
    if (pin != null) {
        ProfilePinDialog(pin.issue, onSubmit = { onSubmitPin(pin.targetId, it) }, onDismiss = onDismissPin)
    }
}
