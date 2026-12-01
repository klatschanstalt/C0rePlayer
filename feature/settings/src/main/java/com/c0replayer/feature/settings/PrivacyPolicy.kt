package com.c0replayer.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.c0replayer.core.designsystem.icons.C0reIcons

/** Verbindliche Datenschutzerklaerung (einzige Definition der URL). */
internal object PrivacyPolicy {
    const val URL = "https://c0re.pw/privacy/"

    /** Oeffnet die URL im Browser; false, wenn keine App den Intent annimmt. */
    fun open(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, URL.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

/** Fokussierbare Klickzeile (Touch, D-Pad) zur Datenschutzerklaerung. */
@Composable
internal fun PrivacyPolicyRow() {
    val context = LocalContext.current
    ClickRow(
        title = stringResource(R.string.settings_privacy_policy),
        subtitle = stringResource(R.string.settings_privacy_policy_summary),
        icon = C0reIcons.Info,
        onClick = remember(context) { { PrivacyPolicy.open(context) } },
    )
}
