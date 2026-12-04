package com.c0replayer.feature.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.icons.C0reIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Asset mit den Hinweisen zu Drittkomponenten (gepflegte Datei, kein Plugin, keine zusätzliche Abhängigkeit). */
internal const val LICENSES_ASSET = "open-source-licenses.txt"

/** Klickzeile „Open-Source-Lizenzen“; öffnet einen Dialog mit dem Asset-Text. */
@Composable
internal fun OpenSourceLicensesRow() {
    var show by remember { mutableStateOf(false) }
    ClickRow(
        title = stringResource(R.string.settings_licenses),
        subtitle = stringResource(R.string.settings_licenses_summary),
        icon = C0reIcons.Info,
        onClick = { show = true },
    )
    if (show) OpenSourceLicensesDialog { show = false }
}

@Composable
private fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var body by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        body = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(LICENSES_ASSET).use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
        } ?: ""
    }
    val unavailable = stringResource(R.string.settings_licenses_unavailable)
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_licenses),
        confirm = { DialogConfirmButton(stringResource(R.string.settings_licenses_close), onDismiss) },
    ) {
        Text(
            text = body?.ifEmpty { unavailable } ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
        )
    }
}
