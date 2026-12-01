package com.c0replayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.data.sync.SyncFailureKind
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.data.sync.SyncWarning

/** Lokalisierter Text zu einer typisierten Sync-Fehlerart (Texte in `:core:data` strings.xml, DE + EN). */
@Composable
internal fun syncFailureText(kind: SyncFailureKind, detail: String?): String =
    if (kind.usesDetail) stringResource(kind.messageRes(), detail.orEmpty()) else stringResource(kind.messageRes())

@Composable
internal fun syncFailureText(failed: SyncStatus.Failed): String = syncFailureText(failed.kind, failed.detail)

/** Lokalisierter Text zu einer typisierten Sync-Warnung. */
@Composable
internal fun syncWarningText(warning: SyncWarning): String {
    val area = warning.areaRes()?.let { stringResource(it) }
    val failure = warning.failure?.let { syncFailureText(it, warning.detail) }
    val args = warning.formatArgs(area, failure)
    val quantity = warning.pluralQuantity()
    return if (quantity != null) pluralStringResource(warning.messageRes(), quantity, *args) else stringResource(warning.messageRes(), *args)
}
