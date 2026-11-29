package com.c0replayer.mobile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.feature.livetv.reminder.ReminderWorker
import com.c0replayer.mobile.navigation.C0reApp
import com.c0replayer.mobile.navigation.PlayerRoute
import com.c0replayer.mobile.ui.C0reTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var preferences: UserPreferencesRepository

    /** Sender-ID aus einer Erinnerungs-Benachrichtigung, die beim nächsten Frame geöffnet wird. */
    private var pendingChannelId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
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
            C0reTheme(prefs.themeMode, prefs.dynamicColor) {
                C0reApp(navController)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ReminderWorker.ACTION_PLAY_CHANNEL) {
            intent.getLongExtra(ReminderWorker.EXTRA_CHANNEL_ID, 0).takeIf { it > 0 }?.let { pendingChannelId = it }
        }
    }
}
