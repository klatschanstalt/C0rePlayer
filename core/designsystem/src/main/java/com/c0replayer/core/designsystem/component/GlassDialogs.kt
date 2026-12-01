package com.c0replayer.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape

private const val DIALOG_START_SCALE = 0.9f

/**
 * Dialog als Glas-Panel mit Scale+Fade-Auftritt (bei reduzierter Bewegung sofort sichtbar).
 * [confirm]/[dismiss] sind Button-Slots (z. B. [GlassButton]); [content] ergänzt optionalen Inhalt unter dem Text.
 */
@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    title: String,
    confirm: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    dismiss: (@Composable () -> Unit)? = null,
    secure: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val motion = C0reTheme.motion
    var shown by remember { mutableStateOf(motion.reducedMotion) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(if (shown) 1f else 0f, motion.spatial(), label = "c0reDialogProgress")
    val shape: Shape = SmoothCornerShape(C0reTheme.radii.l + C0reTheme.spacing.xs)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit,
        ),
    ) {
        GlassSurface(
            state = null,
            shape = shape,
            thickness = GlassThickness.Thick,
            modifier = modifier
                .padding(C0reTheme.spacing.xl)
                .widthIn(max = 360.dp)
                .graphicsLayer {
                    val scale = DIALOG_START_SCALE + (1f - DIALOG_START_SCALE) * progress
                    scaleX = scale
                    scaleY = scale
                    alpha = progress.coerceIn(0f, 1f)
                },
        ) {
            Column(
                modifier = Modifier.padding(C0reTheme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
            ) {
                Text(text = title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                if (text != null) {
                    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                content?.invoke(this)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dismiss?.invoke()
                    confirm()
                }
            }
        }
    }
}

private val SheetShape: Shape = SmoothCornerShape(
    topStart = 28.dp,
    topEnd = 28.dp,
    bottomEnd = 0.dp,
    bottomStart = 0.dp,
)

/** Sichtbarer Rahmen eines Glas-Bottom-Sheets (Rundung, Glas, Drag-Handle, Titel); ohne Fenster nutzbar. */
@Composable
fun GlassSheetFrame(
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassSurface(state = null, shape = SheetShape, thickness = GlassThickness.Thick, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(bottom = C0reTheme.spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .padding(vertical = C0reTheme.spacing.m)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
            )
            if (title != null) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.xl, vertical = C0reTheme.spacing.s),
                ) { title() }
            }
            content()
        }
    }
}

/**
 * Bottom-Sheet auf Basis von [ModalBottomSheet]: transparenter Container, [GlassSheetFrame] als Inhalt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
    title: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = null,
        shape = SheetShape,
    ) {
        GlassSheetFrame(title = title, content = content)
    }
}

/** Snackbar-Host, der Meldungen als [GlassToast] zeigt. */
@Composable
fun GlassSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        GlassToast(
            message = data.visuals.message,
            actionLabel = data.visuals.actionLabel,
            onAction = { data.performAction() },
        )
    }
}

/** Kurze Meldung als Glas-Pille mit optionaler Aktion; wird Screenreadern angesagt. */
@Composable
fun GlassToast(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null,
) {
    GlassSurface(
        state = null,
        shape = SmoothCornerShape(C0reTheme.radii.l),
        thickness = GlassThickness.Thick,
        modifier = modifier
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onAction)
                        .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xs),
                )
            }
        }
    }
}
