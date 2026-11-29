package com.c0replayer.mobile.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.c0replayer.feature.home.HomeRoute as HomeScreenRoute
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
                    icon = { Icon(top.icon, contentDescription = top.label) },
                    label = { Text(top.label) },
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
        composable<VodRoute> { Placeholder("Filme & Serien") }
        composable<VodDetailRoute> { Placeholder("Details") }
        composable<SearchRoute> { Placeholder("Suche") }
        composable<SettingsRoute> { Placeholder("Einstellungen") }
        composable<PlayerRoute> { Placeholder("Player") }
    }
}

@Composable
private fun Placeholder(title: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}
