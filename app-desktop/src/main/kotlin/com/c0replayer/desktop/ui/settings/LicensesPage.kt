package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Dokumente der Lizenzanzeige: Anzeigename und Ressourcenpfad (kopiert aus dem Repo-Root, siehe app-desktop/build.gradle.kts). */
internal val LICENSE_DOCUMENTS: List<Pair<String, String>> = listOf(
    "Third-party notices" to "THIRD-PARTY-NOTICES.md",
    "C0rePlayer (MIT)" to "LICENSE",
    "GPL-2.0-or-later" to "licenses/GPL-2.0-or-later.txt",
    "GPL-3.0" to "licenses/GPL-3.0.txt",
    "LGPL-2.1" to "licenses/LGPL-2.1.txt",
    "LGPL-3.0" to "licenses/LGPL-3.0.txt",
    "Apache-2.0" to "licenses/Apache-2.0.txt",
)

/** Liest ein Lizenzdokument aus den Jar-Ressourcen (`/legal/<name>`); null, wenn es nicht enthalten ist. */
internal fun readLegalResource(name: String): String? =
    object {}.javaClass.getResourceAsStream("/legal/$name")?.use { it.readBytes().toString(Charsets.UTF_8) }

/** Einstellungen -> Über -> Open-Source-Lizenzen: Hinweise zu Drittkomponenten und Lizenztexte. */
@Composable
internal fun LicensesPage(e: SettingsEnv, onBack: () -> Unit) {
    val t = e.texts
    var open by remember { mutableStateOf<String?>(null) }
    GlassButton(onClick = onBack, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Back) { Text(t.licensesBack) }
    InfoText(t.licensesNote)
    SettingsGroup(rows = LICENSE_DOCUMENTS.map { (title, path) ->
        {
            Column(Modifier.fillMaxWidth()) {
                GlassNavRow(title, icon = C0reIcons.Info, onClick = { open = if (open == path) null else path })
                if (open == path) {
                    val body = remember(path) { readLegalResource(path) }
                    SelectionContainer {
                        Text(
                            body ?: t.licensesMissing,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(C0reTheme.spacing.l),
                        )
                    }
                }
            }
        }
    })
}
