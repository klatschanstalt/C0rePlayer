package com.c0replayer.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.ChannelTile
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.ChecklistState
import com.c0replayer.core.designsystem.component.GlassChecklistContent
import com.c0replayer.core.designsystem.component.GlassDropdownPill
import com.c0replayer.core.designsystem.component.GlassHeaderBar
import com.c0replayer.core.designsystem.component.GlassInfoRow
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.component.GlassRadioRow
import com.c0replayer.core.designsystem.component.GlassSearchBar
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassSectionDivider
import com.c0replayer.core.designsystem.component.GlassStepper
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.core.designsystem.component.GlassNavBar
import com.c0replayer.core.designsystem.component.GlassNavItem
import com.c0replayer.core.designsystem.component.GlassNavRail
import com.c0replayer.core.designsystem.component.GlassSegmentedTabs
import com.c0replayer.core.designsystem.component.GlassSheetFrame
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.GlassToast
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.component.InfoBadge
import com.c0replayer.core.designsystem.component.ShimmerSkeleton
import com.c0replayer.core.designsystem.component.SkeletonGrid
import com.c0replayer.core.designsystem.component.SkeletonRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.component.LiveBadge
import com.c0replayer.core.designsystem.component.LoadingIndicator
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.designsystem.theme.SmoothCornerShape
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Galerie aller Bausteine in LIGHT, DARK und OLED. Bilder entstehen nur mit
 * `./gradlew :core:designsystem:recordRoborazziDebug`; im normalen testDebugUnitTest wird nur gerendert.
 * Glas läuft hier bewusst im deterministischen Fallback (glassEnabled = false), damit Bilder stabil bleiben.
 * Animationen sind abgeschaltet (pulsing/animated = false, determinierte Ladeanzeige).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DesignGalleryScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private enum class Variant { LIGHT, DARK, OLED }

    @Test fun components_light() = capture("components", Variant.LIGHT) { ComponentsPage() }

    @Test fun components_dark() = capture("components", Variant.DARK) { ComponentsPage() }

    @Test fun components_oled() = capture("components", Variant.OLED) { ComponentsPage() }

    @Test fun states_light() = capture("states", Variant.LIGHT) { StatesPage() }

    @Test fun states_dark() = capture("states", Variant.DARK) { StatesPage() }

    @Test fun states_oled() = capture("states", Variant.OLED) { StatesPage() }

    @Test fun brand_light() = capture("brand", Variant.LIGHT) { BrandPage() }

    @Test fun brand_dark() = capture("brand", Variant.DARK) { BrandPage() }

    @Test fun brand_oled() = capture("brand", Variant.OLED) { BrandPage() }

    @Test fun glass_light() = capture("glass", Variant.LIGHT) { GlassControlsPage() }

    @Test fun glass_dark() = capture("glass", Variant.DARK) { GlassControlsPage() }

    @Test fun glass_oled() = capture("glass", Variant.OLED) { GlassControlsPage() }

    @Test fun sheet_light() = capture("sheet", Variant.LIGHT) { SheetPage() }

    @Test fun sheet_dark() = capture("sheet", Variant.DARK) { SheetPage() }

    @Test fun sheet_oled() = capture("sheet", Variant.OLED) { SheetPage() }

    @Test fun navigation_light() = capture("navigation", Variant.LIGHT) { NavigationPage() }

    @Test fun navigation_dark() = capture("navigation", Variant.DARK) { NavigationPage() }

    @Test fun navigation_oled() = capture("navigation", Variant.OLED) { NavigationPage() }

    @Test fun layout_light() = capture("layout", Variant.LIGHT) { LayoutPage() }

    @Test fun layout_dark() = capture("layout", Variant.DARK) { LayoutPage() }

    @Test fun layout_oled() = capture("layout", Variant.OLED) { LayoutPage() }

    private fun capture(page: String, variant: Variant, content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(
                themeMode = if (variant == Variant.LIGHT) C0reThemeMode.LIGHT else C0reThemeMode.DARK,
                dynamicColor = false,
                oledBlack = variant == Variant.OLED,
                glassEnabled = false,
            ) {
                // Surface setzt wie Scaffold in der App die Inhaltsfarbe (onBackground).
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) { Box { content() } }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/gallery_${page}_${variant.name.lowercase()}.png")
    }
}

@Composable
private fun ComponentsPage() {
    Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        SectionHeader(title = "Continue watching", actionLabel = "Show all", onAction = {})
        Row(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            PosterCard(title = "Sample Movie", imageModel = null, onClick = {}, subtitle = "2026", progress = 0.42f, badge = "4K", width = 112.dp)
            PosterCard(title = "A Very Long Series Title That Wraps", imageModel = null, onClick = {}, width = 112.dp)
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                SkeletonBox(Modifier.size(width = 112.dp, height = 168.dp), animated = false)
                SkeletonBox(Modifier.size(width = 80.dp, height = 12.dp), animated = false)
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
        ) {
            ChannelTile(name = "Sample Channel HD", logoModel = null, onClick = {}, nowPlaying = "Evening News", progress = 0.65f, isLive = true, liveLabel = "LIVE")
            ChannelTile(name = "Second Channel", logoModel = null, onClick = {})
        }
        Box(
            modifier = Modifier
                .padding(horizontal = C0reTheme.spacing.l)
                .fillMaxWidth()
                .height(150.dp)
                .clip(MaterialTheme.shapes.large)
                .background(Brush.linearGradient(C0reBrand.Gradient + C0reBrand.Ice)),
        ) {
            GlassSurface(
                state = null,
                thickness = GlassThickness.Thick,
                modifier = Modifier
                    .padding(C0reTheme.spacing.l)
                    .fillMaxWidth()
                    .height(64.dp),
            ) {
                Row(
                    modifier = Modifier.padding(C0reTheme.spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                ) {
                    LiveBadge(text = "LIVE", pulsing = false)
                    InfoBadge(text = "HDR")
                    Text("Glass surface", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        GlassCard(modifier = Modifier.padding(horizontal = C0reTheme.spacing.l).fillMaxWidth(), onClick = {}) {
            Text("Glass card", style = MaterialTheme.typography.titleMedium)
            Text(
                "Body text on the fallback glass surface.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatesPage() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        EmptyState(
            title = "No sources yet",
            message = "Add a playlist or server to get started.",
            icon = C0reIcons.LiveTv,
            actionLabel = "Add source",
            onAction = {},
        )
        ErrorState(message = "The server did not respond.", onRetry = {})
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l)) {
            LoadingIndicator(progress = { 0.6f })
            Column(Modifier.padding(top = C0reTheme.spacing.xl)) {
                Text("Display", style = MaterialTheme.typography.displaySmall)
                Text("Headline", style = MaterialTheme.typography.headlineSmall)
                Text("Title", style = MaterialTheme.typography.titleMedium)
                Text("Body", style = MaterialTheme.typography.bodyMedium)
                Text("Label", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun BrandPage() {
    Column(
        modifier = Modifier.padding(C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l)) {
            // App-Icon wie im Launcher: Hintergrund + Vordergrund, maskiert (Squircle bzw. Kreis).
            AdaptiveIcon(Modifier.size(112.dp).clip(SmoothCornerShape(30.dp)))
            AdaptiveIcon(Modifier.size(112.dp).clip(CircleShape))
            Image(
                painter = painterResource(R.drawable.c0re_logo_monochrome),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l)) {
            Image(painter = painterResource(R.drawable.c0re_splash_icon), contentDescription = null, modifier = Modifier.size(160.dp))
            Image(
                painter = painterResource(R.drawable.ic_stat_c0re),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.size(48.dp),
            )
        }
        Image(
            painter = painterResource(R.drawable.c0re_banner),
            contentDescription = null,
            modifier = Modifier
                .width(320.dp)
                .height(180.dp)
                .clip(MaterialTheme.shapes.medium),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            listOf(C0reBrand.DeepBlue, C0reBrand.Royal, C0reBrand.Azure, C0reBrand.Sky, C0reBrand.Ice, Color.Black).forEach {
                Box(Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(it))
            }
        }
    }
}

@Composable
private fun AdaptiveIcon(modifier: Modifier) {
    Box(modifier) {
        Image(painter = painterResource(R.drawable.c0re_logo_background), contentDescription = null, modifier = Modifier.fillMaxSize())
        Image(painter = painterResource(R.drawable.c0re_logo_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun GlassControlsPage() {
    var checked by remember { mutableStateOf(true) }
    var slider by remember { mutableStateOf(0.4f) }
    var tab by remember { mutableStateOf(1) }
    var text by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.padding(C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassButton(onClick = {}, style = GlassButtonStyle.Primary) { Text("Primary") }
            GlassButton(onClick = {}, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Play) { Text("Secondary") }
            GlassButton(onClick = {}, style = GlassButtonStyle.Ghost) { Text("Ghost") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassIconButton(icon = C0reIcons.Record, contentDescription = null, onClick = {})
            GlassIconButton(icon = C0reIcons.Cast, contentDescription = null, onClick = {})
            GlassChip(selected = true, onClick = {}, label = "Selected")
            GlassChip(selected = false, onClick = {}, label = "Chip")
            GlassSwitch(checked = checked, onCheckedChange = { checked = it })
            GlassSwitch(checked = false, onCheckedChange = null)
        }
        GlassSegmentedTabs(tabs = listOf("Live", "Movies", "Series"), selected = tab, onSelect = { tab = it }, modifier = Modifier.fillMaxWidth())
        GlassSlider(value = slider, onValueChange = { slider = it })
        GlassTextField(
            value = text,
            onValueChange = { text = it },
            label = "Label",
            placeholder = "Search",
            leadingIcon = C0reIcons.Search,
            supportingText = "Supporting text",
            modifier = Modifier.fillMaxWidth(),
        )
        GlassToast(message = "Saved", actionLabel = "Undo", onAction = {}, icon = C0reIcons.Info)
        SkeletonRow(count = 3, animated = false)
        SkeletonGrid(columns = 3, rows = 1, animated = false)
        ShimmerSkeleton(Modifier.fillMaxWidth().height(16.dp), animated = false)
    }
}

@Composable
private fun NavigationPage() {
    val items = listOf(
        GlassNavItem("Home", C0reIcons.Home),
        GlassNavItem("Live", C0reIcons.LiveTv),
        GlassNavItem("Movies", C0reIcons.Movie),
        GlassNavItem("Search", C0reIcons.Search),
    )
    AmbientBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GlassTopBar(title = "Title", navigationIcon = { GlassIconButton(icon = C0reIcons.Back, contentDescription = null, onClick = {}) })
            Row(Modifier.weight(1f)) {
                GlassNavRail(items = items, selected = 1, onSelect = {})
            }
            GlassNavBar(items = items, selected = 0, onSelect = {})
        }
    }
}

@Composable
private fun SheetPage() {
    GlassSheetFrame(title = { Text("Sheet title", style = MaterialTheme.typography.titleLarge) }) {
        Text(
            "Example content",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(C0reTheme.spacing.l),
        )
        Text(
            "Second row",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(C0reTheme.spacing.l),
        )
    }
}

@Composable
private fun LayoutPage() {
    var toggle by remember { mutableStateOf(true) }
    var choice by remember { mutableStateOf(1) }
    Column(
        modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        GlassHeaderBar(title = "Settings", onBack = {}, modifier = Modifier.padding(horizontal = 0.dp))
        GlassSearchBar(placeholder = "Search channels, movies", onClick = {})
        GlassDropdownPill(label = "All categories", onClick = {})
        GlassSection(title = "PLAYBACK", footnote = "Applies to all profiles.") {
            GlassNavRow(label = "Language", onClick = {}, icon = C0reIcons.Subtitles, trailingText = "English")
            GlassSectionDivider()
            GlassToggleRow(label = "Autoplay", checked = toggle, onCheckedChange = { toggle = it }, icon = C0reIcons.Play)
            GlassSectionDivider()
            GlassRadioRow(label = "Low", selected = choice == 0, onClick = { choice = 0 })
            GlassSectionDivider()
            GlassRadioRow(label = "High", selected = choice == 1, onClick = { choice = 1 })
            GlassSectionDivider()
            GlassStepper(value = "+250 ms", onDecrement = {}, onIncrement = {})
        }
        GlassSection(title = "STATUS") {
            GlassInfoRow(icon = C0reIcons.Info, label = "Status", value = "ACTIVE")
        }
        GlassChecklistContent(
            steps = listOf(
                "Connected" to ChecklistState.Done,
                "Loading channels" to ChecklistState.Running,
                "Loading guide" to ChecklistState.Pending,
                "Artwork" to ChecklistState.Failed,
            ),
            animateSpinner = false,
        )
    }
}
