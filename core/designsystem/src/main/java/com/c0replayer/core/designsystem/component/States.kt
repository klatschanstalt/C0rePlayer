package com.c0replayer.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.R
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Maximale Textbreite für Zustands-Hinweise (Lesbarkeit auf Tablets/TV). */
private val StateMaxWidth = 420.dp

/** Leerer Zustand: Icon im Glas-Kreis, Titel, Erklärung, optionale Aktion (z. B. „Quelle hinzufügen“). */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    StateLayout(
        icon = icon,
        iconTint = MaterialTheme.colorScheme.primary,
        title = title,
        message = message,
        modifier = modifier,
    ) {
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Fehlerzustand mit „Erneut versuchen“; Texte überschreibbar, Standardtexte lokalisiert. */
@Composable
fun ErrorState(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.c0re_error_title),
    retryLabel: String = stringResource(R.string.c0re_retry),
    icon: ImageVector = Icons.Outlined.ErrorOutline,
) {
    StateLayout(
        icon = icon,
        iconTint = MaterialTheme.colorScheme.error,
        title = title,
        message = message,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (onRetry != null) {
            FilledTonalButton(onClick = onRetry) { Text(retryLabel) }
        }
    }
}

/**
 * Ladeanzeige. Mit [progress] determiniert, sonst unbestimmt. [label] erscheint unter dem Indikator
 * und wird Screenreadern angesagt.
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    label: String? = stringResource(R.string.c0re_loading),
    progress: (() -> Float)? = null,
) {
    Column(
        modifier = modifier
            .padding(C0reTheme.spacing.xl)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        if (progress != null) {
            CircularProgressIndicator(progress = progress, color = MaterialTheme.colorScheme.primary)
        } else {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        if (label != null) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StateLayout(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    modifier: Modifier,
    action: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .widthIn(max = StateMaxWidth)
            .padding(C0reTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        GlassSurface(
            state = null,
            shape = CircleShape,
            thickness = GlassThickness.Thin,
            modifier = Modifier.size(88.dp),
        ) {
            Box(Modifier.align(Alignment.Center)) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(40.dp))
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.padding(top = C0reTheme.spacing.s)) { action() }
    }
}
