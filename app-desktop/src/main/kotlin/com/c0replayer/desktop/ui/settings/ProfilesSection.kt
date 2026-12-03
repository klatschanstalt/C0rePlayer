package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.c0replayer.core.data.profile.ProfileResult
import com.c0replayer.core.model.Profile
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.cancel
import com.c0replayer.desktop.ui.confirm
import com.c0replayer.desktop.ui.pinLabel
import com.c0replayer.desktop.ui.pinLockedUntil
import com.c0replayer.desktop.ui.pinWrong
import com.c0replayer.desktop.ui.profileAdd
import com.c0replayer.desktop.ui.profileActive
import com.c0replayer.desktop.ui.profileCannotDeleteDefault
import com.c0replayer.desktop.ui.profileDelete
import com.c0replayer.desktop.ui.profileDeleteConfirm
import com.c0replayer.desktop.ui.profileDuplicate
import com.c0replayer.desktop.ui.profileInvalidName
import com.c0replayer.desktop.ui.profileKids
import com.c0replayer.desktop.ui.profileName
import com.c0replayer.desktop.ui.profileNotFound
import com.c0replayer.desktop.ui.profilePinNeeded
import com.c0replayer.desktop.ui.profileRename
import com.c0replayer.desktop.ui.profileSwitch
import com.c0replayer.desktop.ui.profilesTitle
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** Meldungstext zu einem Ergebnis (`null` bei Erfolg). */
internal fun Texts.describe(result: ProfileResult): String? = when (result) {
    ProfileResult.Done -> null
    ProfileResult.InvalidName -> profileInvalidName
    ProfileResult.DuplicateName -> profileDuplicate
    ProfileResult.NotFound -> profileNotFound
    ProfileResult.CannotDeleteDefault -> profileCannotDeleteDefault
    ProfileResult.PinRequired -> profilePinNeeded
    is ProfileResult.WrongPin -> pinWrong(result.remainingAttempts)
    is ProfileResult.LockedOut -> pinLockedUntil(formatTime(result.untilMs))
}

internal fun formatTime(ms: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))

/** Einfacher PIN-Dialog; [onSubmit] liefert eine Fehlermeldung oder `null` (= Dialog schließen). */
@Composable
internal fun PinPromptDialog(texts: Texts, title: String, onDismiss: () -> Unit, onSubmit: suspend (String) -> String?) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text(texts.pinLabel) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = pin.length >= 4, onClick = {
                scope.launch {
                    error = onSubmit(pin)
                    pin = ""
                }
            }) { Text(texts.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(texts.cancel) } },
    )
}

private class ProfileForm(val id: Long?, val name: String, val isKids: Boolean)

/** Eine PIN-pflichtige Aktion; wird mit der eingegebenen PIN (oder zuerst ohne) ausgeführt. */
private typealias ProfileAction = suspend (String?) -> ProfileResult

@Composable
fun ProfilesSection(graph: AppGraph, texts: Texts) {
    val profiles by graph.profiles.profiles.collectAsState(emptyList())
    val active by graph.profiles.activeProfile.collectAsState(null)
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf<ProfileForm?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var pinAction by remember { mutableStateOf<ProfileAction?>(null) }
    var deleteTarget by remember { mutableStateOf<Profile?>(null) }

    /** Führt [action] zuerst ohne PIN aus; verlangt das Repository eine PIN, öffnet sich der PIN-Dialog. */
    fun execute(action: ProfileAction, onDone: () -> Unit = {}) {
        scope.launch {
            val result = action(null)
            when {
                result == ProfileResult.Done -> { message = null; onDone() }
                result == ProfileResult.PinRequired -> pinAction = { pin -> action(pin).also { if (it == ProfileResult.Done) onDone() } }
                else -> message = texts.describe(result)
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texts.profilesTitle, style = MaterialTheme.typography.titleMedium)
        profiles.forEach { profile ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val tags = buildList {
                        if (profile.isKids) add(texts.profileKids)
                        if (profile.id == active?.id) add(texts.profileActive)
                    }
                    Text(profile.name)
                    if (tags.isNotEmpty()) {
                        Text(tags.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (profile.id != active?.id) {
                    TextButton(onClick = { execute({ pin -> graph.profiles.switchTo(profile.id, pin) }) }) { Text(texts.profileSwitch) }
                }
                TextButton(onClick = { formError = null; form = ProfileForm(profile.id, profile.name, profile.isKids) }) { Text(texts.profileRename) }
                if (!profile.isDefault) TextButton(onClick = { deleteTarget = profile }) { Text(texts.profileDelete) }
            }
        }
        TextButton(onClick = { formError = null; form = ProfileForm(null, "", false) }) { Text("+ ${texts.profileAdd}") }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    form?.let { f ->
        var name by remember(f) { mutableStateOf(f.name) }
        var kids by remember(f) { mutableStateOf(f.isKids) }
        AlertDialog(
            onDismissRequest = { form = null },
            title = { Text(if (f.id == null) texts.profileAdd else texts.profileRename) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(Profile.MAX_NAME_LENGTH) }, label = { Text(texts.profileName) }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = kids, onCheckedChange = { kids = it })
                        Text(texts.profileKids)
                    }
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val id = f.id
                        val result = if (id == null) graph.profiles.create(name, kids) else graph.profiles.update(id, name, kids)
                        when (result) {
                            ProfileResult.Done -> form = null
                            ProfileResult.PinRequired -> {
                                form = null
                                pinAction = { pin -> graph.profiles.update(id!!, name, kids, pin) }
                            }
                            else -> formError = texts.describe(result)
                        }
                    }
                }) { Text(texts.confirm) }
            },
            dismissButton = { TextButton(onClick = { form = null }) { Text(texts.cancel) } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("${texts.profileDelete}: ${target.name}") },
            text = { Text(texts.profileDeleteConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    execute({ pin -> graph.profiles.delete(target.id, pin) })
                }) { Text(texts.profileDelete) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(texts.cancel) } },
        )
    }

    pinAction?.let { action ->
        PinPromptDialog(
            texts = texts,
            title = texts.profilePinNeeded,
            onDismiss = { pinAction = null },
            onSubmit = { pin ->
                val result = action(pin)
                if (result == ProfileResult.Done) {
                    pinAction = null
                    message = null
                    null
                } else {
                    texts.describe(result)
                }
            },
        )
    }
}
