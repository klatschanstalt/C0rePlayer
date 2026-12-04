package com.c0replayer.desktop.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassRadioRow
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.external.ExternalPlayer
import com.c0replayer.desktop.external.ExternalPlayerKind
import com.c0replayer.desktop.external.ExternalPlayerLauncher
import com.c0replayer.desktop.ui.extAddCustom
import com.c0replayer.desktop.ui.extBack
import com.c0replayer.desktop.ui.extChooseExecutable
import com.c0replayer.desktop.ui.extCustomInvalid
import com.c0replayer.desktop.ui.extDefaultHint
import com.c0replayer.desktop.ui.extDetected
import com.c0replayer.desktop.ui.extNone
import com.c0replayer.desktop.ui.extOfferOnError
import com.c0replayer.desktop.ui.extOfferOnErrorHint
import com.c0replayer.desktop.ui.extRemove
import com.c0replayer.desktop.ui.extRescan
import com.c0replayer.desktop.ui.extScanning
import java.awt.FileDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Einstellungen -> Wiedergabe -> Externe Player: erkannte Player, Standard, eigener Player, Angebot bei Fehlern. */
@Composable
internal fun ExternalPlayersPage(e: SettingsEnv, launcher: ExternalPlayerLauncher, onBack: () -> Unit) {
    val t = e.texts
    var players by remember { mutableStateOf<List<ExternalPlayer>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var offer by remember { mutableStateOf(launcher.offerOnPlaybackError) }
    LaunchedEffect(reload) {
        // Die Erkennung startet Hilfsprozesse (flatpak/reg): nie auf dem UI-Thread.
        players = withContext(Dispatchers.IO) {
            launcher.players(refresh = reload > 0)
        }
        selected = withContext(Dispatchers.IO) { launcher.defaultPlayer()?.id }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        GlassButton(onClick = onBack, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Back) { Text(t.extBack) }
        GlassButton(onClick = { reload++ }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Refresh) { Text(t.extRescan) }
    }
    val list = players
    if (list == null) {
        InfoText(t.extScanning)
    } else {
        SettingsGroup(
            title = t.extDetected,
            footnote = t.extDefaultHint,
            rows = if (list.isEmpty()) {
                listOf<@Composable () -> Unit>({ InfoText(t.extNone) })
            } else {
                list.map<ExternalPlayer, @Composable () -> Unit> { p ->
                    {
                        GlassRadioRow(
                            label = if (p.kind == ExternalPlayerKind.CUSTOM) "${p.name} (${p.executable})" else p.name,
                            selected = p.id == selected,
                            onClick = {
                                launcher.setDefault(p)
                                selected = p.id
                            },
                        )
                    }
                }
            },
        )
        val custom = list.filter { it.kind == ExternalPlayerKind.CUSTOM }
        if (custom.isNotEmpty()) {
            SettingsGroup(rows = custom.map<ExternalPlayer, @Composable () -> Unit> { p ->
                {
                    GlassButton(
                        onClick = {
                            launcher.removeCustom(p)
                            if (selected == p.id) selected = null
                            reload++
                        },
                        style = GlassButtonStyle.Ghost,
                    ) { Text("${t.extRemove}: ${p.name}") }
                }
            })
        }
    }
    var invalid by remember { mutableStateOf(false) }
    GlassButton(
        onClick = {
            invalid = false
            val dialog = FileDialog(null as java.awt.Frame?, t.extChooseExecutable, FileDialog.LOAD)
            dialog.isVisible = true
            val file = dialog.file
            val dir = dialog.directory
            if (file != null && dir != null) {
                if (launcher.addCustom(java.io.File(dir, file).path) != null) reload++ else invalid = true
            }
        },
        style = GlassButtonStyle.Secondary,
    ) { Text(t.extAddCustom) }
    if (invalid) Text(t.extCustomInvalid, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    SettingsGroup(footnote = t.extOfferOnErrorHint, rows = listOf({
        GlassToggleRow(t.extOfferOnError, offer, { v ->
            offer = v
            launcher.setOfferOnPlaybackError(v)
        })
    }))
}
