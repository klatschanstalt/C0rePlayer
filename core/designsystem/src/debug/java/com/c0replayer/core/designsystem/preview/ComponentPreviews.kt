package com.c0replayer.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.ChannelTile
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassNavBar
import com.c0replayer.core.designsystem.component.GlassNavItem
import com.c0replayer.core.designsystem.component.GlassNavRail
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

// Deterministische Beispieldaten ohne echte Sender, Logos oder URLs (BYOC, CLAUDE.md §1).
private val navItems = listOf(
    GlassNavItem(label = "Home", icon = C0reIcons.Home),
    GlassNavItem(label = "Live TV", icon = C0reIcons.LiveTv),
    GlassNavItem(label = "Movies", icon = C0reIcons.Movie),
    GlassNavItem(label = "Search", icon = C0reIcons.Search),
    GlassNavItem(label = "Settings", icon = C0reIcons.Settings),
)

@Composable
private fun ComponentGallery() {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        SectionHeader(title = "Continue watching", actionLabel = "Show all", onAction = {})
        Row(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            PosterCard(title = "Sample Movie", imageModel = null, onClick = {}, subtitle = "2026", progress = 0.42f, badge = "4K", width = 112.dp)
            PosterCard(title = "A Very Long Series Title That Wraps", imageModel = null, onClick = {}, width = 112.dp)
        }
        Column(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
        ) {
            ChannelTile(name = "Sample Channel HD", logoModel = null, onClick = {}, nowPlaying = "Evening News", progress = 0.65f, isLive = true, liveLabel = "LIVE")
            ChannelTile(name = "Second Channel With A Rather Long Name", logoModel = null, onClick = {}, nowPlaying = "Documentary")
        }
        Row(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
        ) {
            GlassButton(onClick = {}, leadingIcon = C0reIcons.Play) { Text("Play") }
            GlassButton(onClick = {}, style = GlassButtonStyle.Secondary) { Text("Trailer") }
        }
        ErrorState(message = "The server did not respond.", onRetry = {})
    }
}

@C0reThemePreviews
@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun ComponentGalleryPreview() = C0rePreviewTheme { ComponentGallery() }

@C0reThemePreviews
@C0reFontScalePreviews
@Composable
fun EmptyStatePreview() = C0rePreviewTheme {
    EmptyState(
        title = "No sources yet",
        message = "Add a playlist or server to get started.",
        icon = C0reIcons.LiveTv,
        actionLabel = "Add source",
        onAction = {},
    )
}

@Preview(name = "navbar-phone", group = "navigation", device = PREVIEW_PHONE, heightDp = 120)
@Composable
fun NavBarPreview() = C0rePreviewTheme { GlassNavBar(items = navItems, selected = 1, onSelect = {}) }

@Preview(name = "navrail-tablet", group = "navigation", device = PREVIEW_TABLET, widthDp = 140)
@Preview(name = "navrail-tablet-font-1.3", group = "navigation", device = PREVIEW_TABLET, widthDp = 140, fontScale = 1.3f)
@Composable
fun NavRailPreview() = C0rePreviewTheme {
    GlassNavRail(items = navItems, selected = 0, onSelect = {}, modifier = Modifier.fillMaxWidth())
}
