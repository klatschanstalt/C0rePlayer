package com.c0replayer.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** Android-spezifische Geräteklasse (Fernseher); der Desktop-Zwilling liefert `false`. */
@Composable
internal fun isTelevisionUi(): Boolean =
    (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
