package com.c0replayer.feature.settings.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.feature.settings.ClickRow
import com.c0replayer.feature.settings.DialogConfirmButton
import com.c0replayer.feature.settings.DialogDismissButton
import com.c0replayer.feature.settings.GroupDivider
import com.c0replayer.feature.settings.InfoNote
import com.c0replayer.feature.settings.InfoRow
import com.c0replayer.feature.settings.R
import com.c0replayer.feature.settings.ToggleRow

/** Vom [com.c0replayer.feature.settings.SettingsRoute] bereitgestellt; ohne Wert (Vorschau/Tests) entfällt der Abschnitt. */
internal val LocalUpdateViewModel = staticCompositionLocalOf<UpdateViewModel?> { null }

/** Abschnitt "Updates" auf der Info-Seite (Version, Schalter, Prüfen, Status). */
@Composable
internal fun UpdatesSectionContent(viewModel: UpdateViewModel) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val auto by viewModel.autoCheck.collectAsStateWithLifecycle()
    InfoRow(stringResource(R.string.settings_update_version), viewModel.currentVersion.ifBlank { "-" })
    if (status is UpdateStatus.Unsupported) {
        GroupDivider()
        InfoNote(stringResource(R.string.settings_update_store))
        return
    }
    GroupDivider()
    ToggleRow(
        title = stringResource(R.string.settings_update_auto),
        subtitle = stringResource(R.string.settings_update_auto_summary),
        checked = auto,
        onChange = viewModel::setAutoCheck,
    )
    GroupDivider()
    val busy = status is UpdateStatus.Checking || status is UpdateStatus.Downloading || status is UpdateStatus.Installing
    ClickRow(
        title = stringResource(R.string.settings_update_check),
        subtitle = updateStatusText(status),
        icon = C0reIcons.Refresh,
        onClick = { if (!busy) viewModel.check() },
    )
    val s = status
    if (s is UpdateStatus.Downloading && s.progress >= 0f) {
        ProgressStrip(s.progress, Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s))
    }
    if (s is UpdateStatus.Available || s is UpdateStatus.NeedsInstallPermission) {
        GroupDivider()
        ClickRow(
            title = stringResource(R.string.settings_update_install),
            subtitle = null,
            icon = C0reIcons.Download,
            onClick = viewModel::downloadAndInstall,
        )
    }
}

@Composable
private fun updateStatusText(status: UpdateStatus): String? = when (status) {
    UpdateStatus.Idle -> null
    UpdateStatus.Checking -> stringResource(R.string.settings_update_checking)
    UpdateStatus.UpToDate -> stringResource(R.string.settings_update_current)
    is UpdateStatus.Available -> stringResource(R.string.settings_update_available, status.release.version)
    is UpdateStatus.Downloading -> stringResource(R.string.settings_update_downloading)
    is UpdateStatus.ReadyToInstall, is UpdateStatus.Installing -> stringResource(R.string.settings_update_installing)
    is UpdateStatus.NeedsInstallPermission -> stringResource(R.string.settings_update_permission)
    is UpdateStatus.Error -> stringResource(R.string.settings_update_error, status.message)
    is UpdateStatus.Unsupported -> stringResource(R.string.settings_update_store)
}

/**
 * Dialog bei verfügbarem Update (Version, gekürzte Release-Notizen, Herunterladen/Später). Wird einmal an der App-Wurzel
 * eingebunden; löst außerdem die automatische Prüfung aus (höchstens alle 24 h, nur bei aktivem Schalter).
 */
@Composable
fun UpdatePrompt(viewModel: UpdateViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.autoCheckIfDue() }
    val status by viewModel.status.collectAsStateWithLifecycle()
    var hiddenVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val release = when (val s = status) {
        is UpdateStatus.Available -> s.release
        is UpdateStatus.Downloading -> s.release
        is UpdateStatus.Error -> s.release
        else -> null
    } ?: return
    if (hiddenVersion == release.version) return
    val downloading = status is UpdateStatus.Downloading
    val dismiss = { hiddenVersion = release.version; viewModel.dismiss() }
    GlassDialog(
        onDismiss = { if (!downloading) dismiss() },
        title = stringResource(R.string.settings_update_dialog_title, release.version),
        confirm = {
            DialogConfirmButton(
                stringResource(R.string.settings_update_install),
                onClick = viewModel::downloadAndInstall,
                enabled = !downloading,
            )
        },
        dismiss = { DialogDismissButton(stringResource(R.string.settings_update_later), dismiss) },
    ) {
        val notes = UpdatePolicy.shortNotes(release.notes)
        Column {
            if (notes.isNotBlank()) {
                Text(notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val s = status
            if (s is UpdateStatus.Downloading) {
                Text(
                    stringResource(R.string.settings_update_downloading),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = C0reTheme.spacing.m),
                )
                if (s.progress >= 0f) ProgressStrip(s.progress, Modifier.padding(top = C0reTheme.spacing.s))
            }
            if (s is UpdateStatus.Error) {
                Text(
                    stringResource(R.string.settings_update_error, s.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = C0reTheme.spacing.m),
                )
            }
        }
    }
}
