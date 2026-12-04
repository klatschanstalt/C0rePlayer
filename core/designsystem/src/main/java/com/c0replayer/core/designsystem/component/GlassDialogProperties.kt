package com.c0replayer.core.designsystem.component

import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

/** Android: sensible Dialoge (PIN, Zugangsdaten) blockieren Screenshots über FLAG_SECURE. */
internal fun glassDialogProperties(secure: Boolean): DialogProperties = DialogProperties(
    usePlatformDefaultWidth = false,
    securePolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit,
)
