package com.c0replayer.desktop.ui

// Texte der Systemdiagnose und des Wiedergabe-Info-Overlays.
val Texts.diagTitle get() = t("Systemdiagnose", "System diagnostics")
val Texts.diagSummary get() = t(
    "Codecs, Decoder, Protokolle und Systemdaten für Support und Fehlersuche",
    "Codecs, decoders, protocols and system data for support and troubleshooting",
)
val Texts.diagLoading get() = t("libmpv wird abgefragt …", "Querying libmpv …")
val Texts.diagRefresh get() = t("Neu abfragen", "Refresh")
val Texts.diagBack get() = t("Zurück zur Wiedergabe", "Back to playback")
val Texts.diagSearch get() = t("Suchen …", "Search …")
val Texts.diagExportText get() = t("Als Text speichern", "Save as text")
val Texts.diagExportJson get() = t("Als JSON speichern", "Save as JSON")
val Texts.diagCopy get() = t("In Zwischenablage kopieren", "Copy to clipboard")
val Texts.diagCopied get() = t("Bericht in die Zwischenablage kopiert.", "Report copied to clipboard.")
val Texts.diagSaved get() = t("Bericht gespeichert.", "Report saved.")
val Texts.diagSaveFailed get() = t("Bericht konnte nicht gespeichert werden.", "Report could not be saved.")
val Texts.diagExportDialog get() = t("Diagnosebericht speichern", "Save diagnostics report")
val Texts.diagPrivacyNote get() = t(
    "Der Export enthält keine Quellen-URLs, Zugangsdaten, Benutzer- oder Hostnamen; Home-Pfade werden durch ~ ersetzt.",
    "The export contains no source URLs, credentials, user or host names; home paths are replaced by ~.",
)
fun Texts.diagCount(n: Int) = t("$n Einträge", "$n entries")
fun Texts.diagMore(n: Int) = t("… und $n weitere (Suche nutzen)", "… and $n more (use search)")

val Texts.statsTitle get() = t("Wiedergabe-Info (I)", "Playback info (I)")
val Texts.statsCodec get() = t("Codec", "Codec")
val Texts.statsResolution get() = t("Auflösung", "Resolution")
val Texts.statsFps get() = t("Bildrate", "Frame rate")
val Texts.statsBitrate get() = t("Bitrate", "Bitrate")
val Texts.statsHwdec get() = t("Hardware-Decoder", "Hardware decoder")
val Texts.statsBuffer get() = t("Puffer", "Buffer")
val Texts.statsDrops get() = t("Verworfene Bilder", "Dropped frames")
val Texts.statsRender get() = t("Render-Modus", "Render mode")
