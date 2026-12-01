package com.c0replayer.mobile

import com.c0replayer.mobile.link.channelShortcutId
import androidx.core.content.pm.ShortcutManagerCompat
import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Color as AndroidColor
import android.os.PowerManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import com.c0replayer.mobile.display.RefreshMode
import com.c0replayer.mobile.display.RefreshRatePolicy
import com.c0replayer.mobile.navigation.MultiViewRoute
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.player.cast.CastController
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.c0replayer.core.player.pip.PictureInPictureState
import kotlinx.coroutines.flow.first
import androidx.navigation.compose.rememberNavController
import com.c0replayer.core.common.crash.CrashReportStore
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.feature.livetv.reminder.ReminderWorker
import com.c0replayer.mobile.navigation.C0reApp
import com.c0replayer.mobile.network.LocalNetworkDialogs
import com.c0replayer.mobile.network.LocalNetworkPermissionController
import com.c0replayer.core.common.net.LocalNetworkPolicy
import com.c0replayer.mobile.link.DeepLink
import com.c0replayer.mobile.link.DeepLinkGate
import com.c0replayer.mobile.link.DeepLinks
import com.c0replayer.mobile.link.LauncherIntegration
import com.c0replayer.mobile.navigation.PlayerRoute
import com.c0replayer.mobile.navigation.TopLevelDestination
import com.c0replayer.mobile.navigation.SearchRoute
import com.c0replayer.mobile.navigation.VodDetailRoute
import com.c0replayer.mobile.navigation.navigateTopLevel
import com.c0replayer.mobile.ui.CrashReportDialog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject lateinit var pipState: PictureInPictureState
    @Inject lateinit var playerManager: C0rePlayerManager
    @Inject lateinit var castController: CastController
    @Inject lateinit var crashReports: CrashReportStore
    @Inject lateinit var deepLinkGate: DeepLinkGate
    @Inject lateinit var launcherIntegration: LauncherIntegration
    @Inject lateinit var localNetwork: LocalNetworkPermissionController

    /** Bericht vom letzten Lauf (Absturz oder abgefangener Wiedergabefehler), einmalig beim Start gelesen. */
    private var pendingCrashReport by mutableStateOf<String?>(null)

    private lateinit var pipController: PipController

    /** Sender-ID aus einer Erinnerungs-Benachrichtigung, die beim nächsten Frame geöffnet wird. */
    private var pendingChannelId by mutableStateOf<Long?>(null)

    /** Geparster Deep Link (`c0replayer://…`), der nach der Zugriffsprüfung geöffnet wird. */
    private var pendingDeepLink by mutableStateOf<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Vor super.onCreate: wechselt von Theme.C0re.Starting auf das App-Theme (Splash auch auf API 29/30).
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Android 17: Local-Network-Berechtigung (auf API < 37 nie angefragt). Launcher vor STARTED registrieren.
        val localNetworkLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { localNetwork.onPermissionResult(it) }
        localNetwork.attach { localNetworkLauncher.launch(LocalNetworkPolicy.PERMISSION) }
        enableEdgeToEdge()
        handleIntent(intent)
        // Nur beim echten Start; nach Prozess-/Konfigurationswiederherstellung nicht erneut navigieren.
        if (savedInstanceState == null) handleDeepLink(intent)
        launcherIntegration.start(lifecycleScope)
        if (savedInstanceState == null) pendingCrashReport = crashReports.read()
        pipController = PipController(this, pipState, playerManager) { preferences.playerSettings.first().autoEnterPip }
        pipController.start(lifecycleScope)
        setContent {
            val prefs by preferences.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val navController = rememberNavController()
            val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && prefs.remindersEnabled) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            LaunchedEffect(pendingChannelId) {
                pendingChannelId?.let {
                    navController.navigate(PlayerRoute(channelId = it))
                    pendingChannelId = null
                }
            }
            LaunchedEffect(pendingDeepLink) {
                val link = pendingDeepLink ?: return@LaunchedEffect
                pendingDeepLink = null
                when (val target = deepLinkGate.resolve(link)) {
                    is DeepLink.Channel -> navController.navigate(PlayerRoute(channelId = target.id))
                    is DeepLink.Vod -> navController.navigate(VodDetailRoute(target.id))
                    is DeepLink.Search -> navController.navigate(SearchRoute(query = target.query))
                    DeepLink.LiveTv -> navController.navigateTopLevel(TopLevelDestination.LIVE)
                    null -> Unit
                }
            }
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Statusleisten-/Navigationsleisten-Icons folgen dem effektiven App-Theme (System oder erzwungen).
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                )
                onDispose { }
            }
            val backStack by navController.currentBackStackEntryAsState()
            val playbackActive = backStack?.destination?.let { it.hasRoute(PlayerRoute::class) || it.hasRoute(MultiViewRoute::class) } == true
            HighRefreshRateEffect(playbackActive)
            C0reTheme(
                themeMode = prefs.themeMode.toC0reThemeMode(),
                dynamicColor = prefs.dynamicColor,
                oledBlack = prefs.oledBlack,
                glassEnabled = prefs.glassEffects,
            ) {
                C0reApp(navController)
                LocalNetworkDialogs(localNetwork)
                pendingCrashReport?.let { report ->
                    CrashReportDialog(report) {
                        crashReports.clear()
                        pendingCrashReport = null
                    }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pipController.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipState.setInPictureInPicture(isInPictureInPictureMode)
        // PiP-Fenster wurde geschlossen (nicht zurück in die App) → Wiedergabe beenden.
        if (!isInPictureInPictureMode && !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
            playerManager.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        localNetwork.refresh()
    }

    override fun onDestroy() {
        localNetwork.detach()
        pipController.release()
        if (isFinishing && !isChangingConfigurations) {
            castController.release()
            playerManager.release()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        handleDeepLink(intent)
    }

    /** Unbekannte oder ungültige Links werden still ignoriert. */
    private fun handleDeepLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        DeepLinks.parse(intent.dataString)?.let { link ->
            pendingDeepLink = link
            // Nutzung melden, damit der Launcher häufig genutzte Sender-Shortcuts bevorzugt vorschlägt.
            if (link is DeepLink.Channel) runCatching { ShortcutManagerCompat.reportShortcutUsed(this, channelShortcutId(link.id)) }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ReminderWorker.ACTION_PLAY_CHANNEL) {
            intent.getLongExtra(ReminderWorker.EXTRA_CHANNEL_ID, 0).takeIf { it > 0 }?.let { pendingChannelId = it }
        }
    }
}

/**
 * Fordert außerhalb der Wiedergabe die höchste Bildrate bei unveränderter Auflösung an (flüssigere Oberfläche).
 * Im Player gilt dessen eigene Bildratenanpassung (DisplayModeMatcher); der Energiesparmodus erhöht nichts.
 */
@Composable
private fun HighRefreshRateEffect(playbackActive: Boolean) {
    val view = LocalView.current
    var resumes by remember { mutableIntStateOf(0) }
    // Nach Rückkehr in die App erneut prüfen (Energiesparmodus kann sich geändert haben).
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    LaunchedEffect(playbackActive, resumes) {
        // Der Player gibt seinen Modus beim Verlassen erst nach der Ausblend-Animation frei.
        if (!playbackActive) delay(PLAYER_RELEASE_DELAY_MS)
        val window = (view.context as? android.app.Activity)?.window
        val display = view.display
        if (window == null || display == null) return@LaunchedEffect
        val powerSave = view.context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        val mode = display.mode
        val target = RefreshRatePolicy.pickHighest(
            modes = display.supportedModes.map { RefreshMode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) },
            current = RefreshMode(mode.modeId, mode.physicalWidth, mode.physicalHeight, mode.refreshRate),
            powerSave = powerSave,
            playbackActive = playbackActive,
        )
        if (target != null && window.attributes.preferredDisplayModeId != target) {
            window.attributes = window.attributes.apply { preferredDisplayModeId = target }
        }
    }
}

private const val PLAYER_RELEASE_DELAY_MS = 800L

/** Gespeicherte Präferenz (Schlüssel/Werte unverändert) → Designsystem-Modus. */
private fun ThemeMode.toC0reThemeMode(): C0reThemeMode = when (this) {
    ThemeMode.SYSTEM -> C0reThemeMode.SYSTEM
    ThemeMode.LIGHT -> C0reThemeMode.LIGHT
    ThemeMode.DARK -> C0reThemeMode.DARK
}
