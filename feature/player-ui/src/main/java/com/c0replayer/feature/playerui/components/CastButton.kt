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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.google.android.gms.cast.framework.CastContext

/**
 * Cast-Button als Compose-Icon. Statt `MediaRouteButton` (benötigt eine AppCompat-/`FragmentActivity`) wird
 * die Geräteauswahl direkt über [MediaRouter] in einem Compose-Dialog angeboten.
 */
@Composable
fun CastButton(isCasting: Boolean, modifier: Modifier = Modifier, tint: Color = OnVideoColors.Content) {
    var showDialog by remember { mutableStateOf(false) }
    IconButton(onClick = { showDialog = true }, modifier = modifier) {
        Icon(
            imageVector = if (isCasting) Icons.Filled.CastConnected else Icons.Filled.Cast,
            contentDescription = stringResource(if (isCasting) R.string.playerui_cast_manage else R.string.playerui_cast_to_device),
            tint = tint,
        )
    }
    if (showDialog) CastRouteDialog(isCasting = isCasting, onDismiss = { showDialog = false })
}

@Composable
private fun CastRouteDialog(isCasting: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val castContext = remember { runCatching { CastContext.getSharedInstance(context) }.getOrNull() }
    val selector: MediaRouteSelector? = remember(castContext) { castContext?.mergedSelector }
    val router = remember { MediaRouter.getInstance(context.applicationContext) }
    val routes = remember { mutableStateListOf<MediaRouter.RouteInfo>() }

    DisposableEffect(router, selector) {
        if (selector == null) return@DisposableEffect onDispose { }
        fun refresh() {
            routes.clear()
            routes += router.routes.filter { it.isEnabled && !it.isDefault && it.matchesSelector(selector) }
        }
        val callback = object : MediaRouter.Callback() {
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        }
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refresh()
        onDispose { router.removeCallback(callback) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Cast, contentDescription = null) },
        title = { Text(stringResource(if (isCasting) R.string.playerui_cast_session else R.string.playerui_cast_to_device)) },
        text = {
            when {
                selector == null -> Text(stringResource(R.string.playerui_cast_unavailable))
                isCasting -> Text(stringResource(R.string.playerui_cast_connected_to, router.selectedRoute.name))
                routes.isEmpty() -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.playerui_cast_searching))
                }
                else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(routes, key = { it.id }) { route ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    route.select()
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
                    castContext?.sessionManager?.endCurrentSession(true)
                    onDismiss()
                }) { Text(stringResource(R.string.playerui_cast_disconnect)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.playerui_close)) } },
    )
}
