package com.c0replayer.desktop.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.mpv.AudioDevice
import com.c0replayer.desktop.mpv.AudioDevices
import com.c0replayer.desktop.mpv.ChannelLayout
import com.c0replayer.desktop.mpv.DeinterlaceMode
import com.c0replayer.desktop.mpv.DesktopPlaybackOptions
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.LoudnessNormalization
import com.c0replayer.desktop.mpv.PASSTHROUGH_CODECS
import com.c0replayer.desktop.mpv.QualityProfile
import com.c0replayer.desktop.mpv.ToneMappingMode
import com.c0replayer.desktop.mpv.isWindows
import com.c0replayer.desktop.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Kodierungen für `sub-codepage` (`null` = Auto/mpv-Standard). */
private val CODEPAGES = listOf(
    null, "utf-8", "cp1252", "cp1250", "cp1251", "cp1253", "cp1254",
    "iso-8859-1", "iso-8859-2", "iso-8859-5", "iso-8859-7", "iso-8859-9", "iso-8859-15",
)

/** Audio, Bild, Untertitel und Qualitätsprofil; Eintrag aus der Wiedergabe-Seite. */
@Composable
internal fun AudioVideoPage(e: SettingsEnv, settings: DesktopSettings, lib: LibMpv?, onBack: () -> Unit) {
    val t = e.texts
    var opts by remember { mutableStateOf(settings.playbackOptions) }
    fun change(transform: (DesktopPlaybackOptions) -> DesktopPlaybackOptions) {
        opts = transform(opts)
        settings.playbackOptions = opts
    }

    var devices by remember { mutableStateOf<List<AudioDevice>?>(null) }
    LaunchedEffect(lib) {
        devices = if (lib == null) emptyList() else withContext(Dispatchers.IO) { AudioDevices.list(lib) }
    }

    GlassButton(onClick = onBack, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Back) { Text(t.back) }
    SettingsGroup(footnote = t.avProfileHint, rows = listOf({
        ChoiceRow(t.avProfile, QualityProfile.entries.map { it to t.avProfileName(it) }, opts.profile) { v -> change { it.copy(profile = v) } }
    }))

    InfoText(t.avAudio)
    SettingsGroup(footnote = t.avDeviceHint, rows = listOf({
        val list = devices
        if (list == null) {
            InfoText(t.avDeviceLoading)
        } else {
            val known = if (list.any { it.name == opts.audioDevice }) list else list + AudioDevice(opts.audioDevice, opts.audioDevice)
            ChoiceRow(t.avDevice, known.map { it.name to it.description }, opts.audioDevice) { v -> change { it.copy(audioDevice = v) } }
        }
    }))
    SettingsGroup(
        title = t.avPassthrough,
        footnote = t.avPassthroughHint,
        rows = PASSTHROUGH_CODECS.map<String, @Composable () -> Unit> { codec ->
            { GlassToggleRow(codec.uppercase(), codec in opts.passthrough, { on ->
                change { it.copy(passthrough = if (on) it.passthrough + codec else it.passthrough - codec) }
            }) }
        },
    )
    if (isWindows()) {
        SettingsGroup(footnote = t.avExclusiveHint, rows = listOf({
            GlassToggleRow(t.avExclusive, opts.exclusiveMode, { v -> change { it.copy(exclusiveMode = v) } })
        }))
    }
    SettingsGroup(rows = listOf(
        {
            ChoiceRow(
                t.avNormalization,
                listOf(
                    LoudnessNormalization.OFF to t.avNormOff,
                    LoudnessNormalization.DYNAUDNORM to t.avNormDyn,
                    LoudnessNormalization.LOUDNORM to t.avNormLoud,
                ),
                opts.normalization,
            ) { v -> change { it.copy(normalization = v) } }
        },
        { GlassToggleRow(t.avDialog, opts.dialogBoost, { v -> change { it.copy(dialogBoost = v) } }) },
    ))
    InfoText(t.avDialogHint)
    SettingsGroup(rows = listOf({
        ChoiceRow(
            t.avChannels,
            listOf(
                ChannelLayout.AUTO to t.avAuto,
                ChannelLayout.STEREO to "Stereo",
                ChannelLayout.SURROUND_5_1 to "5.1",
                ChannelLayout.SURROUND_7_1 to "7.1",
            ),
            opts.channels,
        ) { v -> change { it.copy(channels = v) } }
    }))

    InfoText(t.avVideo)
    SettingsGroup(rows = listOf(
        {
            ChoiceRow(
                t.avDeinterlace,
                listOf(DeinterlaceMode.AUTO to t.avAuto, DeinterlaceMode.ON to t.avOn, DeinterlaceMode.OFF to t.avOff),
                opts.deinterlace,
            ) { v -> change { it.copy(deinterlace = v) } }
        },
        {
            ChoiceRow(
                t.avToneMapping,
                listOf(
                    ToneMappingMode.AUTO to t.avAuto,
                    ToneMappingMode.BT2390 to "bt.2390",
                    ToneMappingMode.HABLE to "hable",
                    ToneMappingMode.MOBIUS to "mobius",
                ),
                opts.toneMapping,
            ) { v -> change { it.copy(toneMapping = v) } }
        },
    ))
    SettingsGroup(footnote = t.avHdrHintInfo, rows = listOf({
        GlassToggleRow(t.avHdrHint, opts.hdrOutputHint, { v -> change { it.copy(hdrOutputHint = v) } })
    }))

    InfoText(t.avSubtitles)
    SettingsGroup(rows = listOf(
        {
            StepperRow(t.avSubPos, opts.subtitlePosition.toFloat(), 0f..100f, "${opts.subtitlePosition} %", steps = 19) { v ->
                change { it.copy(subtitlePosition = v.roundToInt()) }
            }
        },
        {
            ChoiceRow(
                t.avSubColor,
                listOf(
                    null to t.avColorDefault,
                    "#FFFFFF" to t.avColorWhite,
                    "#FFFF00" to t.avColorYellow,
                    "#00FF00" to t.avColorGreen,
                    "#00FFFF" to t.avColorCyan,
                ),
                opts.subtitleColor,
            ) { v -> change { it.copy(subtitleColor = v) } }
        },
        {
            ChoiceRow(
                t.avCodepage,
                CODEPAGES.map { it to (it ?: t.avAuto) },
                opts.subtitleCodepage,
            ) { v -> change { it.copy(subtitleCodepage = v) } }
        },
        { GlassToggleRow(t.avForcedOnly, opts.subtitleForcedOnly, { v -> change { it.copy(subtitleForcedOnly = v) } }) },
    ))
    InfoText(t.avForcedInfo)
}
