package com.c0replayer.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.glass.GlassState
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme

private const val FADE_DISTANCE_PX = 96f

/**
 * Top-Bar, die im Ruhezustand transparent ist und beim Scrollen in Glas übergeht (Überdeckungsgrad aus
 * [scrollBehavior]; der Aufrufer hängt `nestedScroll(scrollBehavior.nestedScrollConnection)` an den Scroll-Container).
 * Ohne [scrollBehavior] bleibt sie transparent. Berücksichtigt die Statusleiste (Edge-to-Edge).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopBar(
    title: String,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    glassState: GlassState? = null,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        if (scrollBehavior != null) {
            GlassSurface(
                state = glassState,
                shape = RectangleShape,
                thickness = GlassThickness.Regular,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        // contentOffset ist negativ, sobald der Inhalt unter der Bar scrollt.
                        alpha = (-scrollBehavior.state.contentOffset / FADE_DISTANCE_PX).coerceIn(0f, 1f)
                    },
            ) {}
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = C0reTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null) {
                navigationIcon()
                Spacer(Modifier.width(C0reTheme.spacing.xs))
            } else {
                Spacer(Modifier.width(C0reTheme.spacing.s))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
        }
    }
}
