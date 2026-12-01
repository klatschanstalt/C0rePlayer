package com.c0replayer.feature.settings.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.feature.settings.DiagnosticsInfo
import com.c0replayer.feature.settings.SettingsActions
import com.c0replayer.feature.settings.SettingsContent
import com.c0replayer.feature.settings.SettingsSection
import com.c0replayer.feature.settings.SettingsUiState
import com.c0replayer.feature.settings.SourceDetailPage

private val noActions = object : SettingsActions {}

@Composable
private fun SettingsFixture(section: SettingsSection?) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            SettingsContent(
                state = SettingsUiState(preferences = UserPreferences()),
                diagnostics = DiagnosticsInfo(appVersion = "2.0.0", androidRelease = "15", sdkInt = 35, device = "Sample Device"),
                crashReport = null,
                selected = section,
                onSelect = {},
                actions = noActions,
                sdkInt = 35,
            )
        }
    }
}

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun SettingsOverviewDevicesPreview() = C0rePreviewTheme { SettingsFixture(section = null) }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun SettingsOverviewLocaleFontPreview() = C0rePreviewTheme { SettingsFixture(section = null) }

@C0reThemePreviews
@Composable
fun SettingsAppearancePreview() = C0rePreviewTheme { SettingsFixture(section = SettingsSection.APPEARANCE) }

@C0reThemePreviews
@Composable
fun SettingsSourceDetailPreview() = C0rePreviewTheme {
    val source = SourceConfig(id = 1, name = "Sample", type = SourceType.XTREAM, url = "https://example.invalid", username = "user")
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        SourceDetailPage(
            source = source,
            status = SyncStatus.Running(1, "Sample", SyncPhase.CHANNELS, 1200),
            actions = noActions,
            onBack = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
