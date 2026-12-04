package com.c0replayer.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.c0replayer.core.model.ContentResolver

/** Löst Platzhalter-URLs (`c0re://source/…`) zur Laufzeit auf (wie [com.c0replayer.desktop.ui.RemoteImage]). */
@Composable
fun rememberResolvedImage(url: String?, resolver: ContentResolver): State<String?> =
    produceState<String?>(null, url) {
        value = url?.takeIf { it.isNotBlank() }?.let { runCatching { resolver.resolveUrl(it) }.getOrNull() }
    }
