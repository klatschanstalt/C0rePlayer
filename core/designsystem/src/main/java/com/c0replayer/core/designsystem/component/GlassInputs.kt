package com.c0replayer.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassDefaults
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.glass.glassEffect
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape
import kotlin.math.roundToInt

private const val DISABLED_ALPHA = 0.38f

/** Glas-Schalter (Track 52x32 dp, Thumb federt, Track färbt sich blau). `onCheckedChange = null` = nur Anzeige. */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val motion = C0reTheme.motion
    val shape: Shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val position by animateFloatAsState(if (checked) 1f else 0f, motion.spatial(), label = "c0reSwitchThumb")
    val trackColor by animateColorAsState(
        if (checked) colors.primary else colors.surfaceContainerHighest,
        motion.effects(),
        label = "c0reSwitchTrack",
    )
    val thumbColor by animateColorAsState(
        if (checked) colors.onPrimary else colors.outline,
        motion.effects(),
        label = "c0reSwitchThumbColor",
    )
    val travel = with(LocalDensity.current) { 20.dp.toPx() }
    val toggle = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = null,
            onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .then(toggle)
            .padding(vertical = C0reTheme.spacing.s),
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(shape)
                .background(trackColor)
                .border(2.dp, if (checked) colors.outlineVariant else colors.outline, shape)
                .glassHighlight(shape = shape),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = C0reTheme.spacing.xs)
                    .graphicsLayer { translationX = travel * position }
                    .pressScale(interaction, pressedScale = 1.15f)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
            )
        }
    }
}

/** Rastet einen Anteil 0..1 auf `steps` Zwischenstufen ein (steps = 0: stufenlos). */
internal fun snapSliderFraction(fraction: Float, steps: Int): Float {
    val f = fraction.coerceIn(0f, 1f)
    if (steps <= 0) return f
    val intervals = steps + 1
    return (f * intervals).roundToInt() / intervals.toFloat()
}

/**
 * Glasiger Slider mit eigenem Track und Thumb. Bedienbar per Touch (Tippen/Ziehen), D-Pad/Tastatur
 * (Links/Rechts) und Screenreader (`setProgress`).
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    onVideo: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val motion = C0reTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    val density = LocalDensity.current
    val thumbRadius = with(density) { THUMB_RADIUS_DP.dp.toPx() }
    val trackHeight = with(density) { 6.dp.toPx() }
    val ringWidth = with(density) { 2.dp.toPx() }
    val glowRadius = with(density) { GLOW_RADIUS_DP.dp.toPx() }

    val start = valueRange.start
    val span = valueRange.endInclusive - valueRange.start
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = if (span > 0f) (clamped - start) / span else 0f
    val glow by animateFloatAsState(if (dragging || focused) 1f else 0f, motion.effects(), label = "c0reSliderGlow")

    val currentValue by rememberUpdatedState(clamped)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    fun valueAt(x: Float): Float {
        val usable = (widthPx - 2f * thumbRadius).coerceAtLeast(1f)
        val f = snapSliderFraction((x - thumbRadius) / usable, steps)
        val r = currentRange
        return r.start + f * (r.endInclusive - r.start)
    }

    val activeColor = if (onVideo) C0reBrand.Azure else colors.primary
    val inactiveColor = if (onVideo) Color.White.copy(alpha = 0.24f) else colors.outlineVariant
    val thumbFill = Color.White
    val glowColor = C0reBrand.Azure

    val interactive = if (enabled) {
        Modifier
            .pointerInput(steps) {
                detectTapGestures(onTap = { offset ->
                    currentOnChange(valueAt(offset.x))
                    currentFinished?.invoke()
                })
            }
            .pointerInput(steps) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        currentOnChange(valueAt(offset.x))
                    },
                    onDragEnd = {
                        dragging = false
                        currentFinished?.invoke()
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        currentOnChange(valueAt(change.position.x))
                    },
                )
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    val r = currentRange
                    val delta = (r.endInclusive - r.start) / (if (steps > 0) steps + 1 else KEY_STEPS)
                    when (event.key) {
                        Key.DirectionLeft -> {
                            currentOnChange((currentValue - delta).coerceIn(r.start, r.endInclusive))
                            true
                        }
                        Key.DirectionRight -> {
                            currentOnChange((currentValue + delta).coerceIn(r.start, r.endInclusive))
                            true
                        }
                        else -> false
                    }
                }
            }
            .focusable(enabled = true, interactionSource = interaction)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .then(interactive)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, valueRange, steps)
                setProgress { target ->
                    currentOnChange(target.coerceIn(currentRange.start, currentRange.endInclusive))
                    true
                }
                if (!enabled) disabled()
            }
            .drawBehind {
                val centerY = size.height / 2f
                val left = thumbRadius
                val usable = size.width - 2f * thumbRadius
                val thumbX = left + usable * fraction
                val corner = CornerRadius(trackHeight / 2f)
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(left, centerY - trackHeight / 2f),
                    size = Size(usable, trackHeight),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(left, centerY - trackHeight / 2f),
                    size = Size(thumbX - left, trackHeight),
                    cornerRadius = corner,
                )
                if (glow > 0f) {
                    drawCircle(glowColor, radius = glowRadius, center = Offset(thumbX, centerY), alpha = glow * GLOW_ALPHA)
                }
                drawCircle(thumbFill, radius = thumbRadius, center = Offset(thumbX, centerY))
                if (!onVideo) drawCircle(activeColor, radius = thumbRadius - ringWidth / 2f, center = Offset(thumbX, centerY), style = Stroke(ringWidth))
            },
    )
}

private const val THUMB_RADIUS_DP = 12
private const val GLOW_RADIUS_DP = 22
private const val GLOW_ALPHA = 0.3f
private const val KEY_STEPS = 20

/**
 * Glas-Eingabefeld mit Label, Platzhalter, Icons und blauem Fokus-Glow. Fehler: Icon + Text statt Rot.
 *
 * Intern state-basiert (`TextFieldState`, Compose-Foundation-Textfeld-API); nach außen bleibt `value`/`onValueChange`,
 * damit Aufrufer ihren Zustand (ViewModel, Eingabefilter) unverändert führen. Externe Änderungen von [value] werden
 * übernommen, Nutzereingaben über [onValueChange] gemeldet. [secure] blendet die Eingabe aus (BasicSecureTextField).
 */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onImeAction: (() -> Unit)? = null,
    secure: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val glow by animateFloatAsState(if (focused) 1f else 0f, C0reTheme.motion.effects(), label = "c0reFieldGlow")
    val shape: Shape = SmoothCornerShape(C0reTheme.radii.m)
    val glassStyle = GlassDefaults.style(GlassThickness.Thin)
    val accent = if (isError) colors.error else colors.primary

    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // Von außen gesetzter Wert (z. B. gefilterte Eingabe, Zurücksetzen) → Feld übernimmt ihn.
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    // Nutzereingaben → onValueChange (nur echte Abweichungen, kein Echo des übernommenen Werts).
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != currentValue) currentOnValueChange(text)
        }
    }
    val imeHandler = onImeAction?.let { action -> KeyboardActionHandler { action() } }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface)
    val decorator = TextFieldDecorator { inner ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .glassEffect(null, glassStyle, shape)
                .border(
                    width = 2.dp,
                    color = if (isError) colors.error else colors.primary.copy(alpha = glow),
                    shape = shape,
                )
                .glassHighlight(shape = shape, glowAlpha = { glow })
                .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (state.text.isEmpty() && placeholder != null) {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
                inner()
            }
            trailingContent?.invoke()
        }
    }
    Column(modifier = modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (focused || isError) accent else colors.onSurfaceVariant,
                modifier = Modifier.padding(start = C0reTheme.spacing.xs, bottom = C0reTheme.spacing.xs),
            )
        }
        if (secure) {
            // Passwörter/PINs: immer einzeilig; zuletzt getipptes Zeichen kurz sichtbar (Plattform-Standard).
            BasicSecureTextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                readOnly = readOnly,
                textStyle = textStyle,
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = keyboardOptions,
                onKeyboardAction = imeHandler,
                interactionSource = interaction,
                decorator = decorator,
            )
        } else {
            BasicTextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                readOnly = readOnly,
                textStyle = textStyle,
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = keyboardOptions,
                onKeyboardAction = imeHandler,
                lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
                interactionSource = interaction,
                decorator = decorator,
            )
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.padding(start = C0reTheme.spacing.l, top = C0reTheme.spacing.xs),
            )
        }
    }
}
