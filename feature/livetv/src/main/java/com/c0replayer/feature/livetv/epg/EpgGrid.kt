package com.c0replayer.feature.livetv.epg

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.c0replayer.core.designsystem.theme.tabularNumbers
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassState
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassSource
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.R
import com.c0replayer.feature.livetv.components.menuKey
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Mindesthöhe einer Senderzeile; bei großer Schrift wächst sie (siehe [epgRowHeight]). */
private val MIN_ROW_HEIGHT = 64.dp
private val MIN_TIME_HEADER_HEIGHT = 36.dp
private val CHANNEL_COLUMN = 96.dp
private val NOW_GLOW_WIDTH = 10.dp
private const val DP_PER_MINUTE = 4f

/** Abstand zum Rand, wenn das Raster einer per D-Pad fokussierten Sendung hinterherscrollt. */
private val FOCUS_SCROLL_MARGIN = 48.dp

/**
 * Zustand des EPG-Rasters: horizontale Scroll-Position und Sprung-Anforderungen (Tageswahl, „Jetzt“).
 * Die Position liegt bewusst außerhalb der Komposition, damit Scrollen keine Recomposition auslöst.
 */
@Stable
class EpgGridState internal constructor() {
    internal var scrollX by mutableFloatStateOf(Float.NaN)

    /** Aktuelle Viewport-Mathematik; wird beim Layout gesetzt (kein Snapshot-State, ändert sich nur mit [scrollX]). */
    internal var viewport: EpgViewport? = null

    internal var pendingJumpMs by mutableStateOf<Long?>(null)

    /** Springt animiert zu [timeMs] (mit 30 min Vorlauf am linken Rand). */
    fun jumpTo(timeMs: Long) {
        pendingJumpMs = timeMs
    }

    /** Zeitpunkt in der Mitte des sichtbaren Bereichs; `null` vor dem ersten Layout. In `derivedStateOf` lesen. */
    val centerTimeMs: Long?
        get() {
            val scroll = scrollX
            val v = viewport ?: return null
            if (scroll.isNaN()) return null
            return v.timeAt(scroll + v.viewportWidthPx / 2f)
        }
}

@Composable
fun rememberEpgGridState(): EpgGridState = remember { EpgGridState() }

/**
 * Zeilenhöhe aus der Schriftgröße: Titel- und Zeitzeile (inkl. Nutzer-Schriftskalierung) plus Innenabstände,
 * mindestens [MIN_ROW_HEIGHT]. Feste Höhe pro Zeile hält das Raster ausgerichtet und die D-Pad-Navigation stabil.
 */
internal fun epgRowHeight(density: Density, title: TextStyle, time: TextStyle): Dp = with(density) {
    val titleHeight = if (title.lineHeight.isSp) title.lineHeight.toDp() else 20.dp * fontScale
    val timeHeight = if (time.lineHeight.isSp) time.lineHeight.toDp() else 16.dp * fontScale
    maxOf(MIN_ROW_HEIGHT, titleHeight + timeHeight + 24.dp)
}

/**
 * 2D-EPG-Raster mit Viewport-Culling:
 * - vertikal virtualisiert über [LazyColumn] (nur sichtbare Senderzeilen werden komponiert),
 * - horizontal werden pro Zeile nur Sendungen im aktuellen Zeit-Chunk (+ Puffer) komponiert,
 * - die eigentliche Scroll-Verschiebung läuft per Offset-Lambda in der Layout-Phase (keine Recomposition).
 *
 * [header] erscheint zusammen mit der Zeitleiste in einer Glas-Kopfzeile, unter der die Senderzeilen
 * hindurchscrollen. D-Pad: Sendungen und Sender sind fokussierbar; das Raster scrollt der fokussierten
 * Sendung horizontal hinterher, die LazyColumn vertikal. Menütaste = langer Druck (Details).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EpgGrid(
    channels: List<Channel>,
    programs: Map<String, List<EpgProgram>>,
    reminders: Set<Long>,
    timelineStartMs: Long,
    timelineEndMs: Long,
    nowMs: Long,
    onViewportChanged: (firstRow: Int, lastRow: Int, startMs: Long, endMs: Long) -> Unit,
    onProgramClick: (Channel, EpgProgram) -> Unit,
    onProgramLongClick: (Channel, EpgProgram) -> Unit,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    state: EpgGridState = rememberEpgGridState(),
    glassState: GlassState? = null,
    listState: LazyListState = rememberLazyListState(),
    header: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val typography = MaterialTheme.typography
        val rowHeight = remember(density, typography) { epgRowHeight(density, typography.labelLarge, typography.labelSmall) }
        val pxPerMinute = with(density) { DP_PER_MINUTE.dp.toPx() }
        val rowWidthPx = with(density) { (maxWidth - CHANNEL_COLUMN).toPx() }
        val focusMarginPx = with(density) { FOCUS_SCROLL_MARGIN.toPx() }
        val viewport = remember(timelineStartMs, timelineEndMs, pxPerMinute, rowWidthPx) {
            EpgViewport(timelineStartMs, timelineEndMs, pxPerMinute, rowWidthPx).also { v ->
                val old = state.viewport
                val scroll = state.scrollX
                // Breitenwechsel (Drehen, Split-Screen): Zeit am linken Rand beibehalten statt zurückzuspringen.
                state.scrollX = if (old == null || scroll.isNaN()) v.scrollFor(nowMs) else v.clampScroll(v.xFor(old.timeAt(scroll)))
                state.viewport = v
            }
        }
        val scrollableState = rememberScrollableState { delta ->
            val old = state.scrollX
            state.scrollX = viewport.clampScroll(old - delta)
            old - state.scrollX
        }
        val chunk by remember(viewport) { derivedStateOf { viewport.chunkIndex(state.scrollX) } }
        val window = remember(chunk, viewport) { viewport.windowForChunk(chunk) }
        val scope = rememberCoroutineScope()
        var headerHeightPx by remember { mutableIntStateOf(0) }
        val headerHeight = with(density) { headerHeightPx.toDp() }

        fun animateScrollTo(target: Float) {
            scope.launch {
                animate(state.scrollX, viewport.clampScroll(target)) { value, _ -> state.scrollX = value }
            }
        }

        LaunchedEffect(state.pendingJumpMs, viewport) {
            val target = state.pendingJumpMs ?: return@LaunchedEffect
            state.pendingJumpMs = null
            animate(state.scrollX, viewport.scrollFor(target)) { value, _ -> state.scrollX = value }
        }

        LaunchedEffect(listState, viewport, channels.size) {
            snapshotFlow {
                val info = listState.layoutInfo.visibleItemsInfo
                Triple(info.firstOrNull()?.index ?: 0, info.lastOrNull()?.index ?: 0, viewport.windowForChunk(viewport.chunkIndex(state.scrollX)))
            }.distinctUntilChanged().collect { (first, last, w) -> onViewportChanged(first, last, w.first, w.last) }
        }

        /** Hält eine per D-Pad fokussierte Sendung im sichtbaren Bereich (lange Sendungen nur so weit wie nötig). */
        val onProgramFocused: (EpgProgram) -> Unit = { program ->
            val left = state.scrollX
            val right = left + viewport.viewportWidthPx
            val startX = viewport.xFor(program.startMs)
            val endX = viewport.xFor(program.endMs)
            val visible = endX > left + focusMarginPx && startX < right - focusMarginPx
            if (!visible) {
                val target = if (startX >= right - focusMarginPx || endX - startX < viewport.viewportWidthPx) {
                    startX - focusMarginPx
                } else {
                    endX - viewport.viewportWidthPx + focusMarginPx
                }
                animateScrollTo(target)
            }
        }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (glassState != null) Modifier.glassSource(glassState) else Modifier)
                    .scrollable(scrollableState, Orientation.Horizontal),
            ) {
                // Jetzt-Linie unter den (teiltransparenten) Zellen und unterhalb der Kopfzeile: Titel bleiben lesbar.
                NowLine(viewport, nowMs, scrollProvider = { state.scrollX }, startPadding = CHANNEL_COLUMN, topPadding = headerHeight)
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = headerHeight, bottom = C0reTheme.spacing.l),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(channels, key = { it.id }, contentType = { "EpgGrid-channels" }) { channel ->
                        Row(Modifier.fillMaxWidth().height(rowHeight)) {
                            ChannelCell(channel, Modifier.width(CHANNEL_COLUMN).fillMaxHeight()) { onChannelClick(channel) }
                            ProgramRow(
                                channel = channel,
                                programs = channel.epgChannelId?.let { programs[it] }.orEmpty(),
                                viewport = viewport,
                                window = window,
                                nowMs = nowMs,
                                reminders = reminders,
                                scrollProvider = { state.scrollX },
                                onClick = onProgramClick,
                                onLongClick = onProgramLongClick,
                                onFocused = onProgramFocused,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
            // Header-Rand: weicher Verlauf statt harter Kante.
            val fadeColor = MaterialTheme.colorScheme.background
            val fade = remember(fadeColor) { Brush.verticalGradient(listOf(fadeColor.copy(alpha = 0.55f), Color.Transparent)) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .offset { IntOffset(0, headerHeightPx) }
                    .background(fade),
            )
            GlassSurface(
                state = glassState,
                shape = RectangleShape,
                thickness = GlassThickness.Thick,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .onSizeChanged { headerHeightPx = it.height },
            ) {
                Column(Modifier.fillMaxWidth()) {
                    header()
                    Row(Modifier.fillMaxWidth().heightIn(min = MIN_TIME_HEADER_HEIGHT)) {
                        Box(Modifier.width(CHANNEL_COLUMN).heightIn(min = MIN_TIME_HEADER_HEIGHT), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TimeHeader(viewport, window, scrollProvider = { state.scrollX }, modifier = Modifier.weight(1f).heightIn(min = MIN_TIME_HEADER_HEIGHT))
                    }
                }
            }
        }
    }
}

private val MIN_TITLE_WIDTH = 48.dp

@Composable
private fun TimeHeader(viewport: EpgViewport, window: LongRange, scrollProvider: () -> Float, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { LocalizedTimeFormat.time(locale) }
    val tickStyle = MaterialTheme.typography.labelSmall.let { base -> remember(base) { base.tabularNumbers() } }
    val tickMs = 30 * 60_000L
    val firstTick = window.first - Math.floorMod(window.first, tickMs)
    Box(modifier.clipToBounds(), contentAlignment = Alignment.CenterStart) {
        var tick = firstTick
        while (tick <= window.last) {
            val time = tick
            Text(
                text = LocalizedTimeFormat.format(format, time),
                style = tickStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                    val x = (viewport.xFor(time) - scrollProvider()).roundToInt() + 6
                    // Nur vollstaendig sichtbare Zeitlabels zeichnen (kein Abschneiden am Rand).
                    val fits = x >= 0 && x + placeable.width <= constraints.maxWidth
                    layout(placeable.width, placeable.height) { if (fits) placeable.place(x, 0) }
                },
            )
            tick += tickMs
        }
    }
}

@Composable
private fun ChannelCell(channel: Channel, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    Box(
        modifier
            .padding(C0reTheme.spacing.xxs)
            .c0reFocusIndication(shape = shape, focusedScale = 1f)
            // Clip: Fokus-/Ripple-Fläche folgt der Zellform (D-Pad auf TV).
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = channel.name }
            .padding(C0reTheme.spacing.xs + C0reTheme.spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logoUrl != null) {
            AsyncImage(model = channel.logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Text(channel.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgramRow(
    channel: Channel,
    programs: List<EpgProgram>,
    viewport: EpgViewport,
    window: LongRange,
    nowMs: Long,
    reminders: Set<Long>,
    scrollProvider: () -> Float,
    onClick: (Channel, EpgProgram) -> Unit,
    onLongClick: (Channel, EpgProgram) -> Unit,
    onFocused: (EpgProgram) -> Unit,
    modifier: Modifier,
) {
    val visible = remember(programs, window) { viewport.visiblePrograms(programs, window) }
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    val shape = MaterialTheme.shapes.small
    val colors = MaterialTheme.colorScheme
    val timeStyle = MaterialTheme.typography.labelSmall.let { base -> remember(base) { base.tabularNumbers() } }
    Box(modifier.clipToBounds()) {
        if (visible.isEmpty()) {
            Text(
                stringResource(if (channel.epgChannelId == null) R.string.livetv_epg_no_mapping else R.string.livetv_epg_no_data),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = C0reTheme.spacing.m),
            )
        }
        for (program in visible) {
            val widthDp: Dp = with(density) { ((program.endMs - program.startMs) * viewport.pxPerMs).toDp() }
            val airing = program.isAiringAt(nowMs)
            val past = program.endMs <= nowMs
            val container = when {
                // Gedämpft statt voller Containerfarbe: bei vielen gleichzeitig laufenden Sendungen bleibt das Raster ruhig.
                airing -> colors.primaryContainer.copy(alpha = 0.82f)
                past -> colors.surfaceContainerHighest.copy(alpha = 0.5f)
                else -> colors.surfaceContainerHigh.copy(alpha = 0.82f)
            }
            val content = if (airing) colors.onPrimaryContainer else colors.onSurface
            Box(
                Modifier
                    .offset { IntOffset((viewport.xFor(program.startMs) - scrollProvider()).roundToInt(), 0) }
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(1.dp)
                    .menuKey { onLongClick(channel, program) }
                    .onFocusChanged { if (it.isFocused) onFocused(program) }
                    .c0reFocusIndication(shape = shape, focusedScale = 1f)
                    // Clip: Fokus-/Ripple-Fläche und Text bleiben in der abgerundeten Zelle (schmale Zellen).
                    .clip(shape)
                    .background(container, shape)
                    .then(if (airing) Modifier.border(2.dp, colors.primary, shape) else Modifier.border(0.5.dp, colors.outlineVariant, shape))
                    .combinedClickable(onClick = { onClick(channel, program) }, onLongClick = { onLongClick(channel, program) })
                    .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xs + C0reTheme.spacing.xxs),
            ) {
                Column(
                    Modifier.layout { measurable, constraints ->
                        // Text ab dem sichtbaren linken Rand der Zelle beginnen lassen (links von der Kanalspalte beschnitten).
                        val hidden = (scrollProvider() - viewport.xFor(program.startMs)).roundToInt().coerceAtLeast(0)
                        val shift = hidden.coerceAtMost((constraints.maxWidth - MIN_TITLE_WIDTH.roundToPx()).coerceAtLeast(0))
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - shift).coerceAtLeast(0)))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(shift, 0) }
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (program.id in reminders) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = stringResource(R.string.livetv_epg_reminder), modifier = Modifier.size(12.dp), tint = content)
                            Spacer(Modifier.width(C0reTheme.spacing.xs))
                        }
                        if (past && channel.hasCatchup) {
                            Icon(Icons.Filled.History, contentDescription = stringResource(R.string.livetv_epg_catchup), modifier = Modifier.size(12.dp), tint = content)
                            Spacer(Modifier.width(C0reTheme.spacing.xs))
                        }
                        Text(program.title, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        LocalizedTimeFormat.format(timeFormat, program.startMs),
                        style = timeStyle,
                        color = if (airing) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun NowLine(viewport: EpgViewport, nowMs: Long, scrollProvider: () -> Float, startPadding: Dp, topPadding: Dp) {
    val color = C0reTheme.extendedColors.liveIndicator
    // Leuchtende Azure-Linie: schmaler Kern plus breiter, transparenter Glow-Streifen (statisch, kein Blur).
    val glow = remember(color) { Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = 0.2f), Color.Transparent)) }
    Box(Modifier.fillMaxSize().padding(start = startPadding, top = topPadding).clipToBounds()) {
        Box(
            Modifier
                .offset { IntOffset((viewport.xFor(nowMs) - scrollProvider()).roundToInt() - NOW_GLOW_WIDTH.roundToPx() / 2, 0) }
                .width(NOW_GLOW_WIDTH)
                .fillMaxHeight()
                .background(glow),
        )
        Box(
            Modifier
                .offset { IntOffset((viewport.xFor(nowMs) - scrollProvider()).roundToInt() - 1.dp.roundToPx(), 0) }
                .width(1.5.dp)
                .fillMaxHeight()
                .background(color.copy(alpha = 0.85f)),
        )
    }
}
