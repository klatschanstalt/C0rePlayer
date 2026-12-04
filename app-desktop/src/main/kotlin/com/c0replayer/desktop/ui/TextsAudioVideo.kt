package com.c0replayer.desktop.ui

import com.c0replayer.desktop.mpv.QualityProfile

// Audio, Bild, Untertitel und Qualitätsprofile (Desktop).
val Texts.avTitle get() = t("Audio, Bild & Untertitel", "Audio, picture & subtitles")
val Texts.avSummary get() = t(
    "Audioausgabe, Passthrough, Bildverarbeitung, Untertitel und Qualitätsprofile",
    "Audio output, passthrough, picture processing, subtitles and quality profiles",
)
val Texts.avProfile get() = t("Qualitätsprofil", "Quality profile")
val Texts.avProfileHint get() = t(
    "Ein Profil setzt eine feste Optionsmenge. Einstellungen unten, die nicht auf „Auto“ stehen, haben Vorrang vor dem Profil.",
    "A profile applies a fixed set of options. Settings below that are not on “Auto” take precedence over the profile.",
)
fun Texts.avProfileName(p: QualityProfile): String = when (p) {
    QualityProfile.AUTO -> t("Auto", "Auto")
    QualityProfile.MAX_QUALITY -> t("Maximale Qualität", "Maximum quality")
    QualityProfile.CINEMA -> t("Kino", "Cinema")
    QualityProfile.LIVE_SPORT -> t("Live/Sport (geringe Latenz)", "Live/sport (low latency)")
    QualityProfile.POWER_SAVING -> t("Energiesparen", "Power saving")
    QualityProfile.COMPATIBILITY -> t("Kompatibilität", "Compatibility")
}
val Texts.avAudio get() = t("Audio", "Audio")
val Texts.avDevice get() = t("Audio-Gerät", "Audio device")
val Texts.avDeviceLoading get() = t("Geräte werden gesucht …", "Searching for devices …")
val Texts.avDeviceHint get() = t(
    "Wird beim nächsten Start der Wiedergabe bzw. sofort in laufenden Playern übernommen. Fehlt das gewählte Gerät, bleibt der Ton stumm – dann „Auto“ wählen.",
    "Applied immediately in running players and on the next playback start. If the selected device is missing, audio stays silent – choose “Auto” then.",
)
val Texts.avPassthrough get() = t("Passthrough (S/PDIF/HDMI)", "Passthrough (S/PDIF/HDMI)")
val Texts.avPassthroughHint get() = t(
    "Nur mit AVR/HDMI-Empfänger. Bei aktivem Passthrough sind Lautstärke, Normalisierung und Nachtmodus wirkungslos.",
    "Only with an AVR/HDMI receiver. With passthrough active, volume, normalisation and night mode have no effect.",
)
val Texts.avExclusive get() = t("Exklusiver Modus (WASAPI)", "Exclusive mode (WASAPI)")
val Texts.avExclusiveHint get() = t("Nur Windows. Gibt das Gerät exklusiv an C0rePlayer.", "Windows only. Gives C0rePlayer exclusive access to the device.")
val Texts.avNormalization get() = t("Lautstärke-Normalisierung", "Loudness normalisation")
val Texts.avNormOff get() = t("Aus", "Off")
val Texts.avNormDyn get() = "dynaudnorm"
val Texts.avNormLoud get() = "loudnorm"
val Texts.avDialog get() = t("Dialog-Verstärkung", "Dialogue boost")
val Texts.avDialogHint get() = t(
    "Hebt das Sprachband (ca. 2,5 kHz, +4 dB) an; unabhängig vom Kanal-Layout.",
    "Raises the speech band (about 2.5 kHz, +4 dB); independent of the channel layout.",
)
val Texts.avChannels get() = t("Kanal-Layout / Downmix", "Channel layout / downmix")
val Texts.avAuto get() = t("Auto", "Auto")
val Texts.avVideo get() = t("Bild", "Picture")
val Texts.avDeinterlace get() = t("Deinterlacing", "Deinterlacing")
val Texts.avOn get() = t("An", "On")
val Texts.avOff get() = t("Aus", "Off")
val Texts.avToneMapping get() = t("Tone-Mapping (HDR → SDR)", "Tone mapping (HDR → SDR)")
val Texts.avHdrHint get() = t("HDR-Ausgabe melden (target-colorspace-hint)", "Signal HDR output (target-colorspace-hint)")
val Texts.avHdrHintInfo get() = t(
    "Hardwareabhängig und nicht verifiziert; wirkt nur mit nativer GPU-Ausgabe und HDR-fähigem Bildschirm.",
    "Hardware dependent and unverified; only effective with native GPU output and an HDR-capable display.",
)
val Texts.avSubtitles get() = t("Untertitel", "Subtitles")
val Texts.avSubPos get() = t("Untertitel-Position", "Subtitle position")
val Texts.avSubColor get() = t("Untertitel-Farbe", "Subtitle colour")
val Texts.avColorDefault get() = t("Standard", "Default")
val Texts.avColorWhite get() = t("Weiß", "White")
val Texts.avColorYellow get() = t("Gelb", "Yellow")
val Texts.avColorGreen get() = t("Grün", "Green")
val Texts.avColorCyan get() = t("Cyan", "Cyan")
val Texts.avCodepage get() = t("Kodierung externer Untertitel", "External subtitle encoding")
val Texts.avForcedOnly get() = t("Nur erzwungene Untertitel (forced)", "Forced subtitles only")
val Texts.avForcedInfo get() = t(
    "Setzt sub-forced-events-only: zeigt nur als „forced“ markierte Ereignisse (z. B. fremdsprachige Passagen). Größe, Hintergrund und Umriss stehen unter „Untertitel“.",
    "Sets sub-forced-events-only: shows only events marked “forced” (e.g. foreign-language passages). Size, background and outline are under “Subtitles”.",
)

// Spur-Menü im Player.
val Texts.avTracksAudio get() = t("Tonspur", "Audio track")
val Texts.avTracksSubs get() = t("Untertitel", "Subtitles")
val Texts.avTrackNone get() = t("Aus", "Off")
val Texts.avTrackForced get() = t("erzwungen", "forced")
val Texts.avTrackDefault get() = t("Standard", "default")
val Texts.avTrackExternal get() = t("extern", "external")
val Texts.avLoadSubFile get() = t("Untertiteldatei laden …", "Load subtitle file …")
val Texts.avSubDelay get() = t("Versatz", "Delay")
val Texts.avTracksButton get() = t("Spuren", "Tracks")
val Texts.avTracksNone get() = t("Keine Spuren verfügbar", "No tracks available")
val Texts.avClose get() = t("Schließen", "Close")
