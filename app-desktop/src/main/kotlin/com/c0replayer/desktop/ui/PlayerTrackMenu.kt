package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassRadioRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.MpvTrack
import com.c0replayer.desktop.mpv.MpvTrackParsing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.io.File
import java.util.Locale

private val SUBTITLE_EXTENSIONS = setOf("srt", "ass", "ssa", "sub", "vtt", "sup", "idx", "smi")
private const val SUB_DELAY_STEP = 0.1

/**
 * Track-Menü im Player: Ton- und Untertitelspuren aus mpvs `track-list` (Sprache, Titel, Codec, forced, default),
 * externe Untertiteldatei (`sub-add`) und Untertitel-Versatz (`sub-delay`). mpv-Abfragen laufen auf IO-Threads.
 */
@Composable
internal fun PlayerTrackMenu(player: MpvPlayer, texts: Texts, onDismiss: () -> Unit) {
    var tracks by remember { mutableStateOf<List<MpvTrack>>(emptyList()) }
    var delay by remember { mutableStateOf(0.0) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        withContext(Dispatchers.IO) {
            val list = MpvTrackParsing.parseTrackList(player.getProperty("track-list"))
            val d = player.getProperty("sub-delay")?.toDoubleOrNull() ?: 0.0
            tracks = list
            delay = d
        }
    }
    fun label(track: MpvTrack) = track.label(texts.avTrackForced, texts.avTrackDefault, texts.avTrackExternal)
    val audio = tracks.filter { it.type == "audio" }
    val subs = tracks.filter { it.type == "sub" }

    Column(Modifier.fillMaxWidth().padding(vertical = C0reTheme.spacing.s), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
            Column(Modifier.weight(1f).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                Text(texts.avTracksAudio, style = MaterialTheme.typography.titleSmall)
                if (audio.isEmpty()) Text(texts.avTracksNone, style = MaterialTheme.typography.bodySmall)
                audio.forEach { track ->
                    GlassRadioRow(label = label(track), selected = track.selected, onClick = {
                        player.selectTrack("aid", track.id)
                        refresh++
                    })
                }
            }
            Column(Modifier.weight(1f).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                Text(texts.avTracksSubs, style = MaterialTheme.typography.titleSmall)
                GlassRadioRow(label = texts.avTrackNone, selected = subs.none { it.selected }, onClick = {
                    player.selectTrack("sid", null)
                    refresh++
                })
                subs.forEach { track ->
                    GlassRadioRow(label = label(track), selected = track.selected, onClick = {
                        player.selectTrack("sid", track.id)
                        refresh++
                    })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
            GlassButton(onClick = {
                val dialog = FileDialog(null as java.awt.Frame?, texts.avLoadSubFile, FileDialog.LOAD)
                dialog.setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase(Locale.ROOT) in SUBTITLE_EXTENSIONS }
                dialog.isVisible = true
                val file = dialog.file
                val dir = dialog.directory
                if (file != null && dir != null) {
                    player.addSubtitleFile(File(dir, file).path)
                    refresh++
                }
            }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Subtitles) { Text(texts.avLoadSubFile) }
            GlassButton(onClick = { player.adjustSubtitleDelay(-SUB_DELAY_STEP); refresh++ }, style = GlassButtonStyle.Ghost) { Text(texts.t("−0,1 s", "−0.1 s")) }
            Text(
                "${texts.avSubDelay}: ${"%+.1f".format(Locale.ROOT, delay)} s",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = C0reTheme.spacing.s),
            )
            GlassButton(onClick = { player.adjustSubtitleDelay(SUB_DELAY_STEP); refresh++ }, style = GlassButtonStyle.Ghost) { Text(texts.t("+0,1 s", "+0.1 s")) }
            GlassButton(onClick = { player.resetSubtitleDelay(); refresh++ }, style = GlassButtonStyle.Ghost) { Text("0") }
            GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(texts.avClose) }
        }
    }
}
