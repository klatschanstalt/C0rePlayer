package com.c0replayer.mobile.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.feature.home.R as HomeR
import com.c0replayer.feature.livetv.R as LiveTvR
import com.c0replayer.feature.search.R as SearchR
import com.c0replayer.feature.settings.R as SettingsR
import com.c0replayer.feature.vod.R as VodR
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object LiveTvRoute
@Serializable data object VodRoute
/** [query] belegt die Suche vor (Deep Link); `null` = leere Suche. */
@Serializable data class SearchRoute(val query: String? = null)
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

/** Hauptziele der adaptiven Navigation. Die Beschriftungen liegen als String-Ressourcen im jeweiligen Feature-Modul. */
enum class TopLevelDestination(@StringRes val labelRes: Int, val icon: ImageVector, val route: Any) {
    HOME(HomeR.string.home_nav_label, C0reIcons.Home, HomeRoute),
    LIVE(LiveTvR.string.livetv_nav_label, C0reIcons.LiveTv, LiveTvRoute),
    VOD(VodR.string.vod_nav_label, C0reIcons.Movie, VodRoute),
    SEARCH(SearchR.string.search_nav_label, C0reIcons.Search, SearchRoute()),
    SETTINGS(SettingsR.string.settings_nav_label, C0reIcons.Settings, SettingsRoute),
}
