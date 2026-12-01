package com.c0replayer.mobile.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.mobile.navigation.C0reShell
import com.c0replayer.mobile.navigation.NavLayout
import com.c0replayer.mobile.navigation.TopLevelDestination
import com.c0replayer.mobile.onboarding.OnboardingScreen

/*
 * App-Shell und Onboarding (Variante egal: Code liegt in src/debug und gilt für fossDebug und playDebug).
 * Rendern: scripts/render-previews.sh :app-mobile@fossDebug
 */

@Composable
private fun ShellSample(layout: NavLayout) {
    C0reShell(
        layout = layout,
        destinations = TopLevelDestination.entries,
        selected = TopLevelDestination.HOME,
        onSelect = {},
    ) { padding ->
        // Platzhalter statt echter Feature-Screens (diese brauchen Hilt-ViewModels); Features haben eigene Previews.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(C0reTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            Text("Placeholder", style = MaterialTheme.typography.headlineSmall)
            repeat(4) { SkeletonBox(Modifier.fillMaxWidth().height(96.dp), animated = false) }
        }
    }
}

@C0reThemePreviews
@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun ShellBottomBarPreview() = C0rePreviewTheme { ShellSample(NavLayout.BottomBar) }

@C0reDevicePreviews
@Composable
fun ShellRailPreview() = C0rePreviewTheme { ShellSample(NavLayout.Rail) }

@C0reDevicePreviews
@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun OnboardingPreview() = C0rePreviewTheme { OnboardingScreen(page = 0, onNext = {}, onAddSource = {}, onSkip = {}) }

@C0reThemePreviews
@Composable
fun OnboardingSourcesPagePreview() = C0rePreviewTheme { OnboardingScreen(page = 2, onNext = {}, onAddSource = {}, onSkip = {}) }
