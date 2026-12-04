package com.c0replayer.feature.playerui.external

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.c0replayer.core.common.url.ExternalPlaybackUrls
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.feature.playerui.R

/** Schemata, die Android-Apps per ACTION_VIEW verstehen (kein `file`: FileUriExposedException). */
private val ANDROID_SCHEMES = setOf("http", "https", "rtsp", "rtmp", "udp", "rtp")

/**
 * Öffnet [url] in einer anderen App über den System-Chooser (ACTION_VIEW, `video/…` bzw. [mimeHint]); die eigene
 * App wird ausgeschlossen. Ruft nur nach Einwilligung auf (siehe [ExternalPlayerConsentDialog]). Die URL wird nie
 * geloggt. Rückgabe `false`, wenn die URL unzulässig ist oder keine App den Intent annimmt.
 */
fun openInExternalPlayer(context: Context, url: String, mimeHint: String? = null): Boolean {
    if (!ExternalPlaybackUrls.isLaunchable(url) || ExternalPlaybackUrls.scheme(url) !in ANDROID_SCHEMES) return false
    val mime = mimeHint?.takeIf { it.startsWith("video/") || it.startsWith("application/") } ?: "video/*"
    val view = Intent(Intent.ACTION_VIEW).setDataAndType(url.toUri(), mime)
    val own = ownViewHandlers(context, view)
    val chooser = Intent.createChooser(view, context.getString(R.string.playerui_external_chooser)).apply {
        if (own.isNotEmpty()) putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, own.toTypedArray())
        if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(chooser)
        true
    } catch (_: android.content.ActivityNotFoundException) {
        false
    }
}

private fun ownViewHandlers(context: Context, view: Intent): List<ComponentName> =
    context.packageManager.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY)
        .mapNotNull { it.activityInfo }
        .filter { it.packageName == context.packageName }
        .map { ComponentName(it.packageName, it.name) }

/** Einwilligungsdialog vor [openInExternalPlayer]; zeigt die Zugangsdaten-Warnung, nie die URL selbst. */
@Composable
fun ExternalPlayerConsentDialog(url: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.playerui_external_title),
        text = stringResource(R.string.playerui_external_text),
        confirm = { GlassButton(onClick = onConfirm) { Text(stringResource(R.string.playerui_external_confirm)) } },
        dismiss = {
            GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.playerui_external_cancel)) }
        },
    ) {
        if (ExternalPlaybackUrls.containsCredentials(url)) {
            Text(
                stringResource(R.string.playerui_external_credentials),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
