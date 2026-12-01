package com.c0replayer.feature.playerui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.c0replayer.feature.playerui.R
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.c0replayer.core.player.cast.CastController
import com.c0replayer.core.player.cast.CastRoute
import com.c0replayer.core.player.cast.NoOpCastController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.compositionLocalOf

/** Cast-Schnittstelle für [CastButton]; Standard ohne Cast (Tests, Variante `foss`). */
val LocalCastController = compositionLocalOf<CastController> { NoOpCastController }

/**
 * Cast-Button als Compose-Icon. Nutzt ausschließlich die anbieterneutrale [CastController]-Schnittstelle
 * (Geräteliste, Auswahl, Trennen) und blendet sich aus, solange Cast nicht verfügbar ist.
 */
@Composable
fun CastButton(
    isCasting: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = OnVideoColors.Content,
    controller: CastController = LocalCastController.current,
) {
    val available by controller.isAvailable.collectAsStateWithLifecycle()
    if (!available) return
    var showDialog by remember { mutableStateOf(false) }
    IconButton(onClick = { showDialog = true }, modifier = modifier) {
        Icon(
            imageVector = if (isCasting) Icons.Filled.CastConnected else Icons.Filled.Cast,
            contentDescription = stringResource(if (isCasting) R.string.playerui_cast_manage else R.string.playerui_cast_to_device),
            tint = tint,
        )
    }
    if (showDialog) CastRouteDialog(controller = controller, isCasting = isCasting, onDismiss = { showDialog = false })
}

@Composable
private fun CastRouteDialog(controller: CastController, isCasting: Boolean, onDismiss: () -> Unit) {
    val routes: List<CastRoute> by controller.routes.collectAsStateWithLifecycle()

    DisposableEffect(controller) {
        controller.startDiscovery()
        onDispose { controller.stopDiscovery() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Cast, contentDescription = null) },
        title = { Text(stringResource(if (isCasting) R.string.playerui_cast_session else R.string.playerui_cast_to_device)) },
        text = {
            when {
                isCasting -> Text(stringResource(R.string.playerui_cast_connected_to, controller.connectedRouteName().orEmpty()))
                routes.isEmpty() -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.playerui_cast_searching))
                }
                else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(routes, key = { it.id }, contentType = { "CastButton-routes" }) { route ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.selectRoute(route.id)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Filled.Tv, contentDescription = null)
                            Column {
                                Text(route.name, style = MaterialTheme.typography.bodyLarge)
                                route.description?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isCasting) {
                TextButton(onClick = {
                    controller.stopCasting()
                    onDismiss()
                }) { Text(stringResource(R.string.playerui_cast_disconnect)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.playerui_close)) } },
    )
}
