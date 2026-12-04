package com.c0replayer.core.designsystem.component

import androidx.compose.runtime.Composable

/** Desktop ist nie „Fernseher“-UI (Gegenstück zu TelevisionUi.kt auf Android). */
@Composable
internal fun isTelevisionUi(): Boolean = false
