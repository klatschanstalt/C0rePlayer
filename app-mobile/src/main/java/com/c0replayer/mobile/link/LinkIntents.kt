package com.c0replayer.mobile.link

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import com.c0replayer.mobile.MainActivity

/** Expliziter VIEW-Intent auf die App für einen Deep Link (Shortcuts, Widget). */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
fun deepLinkIntent(context: Context, uri: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = uri.toUri()
    }
