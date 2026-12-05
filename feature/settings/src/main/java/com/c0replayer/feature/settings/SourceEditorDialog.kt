package com.c0replayer.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SourceType

/** Test-Tag des URL-Felds (das Label ist ein eigener Text neben dem Eingabefeld). */
internal const val SOURCE_URL_FIELD_TAG = "source-url-field"

@Composable
internal fun SourceType.label(): String = stringResource(
    when (this) {
        SourceType.M3U -> R.string.settings_source_type_m3u
        SourceType.XTREAM -> R.string.settings_source_type_xtream
        SourceType.PLEX -> R.string.settings_source_type_plex
        SourceType.JELLYFIN -> R.string.settings_source_type_jellyfin
        SourceType.EMBY -> R.string.settings_source_type_emby
        SourceType.STREMIO -> R.string.settings_source_type_stremio
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceEditorDialog(
    initial: SourceDraft,
    testing: Boolean,
    onTest: (SourceDraft) -> Unit,
    onSave: (SourceDraft) -> Unit,
    onDismiss: () -> Unit,
    expertMode: Boolean = false,
) {
    var draft by remember { mutableStateOf(initial) }
    var offsetText by remember { mutableStateOf(initial.epgOffsetMinutes.toString()) }
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            draft = draft.copy(url = uri.toString(), name = draft.name.ifBlank { uri.lastPathSegment?.substringAfterLast('/').orEmpty() })
        }
    }
    val fieldModifier = Modifier.fillMaxWidth()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(Modifier.fillMaxSize()) {
                GlassTopBar(
                    title = stringResource(if (initial.id == 0L) R.string.settings_source_add_title else R.string.settings_source_edit_title),
                    navigationIcon = { GlassIconButton(C0reIcons.Close, stringResource(R.string.settings_close), onDismiss) },
                    actions = {
                        GlassButton(onClick = { onSave(draft) }, enabled = draft.isValid, style = GlassButtonStyle.Secondary) {
                            Text(stringResource(R.string.settings_save))
                        }
                    },
                )
                Column(
                    Modifier.fillMaxSize().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(C0reTheme.spacing.l),
                    verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
                ) {
                    if (initial.id == 0L) {
                        Text(stringResource(R.string.settings_source_type), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                            SourceType.entries.forEach { type ->
                                GlassChip(selected = draft.type == type, onClick = { draft = draft.copy(type = type) }, label = type.label())
                            }
                        }
                    }
                    GlassTextField(draft.name, { draft = draft.copy(name = it) }, label = stringResource(R.string.settings_source_name), modifier = fieldModifier)

                    val urlLabel = when (draft.type) {
                        SourceType.M3U -> R.string.settings_source_url_m3u
                        SourceType.XTREAM -> R.string.settings_source_url_xtream
                        SourceType.STREMIO -> R.string.settings_source_url_stremio
                        else -> R.string.settings_source_url_server
                    }
                    GlassTextField(
                        draft.url,
                        { draft = draft.copy(url = it) },
                        label = stringResource(urlLabel),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        trailingContent = if (draft.type == SourceType.M3U) {
                            {
                                GlassIconButton(Icons.Filled.FolderOpen, stringResource(R.string.settings_source_pick_file), { filePicker.launch(arrayOf("*/*")) })
                            }
                        } else {
                            null
                        },
                        modifier = fieldModifier.testTag(SOURCE_URL_FIELD_TAG),
                    )
                    if (CleartextWarning.isCleartext(draft.url)) {
                        InfoNote(stringResource(R.string.settings_source_cleartext_warning))
                    }
                    if (draft.requiresUsername) {
                        GlassTextField(draft.username, { draft = draft.copy(username = it) }, label = stringResource(R.string.settings_source_username), modifier = fieldModifier)
                    }
                    if (draft.requiresSecret) {
                        GlassTextField(
                            draft.secret,
                            { draft = draft.copy(secret = it) },
                            label = stringResource(if (draft.type == SourceType.PLEX) R.string.settings_source_plex_token else R.string.settings_source_password),
                            placeholder = if (initial.id != 0L) stringResource(R.string.settings_source_keep_unchanged) else null,
                            secure = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = fieldModifier,
                        )
                    }
                    if (draft.type in setOf(SourceType.M3U, SourceType.XTREAM, SourceType.JELLYFIN, SourceType.EMBY)) {
                        GlassTextField(
                            draft.epgUrl,
                            { draft = draft.copy(epgUrl = it) },
                            label = stringResource(R.string.settings_source_epg_url),
                            supportingText = stringResource(R.string.settings_source_epg_url_hint),
                            modifier = fieldModifier,
                        )
                        GlassTextField(
                            offsetText,
                            { value ->
                                if (value.isEmpty() || value == "-" || value.toIntOrNull() != null) {
                                    offsetText = value
                                    draft = draft.copy(epgOffsetMinutes = value.toIntOrNull()?.coerceIn(-720, 720) ?: 0)
                                }
                            },
                            label = stringResource(R.string.settings_source_epg_offset),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = fieldModifier,
                        )
                    }
                    if (draft.type in setOf(SourceType.M3U, SourceType.XTREAM)) {
                        UserAgentPicker(
                            rawValue = draft.userAgent,
                            onRawChange = { draft = draft.copy(userAgent = it.orEmpty()) },
                            title = stringResource(R.string.settings_source_user_agent),
                            modifier = fieldModifier,
                        )
                    }
                    Text(
                        stringResource(R.string.settings_source_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                        GlassButton(onClick = { onTest(draft) }, enabled = draft.url.isNotBlank() && !testing, style = GlassButtonStyle.Secondary) {
                            if (testing) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                            } else {
                                Text(stringResource(R.string.settings_source_test))
                            }
                        }
                        GlassButton(onClick = { onSave(draft) }, enabled = draft.isValid) { Text(stringResource(R.string.settings_source_save_and_sync)) }
                    }
                }
            }
        }
    }
}
