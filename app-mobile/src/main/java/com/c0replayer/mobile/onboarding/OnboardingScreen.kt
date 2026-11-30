package com.c0replayer.mobile.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassSource
import com.c0replayer.core.designsystem.glass.rememberGlassState
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape
import com.c0replayer.mobile.R
import com.c0replayer.core.designsystem.R as DesignR

/** Anzahl der Onboarding-Seiten: Willkommen/BYOC, Funktionen, Quelle hinzufügen. */
const val ONBOARDING_PAGE_COUNT = 3

/** Onboarding mit eigenem Seitenzustand; Zurück blättert zurück bzw. schließt („Später“) auf Seite 1. */
@Composable
fun OnboardingRoute(onAddSource: () -> Unit, onSkip: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler {
        if (page > 0) page-- else onSkip()
    }
    OnboardingScreen(
        page = page,
        onNext = { page = (page + 1).coerceAtMost(ONBOARDING_PAGE_COUNT - 1) },
        onAddSource = onAddSource,
        onSkip = onSkip,
    )
}

/**
 * Zustandslose Onboarding-Seite. Hintergrund ([AmbientBackground]) ist Glas-Quelle, die Karte eine Glasfläche darüber.
 */
@Composable
fun OnboardingScreen(
    page: Int,
    onNext: () -> Unit,
    onAddSource: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = rememberGlassState()
    val motion = C0reTheme.motion
    val primaryFocus = remember { FocusRequester() }
    // TV/D-Pad: Fokus auf die Hauptaktion jeder Seite (im Touch-Modus wirkungslos).
    LaunchedEffect(page) { runCatching { primaryFocus.requestFocus() } }

    Box(
        modifier
            .fillMaxSize()
            // Liegt als Overlay über der App-Shell: Berührungen dürfen nicht zur Navigation dahinter durchgehen.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        AmbientBackground(Modifier.fillMaxSize().glassSource(glass))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(C0reTheme.spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Karte im oberen Drittel, Aktionen unten (Safe-Area ueber windowInsetsPadding).
            Spacer(Modifier.weight(0.35f))
            GlassSurface(
                state = glass,
                thickness = GlassThickness.Thick,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(C0reTheme.spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
                ) {
                    AnimatedContent(
                        targetState = page.coerceIn(0, ONBOARDING_PAGE_COUNT - 1),
                        transitionSpec = {
                            if (motion.reducedMotion) {
                                fadeIn(motion.fade()) togetherWith fadeOut(motion.fade())
                            } else {
                                val forward = targetState > initialState
                                val dir = if (forward) 1 else -1
                                (fadeIn(motion.fade()) + slideInHorizontally(motion.spatial()) { dir * it / 4 }) togetherWith
                                    (fadeOut(motion.fade(motion.durationShortMs)) + slideOutHorizontally(motion.spatial()) { -dir * it / 4 })
                            }
                        },
                        label = "onboardingPage",
                        modifier = Modifier.heightIn(min = 300.dp),
                    ) { current ->
                        when (current) {
                            0 -> WelcomePage()
                            1 -> FeaturesPage()
                            else -> StartPage()
                        }
                    }
                    PageIndicator(page = page, count = ONBOARDING_PAGE_COUNT)
                }
            }
            Spacer(Modifier.weight(0.65f))
            Row(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassButton(onClick = onSkip, style = GlassButtonStyle.Ghost) {
                    Text(stringResource(R.string.onboarding_later))
                }
                Spacer(Modifier.weight(1f))
                val last = page >= ONBOARDING_PAGE_COUNT - 1
                GlassButton(
                    onClick = if (last) onAddSource else onNext,
                    modifier = Modifier.focusRequester(primaryFocus),
                ) {
                    Text(stringResource(if (last) R.string.onboarding_add_source else R.string.onboarding_next))
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    PageColumn {
        Box(
            Modifier
                .size(96.dp)
                .clip(SmoothCornerShape(28.dp)),
        ) {
            Image(painterResource(DesignR.drawable.c0re_logo_background), contentDescription = null, modifier = Modifier.fillMaxSize())
            Image(painterResource(DesignR.drawable.c0re_logo_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        PageTitle(stringResource(R.string.onboarding_welcome_title))
        PageBody(stringResource(R.string.onboarding_welcome_body))
    }
}

@Composable
private fun FeaturesPage() {
    PageColumn {
        PageIcon(C0reIcons.Category)
        PageTitle(stringResource(R.string.onboarding_features_title))
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m), modifier = Modifier.fillMaxWidth()) {
            FeatureRow(C0reIcons.LiveTv, stringResource(R.string.onboarding_feature_live))
            FeatureRow(C0reIcons.Movie, stringResource(R.string.onboarding_feature_vod))
            FeatureRow(C0reIcons.Pip, stringResource(R.string.onboarding_feature_multiview))
            FeatureRow(C0reIcons.FavoriteOutline, stringResource(R.string.onboarding_feature_free))
        }
    }
}

@Composable
private fun StartPage() {
    PageColumn {
        PageIcon(C0reIcons.Add)
        PageTitle(stringResource(R.string.onboarding_start_title))
        PageBody(stringResource(R.string.onboarding_start_body))
    }
}

@Composable
private fun PageIcon(icon: ImageVector) {
    Box(
        Modifier
            .size(96.dp)
            .clip(SmoothCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) { content() }
}

@Composable
private fun PageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PageBody(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PageIndicator(page: Int, count: Int) {
    val description = stringResource(R.string.onboarding_page_indicator, page + 1, count)
    val motion = C0reTheme.motion
    Row(
        modifier = Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        repeat(count) { index ->
            val active = index == page
            val width by animateFloatAsState(if (active) 24f else 8f, motion.spatial(), label = "onboardingDotWidth")
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                motion.effects(),
                label = "onboardingDotColor",
            )
            Box(
                Modifier
                    .size(width = width.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
