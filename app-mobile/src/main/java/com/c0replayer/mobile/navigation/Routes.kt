package com.c0replayer.mobile.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object LiveTvRoute
@Serializable data object VodRoute
@Serializable data object SearchRoute
@Serializable data object SettingsRoute
@Serializable data object CategoryEditorRoute
@Serializable data class VodDetailRoute(val vodId: Long)

/** Vollbild-Player. Genau eines der Ziele ist gesetzt. */
@Serializable
data class PlayerRoute(
    val channelId: Long = 0,
    val vodId: Long = 0,
    val episodeId: Long = 0,
    val programId: Long = 0,
    val progressKey: String? = null,
)

@Serializable data object MultiViewRoute
@Serializable data object DownloadsRoute

enum class TopLevelDestination(val label: String, val icon: ImageVector, val route: Any) {
    HOME("Start", Icons.Filled.Home, HomeRoute),
    LIVE("Live-TV", Icons.Filled.LiveTv, LiveTvRoute),
    VOD("Filme & Serien", Icons.Filled.Movie, VodRoute),
    SEARCH("Suche", Icons.Filled.Search, SearchRoute),
    SETTINGS("Einstellungen", Icons.Filled.Settings, SettingsRoute),
}
