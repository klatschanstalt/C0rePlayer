package com.c0replayer.core.designsystem.component

import androidx.compose.ui.window.DialogProperties

/** Desktop: kein FLAG_SECURE-Gegenstück; der Dialog nutzt die volle Glas-Breite wie unter Android. */
@Suppress("UNUSED_PARAMETER")
internal fun glassDialogProperties(secure: Boolean): DialogProperties = DialogProperties(usePlatformDefaultWidth = false)
