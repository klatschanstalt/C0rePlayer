package com.c0replayer.desktop.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.desktop.mpv.MpvPlayer

/**
 * Sitzungszustand der Player-Menüs (Geschwindigkeit, Bildmodus, Audio-Versatz, Sleep-Timer). Reine Zustandsklasse;
 * die mpv-Eigenschaften werden über [apply] bzw. die set-Funktionen geschrieben (mpv-Aufrufe sind nicht blockierend
 * für Setter, Abfragen laufen im Aufrufer auf IO).
 */
class PlayerSession {
    var speed by mutableStateOf(SpeedLogic.DEFAULT)
        private set
    var zoom by mutableStateOf(ZoomMode.FIT)
        private set

    /** Vom Nutzer gesetzter Audio-Versatz; `null` = Standard aus den Einstellungen (mpv-Startwert). */
    var audioDelayOverrideMs by mutableStateOf<Int?>(null)
        private set
    /** Audio-Versatz aus den Einstellungen (mpv-Startwert), solange kein Sitzungswert gesetzt ist. */
    var audioDelayBaseMs by mutableIntStateOf(0)
    var sleep by mutableStateOf(SleepTimerState())
    var menuOpen by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var qualityAuto by mutableStateOf(true)
    var previousChannelId by mutableStateOf<Long?>(null)
    var nowProgram by mutableStateOf<EpgProgram?>(null)
    var nextProgram by mutableStateOf<EpgProgram?>(null)

    /** Neuer Inhalt: Tempo/Bildmodus/Qualität zurücksetzen (Sleep-Timer und Audio-Versatz bleiben). */
    fun resetForNewContent() {
        speed = SpeedLogic.DEFAULT
        zoom = ZoomMode.FIT
        qualityAuto = true
    }

    /** Schreibt den Sitzungszustand in einen (neuen) Player. */
    fun apply(player: MpvPlayer, isLive: Boolean) {
        if (!isLive && speed != SpeedLogic.DEFAULT) player.setProperty("speed", SpeedLogic.toMpv(speed))
        if (zoom != ZoomMode.FIT) zoom.mpvOptions().forEach { (k, v) -> player.setProperty(k, v) }
        audioDelayOverrideMs?.let { player.setProperty("audio-delay", AudioDelayLogic.toMpvSeconds(it)) }
    }

    fun setSpeed(player: MpvPlayer, value: Double) {
        speed = value
        player.setProperty("speed", SpeedLogic.toMpv(value))
    }

    fun setZoom(player: MpvPlayer, mode: ZoomMode) {
        zoom = mode
        mode.mpvOptions().forEach { (k, v) -> player.setProperty(k, v) }
    }

    /** Setzt den Audio-Versatz absolut (auf −2000…+2000 ms begrenzt). */
    fun setAudioDelay(player: MpvPlayer, ms: Int) {
        val clamped = AudioDelayLogic.clamp(ms)
        audioDelayOverrideMs = clamped
        player.setProperty("audio-delay", AudioDelayLogic.toMpvSeconds(clamped))
    }
}

/** Alles, was die Steuerleiste zusätzlich zum Player braucht. */
internal class PlayerUi(
    val session: PlayerSession,
    val extras: PlayerExtras,
    val channels: List<Channel>,
    val onZap: (step: Int) -> Unit,
    val onRecall: () -> Unit,
    val onOpenExternal: (() -> Unit)?,
    val onToggleStats: () -> Unit,
) {
    val canZap: Boolean get() = extras.channel != null && extras.onPlayChannel != null && channels.size > 1
}
