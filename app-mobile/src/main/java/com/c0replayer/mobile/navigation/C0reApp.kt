package com.c0replayer.mobile.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.c0replayer.feature.home.HomeRoute as HomeScreenRoute
import com.c0replayer.feature.playerui.multiview.MultiViewRoute as MultiViewScreen
import com.c0replayer.feature.playerui.PlayerArgs
import com.c0replayer.feature.playerui.PlayerScreenRoute
import com.c0replayer.feature.search.SearchRoute as SearchScreen
import com.c0replayer.feature.settings.SettingsRoute as SettingsScreen
import com.c0replayer.feature.vod.DownloadsRoute as DownloadsScreen
import com.c0replayer.feature.vod.VodBrowserRoute
import com.c0replayer.feature.vod.VodDetailRoute as VodDetailScreen
import com.c0replayer.feature.livetv.LiveTvRoute as LiveTvScreenRoute
import com.c0replayer.feature.livetv.editor.CategoryEditorRoute as CategoryEditorScreen

/**
 * Adaptive App-Shell: [NavigationSuiteScaffold] wählt automatisch BottomBar (Phone, Hochformat)
 * oder NavigationRail (Tablet, Querformat, Split-Screen breit). Im Vollbild-Player wird die Navigation ausgeblendet.
 */
@Composable
fun C0reApp(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showNavigation = TopLevelDestination.entries.any { top -> destination?.hierarchy?.any { it.hasRoute(top.route::class) } == true }

    if (!showNavigation && destination != null) {
        AppNavHost(navController)
        return
    }
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { top ->
                val selected = destination?.hierarchy?.any { it.hasRoute(top.route::class) } == true
                item(
                    selected = selected,
                    onClick = { navController.navigateTopLevel(top) },
                    // Die sichtbare Beschriftung benennt das Ziel bereits – das Icon ist rein dekorativ.
                    icon = { Icon(top.icon, contentDescription = null) },
                    label = { Text(stringResource(top.labelRes)) },
                )
            }
        },
    ) {
        AppNavHost(navController)
    }
}

fun NavHostController.navigateTopLevel(top: TopLevelDestination) {
    navigate(top.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    NavHost(navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            HomeScreenRoute(
                onPlayChannel = { navController.navigate(PlayerRoute(channelId = it)) },
                onResume = { navController.navigate(PlayerRoute(progressKey = it.contentKey)) },
                onOpenVod = { navController.navigate(VodDetailRoute(it)) },
                onOpenSettings = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
            )
        }
        composable<LiveTvRoute> {
            LiveTvScreenRoute(
                onPlayChannel = { navController.navigate(PlayerRoute(channelId = it)) },
                onPlayCatchup = { channelId, programId -> navController.navigate(PlayerRoute(channelId = channelId, programId = programId)) },
                onOpenCategoryEditor = { navController.navigate(CategoryEditorRoute) },
            )
        }
        composable<CategoryEditorRoute> { CategoryEditorScreen(onBack = navController::popBackStack) }
        composable<VodRoute> {
            VodBrowserRoute(
                onOpenDetail = { navController.navigate(VodDetailRoute(it)) },
                onOpenDownloads = { navController.navigate(DownloadsRoute) },
            )
        }
        composable<VodDetailRoute> { entry ->
            val route = entry.toRoute<VodDetailRoute>()
            VodDetailScreen(
                vodId = route.vodId,
                onBack = navController::popBackStack,
                onPlayMovie = { navController.navigate(PlayerRoute(vodId = it)) },
                onPlayEpisode = { navController.navigate(PlayerRoute(episodeId = it)) },
            )
        }
        composable<DownloadsRoute> {
            DownloadsScreen(
                onBack = navController::popBackStack,
                onPlay = { navController.navigate(PlayerRoute(progressKey = it)) },
            )
        }
        composable<SearchRoute> {
            SearchScreen(
                onPlayChannel = { navController.navigate(PlayerRoute(channelId = it)) },
                onPlayCatchup = { channelId, programId -> navController.navigate(PlayerRoute(channelId = channelId, programId = programId)) },
                onOpenVod = { navController.navigate(VodDetailRoute(it)) },
            )
        }
        composable<SettingsRoute> {
            val context = LocalContext.current
            val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
            SettingsScreen(
                onOpenCategoryEditor = { navController.navigate(CategoryEditorRoute) },
                onOpenDownloads = { navController.navigate(DownloadsRoute) },
                appVersion = version,
            )
        }
        composable<PlayerRoute> { entry ->
            val route = entry.toRoute<PlayerRoute>()
            PlayerScreenRoute(
                args = PlayerArgs(route.channelId, route.vodId, route.episodeId, route.programId, route.progressKey),
                onBack = navController::popBackStack,
                onOpenMultiView = { navController.navigate(MultiViewRoute) },
            )
        }
        composable<MultiViewRoute> { MultiViewScreen(onBack = navController::popBackStack) }
    }
}
