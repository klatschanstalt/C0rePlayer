package com.c0replayer.desktop

import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.desktop.mpv.ChannelLayout
import com.c0replayer.desktop.mpv.DeinterlaceMode
import com.c0replayer.desktop.mpv.DesktopPlaybackOptions
import com.c0replayer.desktop.mpv.LIVE_OPTION_DEFAULTS
import com.c0replayer.desktop.mpv.LoudnessNormalization
import com.c0replayer.desktop.mpv.MpvTrackParsing
import com.c0replayer.desktop.mpv.QualityProfile
import com.c0replayer.desktop.mpv.ToneMappingMode
import com.c0replayer.desktop.mpv.combineAudioFilters
import com.c0replayer.desktop.mpv.liveOptionsOf
import com.c0replayer.desktop.mpv.mergeMpvOptions
import com.c0replayer.desktop.mpv.toMpvOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPlaybackOptionsTest {
    private val base = PlayerSettings().toMpvOptions()

    @Test
    fun defaultsChangeNothing() {
        assertEquals(base, mergeMpvOptions(base, DesktopPlaybackOptions(), windows = true))
    }

    @Test
    fun passthroughListsSelectedCodecsInFixedOrder() {
        val o = mergeMpvOptions(base, DesktopPlaybackOptions(passthrough = setOf("truehd", "ac3", "dts-hd")), windows = false)
        assertEquals("ac3,dts-hd,truehd", o["audio-spdif"])
        assertFalse("audio-spdif" in mergeMpvOptions(base, DesktopPlaybackOptions(), windows = false))
    }

    @Test
    fun exclusiveModeOnlyOnWindows() {
        val on = DesktopPlaybackOptions(exclusiveMode = true)
        assertEquals("yes", mergeMpvOptions(base, on, windows = true)["audio-exclusive"])
        assertFalse("audio-exclusive" in mergeMpvOptions(base, on, windows = false))
    }

    @Test
    fun audioFiltersCombineWithNightMode() {
        val night = PlayerSettings(nightMode = true).toMpvOptions()
        val o = mergeMpvOptions(
            night,
            DesktopPlaybackOptions(normalization = LoudnessNormalization.LOUDNORM, dialogBoost = true),
            windows = false,
        )
        val parts = o.getValue("af").split(",")
        assertEquals(3, parts.size)
        assertTrue(parts[0].startsWith("lavfi=[equalizer"))
        assertTrue(parts[1].startsWith("lavfi=[loudnorm"))
        assertTrue(parts[2].startsWith("acompressor"))
        // Nur Normalisierung ohne Nachtmodus: kein Rest-Komma.
        val only = mergeMpvOptions(base, DesktopPlaybackOptions(normalization = LoudnessNormalization.DYNAUDNORM), windows = false)
        assertEquals(DesktopPlaybackOptions.DYNAUDNORM_FILTER, only["af"])
        assertNull(mergeMpvOptions(base, DesktopPlaybackOptions(), windows = false)["af"])
        assertNull(combineAudioFilters(null, " "))
    }

    @Test
    fun explicitVideoAndAudioOptions() {
        val o = mergeMpvOptions(
            base,
            DesktopPlaybackOptions(
                channels = ChannelLayout.SURROUND_5_1,
                deinterlace = DeinterlaceMode.ON,
                toneMapping = ToneMappingMode.BT2390,
                hdrOutputHint = true,
                audioDevice = "alsa/hw",
                subtitlePosition = 90,
                subtitleColor = "#ffff00",
                subtitleCodepage = "cp1250",
                subtitleForcedOnly = true,
            ),
            windows = false,
        )
        assertEquals("5.1", o["audio-channels"])
        assertEquals("yes", o["deinterlace"])
        assertEquals("bt.2390", o["tone-mapping"])
        assertEquals("yes", o["target-colorspace-hint"])
        assertEquals("alsa/hw", o["audio-device"])
        assertEquals("90", o["sub-pos"])
        assertEquals("#FFFF00", o["sub-color"])
        assertEquals("cp1250", o["sub-codepage"])
        assertEquals("yes", o["sub-forced-events-only"])
        assertEquals("no", mergeMpvOptions(base, DesktopPlaybackOptions(deinterlace = DeinterlaceMode.OFF), windows = false)["deinterlace"])
    }

    @Test
    fun invalidSubtitleColorIsIgnored() {
        val o = mergeMpvOptions(base, DesktopPlaybackOptions(subtitleColor = "red", subtitleCodepage = "auto"), windows = false)
        assertFalse("sub-color" in o)
        assertFalse("sub-codepage" in o)
    }

    @Test
    fun profilesSetDefinedOptions() {
        fun merged(p: QualityProfile) = mergeMpvOptions(base, DesktopPlaybackOptions(profile = p), windows = false)
        assertEquals(base, merged(QualityProfile.AUTO))
        assertEquals("ewa_lanczossharp", merged(QualityProfile.MAX_QUALITY)["scale"])
        assertEquals("audio", merged(QualityProfile.LIVE_SPORT)["video-sync"])
        assertEquals("6", merged(QualityProfile.LIVE_SPORT)["cache-secs"])
        assertEquals("bilinear", merged(QualityProfile.POWER_SAVING)["scale"])
        assertEquals("auto-safe", merged(QualityProfile.POWER_SAVING)["hwdec"])
        val compat = merged(QualityProfile.COMPATIBILITY)
        assertEquals("no", compat["hwdec"])
        assertEquals("gpu", compat["vo"])
        assertEquals("no", compat["interpolation"])
    }

    @Test
    fun userChoicesBeatProfile() {
        // Software-Decoder explizit gewählt: Energiespar-Profil darf hwdec nicht wieder einschalten.
        val soft = PlayerSettings(decoderMode = DecoderMode.SOFTWARE_PREFERRED).toMpvOptions()
        assertEquals("no", mergeMpvOptions(soft, DesktopPlaybackOptions(profile = QualityProfile.POWER_SAVING), windows = false)["hwdec"])
        // Gewähltes Live-Profil gilt auch bei aktivem „Bildrate anpassen“ (geringe Latenz).
        val rate = PlayerSettings(frameRateMode = FrameRateMode.ALWAYS).toMpvOptions()
        val live = mergeMpvOptions(rate, DesktopPlaybackOptions(profile = QualityProfile.LIVE_SPORT), windows = false)
        assertEquals("audio", live["video-sync"])
        assertEquals("no", live["interpolation"])
        // Auto lässt „Bildrate anpassen“ unverändert.
        assertEquals("display-resample", mergeMpvOptions(rate, DesktopPlaybackOptions(), windows = false)["video-sync"])
        // Explizites Deinterlacing/Tone-Mapping gilt unabhängig vom Profil.
        val o = mergeMpvOptions(base, DesktopPlaybackOptions(profile = QualityProfile.CINEMA, deinterlace = DeinterlaceMode.ON), windows = false)
        assertEquals("yes", o["deinterlace"])
        assertEquals("spline36", o["scale"])
    }

    @Test
    fun liveOptionsFillDefaultsForMissingKeys() {
        val live = liveOptionsOf(mapOf("deinterlace" to "yes"))
        assertEquals(LIVE_OPTION_DEFAULTS.keys, live.keys)
        assertEquals("yes", live["deinterlace"])
        assertEquals("", live["af"])
        assertFalse("hwdec" in live)
        assertFalse("vo" in live)
    }

    @Test
    fun parsesTrackList() {
        val json = """[
            {"id":1,"type":"video","codec":"h264","default":true,"selected":true},
            {"id":1,"type":"audio","lang":"ger","title":"Stereo","codec":"aac","default":true,"selected":true,"forced":false},
            {"id":2,"type":"audio","lang":"eng","codec":"eac3","selected":false},
            {"id":1,"type":"sub","lang":"eng","title":"SDH","codec":"subrip","forced":true,"external":true,"selected":false},
            {"type":"sub"}, 42
        ]"""
        val tracks = MpvTrackParsing.parseTrackList(json)
        assertEquals(4, tracks.size)
        val audio = tracks.filter { it.type == "audio" }
        assertEquals(2, audio.size)
        assertTrue(audio[0].selected && audio[0].default)
        val sub = tracks.single { it.type == "sub" }
        assertTrue(sub.forced && sub.external)
        assertEquals("ENG – SDH (subrip · forced, extern)", sub.label("forced", "default", "extern"))
        assertEquals("ENG (eac3)", audio[1].label("f", "d", "e"))
    }

    @Test
    fun trackListToleratesGarbage() {
        assertTrue(MpvTrackParsing.parseTrackList(null).isEmpty())
        assertTrue(MpvTrackParsing.parseTrackList("not json").isEmpty())
        assertTrue(MpvTrackParsing.parseTrackList("{}").isEmpty())
    }

    @Test
    fun parsesAudioDeviceListAndKeepsAutoFirst() {
        val json = """[{"name":"alsa/hw:0","description":"Built-in"},{"name":"auto","description":"Autoselect device"},{"name":"x"}]"""
        val devices = MpvTrackParsing.parseAudioDevices(json)
        assertEquals(listOf("auto", "alsa/hw:0", "x"), devices.map { it.name })
        assertEquals("Built-in", devices[1].description)
        assertEquals("x", devices[2].description)
        assertEquals(listOf("auto"), MpvTrackParsing.parseAudioDevices("broken").map { it.name })
    }
}
