package com.c0replayer.mobile.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.c0replayer.core.player.pip.PictureInPictureState
import com.c0replayer.feature.playerui.MiniPlayerHost
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reTransitions
import com.c0replayer.mobile.onboarding.OnboardingRoute
import com.c0replayer.mobile.onboarding.OnboardingState
import com.c0replayer.mobile.onboarding.OnboardingViewModel
import com.c0replayer.feature.home.HomeRoute as HomeScreenRoute
import com.c0replayer.feature.playerui.multiview.MultiViewRoute as MultiViewScreen
import com.c0replayer.feature.playerui.PlayerArgs
import com.c0replayer.feature.playerui.PlayerScreenRoute
import com.c0replayer.feature.search.SearchRoute as SearchScreen
import com.c0replayer.feature.settings.SettingsRoute as SettingsScreen
import com.c0replayer.feature.settings.update.UpdatePrompt
import com.c0replayer.feature.vod.DownloadsRoute as DownloadsScreen
import com.c0replayer.feature.vod.VodBrowserRoute
import com.c0replayer.feature.vod.VodDetailRoute as VodDetailScreen
import com.c0replayer.feature.livetv.LiveTvRoute as LiveTvScreenRoute
import com.c0replayer.feature.livetv.LiveTvTab
import com.c0replayer.feature.livetv.editor.CategoryEditorRoute as CategoryEditorScreen

/**
 * Adaptive App-Shell im Glas-Stil ([C0reShell]): Bottom-Bar auf Phones, linke Rail auf Tablets, Foldables (offen),
 * im Querformat und immer auf Android TV ([rememberNavLayout]). Vollbild-Ziele (Player, Detail, Editor) blenden die
 * Navigation aus. Beim ersten Start ohne Quellen erscheint darüber das Onboarding.
 */
/** Reicht den PiP-Zustand (Singleton) an die Shell durch, damit im PiP-Fenster nur das Video sichtbar ist. */
@HiltViewModel
class ShellViewModel @Inject constructor(pip: PictureInPictureState) : ViewModel() {
    val inPictureInPicture: StateFlow<Boolean> = pip.inPictureInPicture
}

@Composable
fun C0reApp(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val selected = TopLevelDestination.entries.firstOrNull { top -> destination?.hierarchy?.any { it.hasRoute(top.route::class) } == true }
    // Vor dem ersten Frame (destination == null) ist das Startziel ein Hauptziel – Navigation sofort zeigen.
    val showNavigation = destination == null || selected != null

    val onboardingViewModel: OnboardingViewModel = hiltViewModel()
    val onboarding by onboardingViewModel.state.collectAsStateWithLifecycle()
    val showOnboarding = onboarding == OnboardingState.Show
    val tv = isTelevision()
    val shellViewModel: ShellViewModel = hiltViewModel()
    val inPip by shellViewModel.inPictureInPicture.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        C0reShell(
            layout = rememberNavLayout(),
            destinations = TopLevelDestination.entries,
            selected = selected ?: TopLevelDestination.HOME.takeIf { destination == null },
            onSelect = { navController.navigateTopLevel(it) },
            navigationVisible = showNavigation && !inPip,
            overlay = { modifier ->
                MiniPlayerHost(
                    onExpand = { t ->
                        navController.navigate(
                            PlayerRoute(
                                channelId = t.channelId ?: 0,
                                vodId = t.vodId ?: 0,
                                episodeId = t.episodeId ?: 0,
                                programId = t.programId ?: 0,
                                progressKey = t.progressKey,
                            ),
                        )
                    },
                    modifier = modifier,
                )
            },
            requestInitialFocus = tv && !showOnboarding,
        ) { padding ->
            AppNavHost(navController, padding)
        }
        if (!showOnboarding && !inPip) UpdatePrompt()
        if (showOnboarding) {
            OnboardingRoute(
                onAddSource = {
                    onboardingViewModel.markSeen()
                    // Der Quellen-Editor ist Teil der Einstellungen (Dialog); dorthin führt „Quelle hinzufügen“.
                    navController.navigateTopLevel(TopLevelDestination.SETTINGS)
                },
                onSkip = onboardingViewModel::markSeen,
            )
        }
    }
}

fun NavHostController.navigateTopLevel(top: TopLevelDestination) {
    navigate(top.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Filme/Serien: gleiche Oberfläche, der feste Typ kommt aus dem Routen-Argument `kind` (SavedStateHandle). */
@Composable
private fun VodBrowser(navController: NavHostController) {
    VodBrowserRoute(
        onOpenDetail = { navController.navigate(VodDetailRoute(it)) },
        onOpenDownloads = { navController.navigate(DownloadsRoute) },
        onOpenSearch = { navController.navigate(SearchRoute()) },
        // List-Detail (breite Fenster): Wiedergabe direkt aus dem eingebetteten Detailbereich.
        onPlayMovie = { navController.navigate(PlayerRoute(vodId = it)) },
        onPlayEpisode = { navController.navigate(PlayerRoute(episodeId = it)) },
    )
}

@Composable
private fun AppNavHost(navController: NavHostController, padding: PaddingValues) {
    // Fläche der Glas-Navigation: Inhalt endet davor; die Insets darunter gelten als verbraucht, damit Scaffolds der
    // Feature-Module die Systemleiste nicht doppelt einrechnen.
    val motion = C0reTheme.motion
    // Einmaliger Wunsch der Startseite: Live-TV direkt im EPG-Tab öffnen.
    var pendingLiveTab by remember { mutableStateOf<LiveTvTab?>(null) }
    NavHost(
        navController,
        startDestination = HomeRoute,
        enterTransition = { C0reTransitions.enter(motion) },
        exitTransition = { C0reTransitions.exit(motion) },
        popEnterTransition = { C0reTransitions.popEnter(motion) },
        popExitTransition = { C0reTransitions.popExit(motion) },
        modifier = Modifier
            .padding(padding)
            .consumeWindowInsets(padding),
    ) {
        composable<HomeRoute> {
            HomeScreenRoute(
                onPlayChannel = { navController.navigate(PlayerRoute(channelId = it)) },
                onResume = { navController.navigate(PlayerRoute(progressKey = it.contentKey)) },
                onOpenVod = { navController.navigate(VodDetailRoute(it)) },
                onOpenSettings = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
                onOpenSearch = { navController.navigate(SearchRoute()) },
                onOpenGuide = {
                    pendingLiveTab = LiveTvTab.GUIDE
                    navController.navigateTopLevel(TopLevelDestination.LIVE)
                },
                onAddSource = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
            )
        }
        composable<LiveTvRoute> {
            LiveTvScreenRoute(
                onPlayChannel = { navController.navigate(PlayerRoute(channelId = it)) },
                onPlayCatchup = { channelId, programId -> navController.navigate(PlayerRoute(channelId = channelId, programId = programId)) },
                onOpenCategoryEditor = { navController.navigate(CategoryEditorRoute) },
                onOpenSearch = { navController.navigate(SearchRoute()) },
                requestedTab = pendingLiveTab,
                onRequestedTabHandled = { pendingLiveTab = null },
            )
        }
        composable<CategoryEditorRoute> { CategoryEditorScreen(onBack = navController::popBackStack) }
        composable<MoviesRoute> { VodBrowser(navController) }
        composable<SeriesRoute> { VodBrowser(navController) }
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
                onBack = { navController.popBackStack() },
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
