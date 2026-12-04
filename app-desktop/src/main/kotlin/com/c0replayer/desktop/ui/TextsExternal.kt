package com.c0replayer.desktop.ui

// Texte der Übergabe an externe Player (Einstellungen -> Wiedergabe und Einwilligungsdialog).
val Texts.extTitle get() = t("Externe Player", "External players")
val Texts.extSummary get() = t(
    "Streams auf Wunsch in VLC, mpv und anderen Playern öffnen",
    "Open streams in VLC, mpv and other players on request",
)
val Texts.extBack get() = t("Zurück zur Wiedergabe", "Back to playback")
val Texts.extDetected get() = t("Erkannte Player", "Detected players")
val Texts.extNone get() = t("Kein externer Player gefunden.", "No external player found.")
val Texts.extScanning get() = t("Player werden gesucht …", "Searching for players …")
val Texts.extRescan get() = t("Erneut suchen", "Scan again")
val Texts.extDefaultHint get() = t(
    "Der gewählte Player wird für „In externem Player öffnen“ verwendet.",
    "The selected player is used for \"Open in external player\".",
)
val Texts.extAddCustom get() = t("Eigenen Player hinzufügen", "Add custom player")
val Texts.extChooseExecutable get() = t("Ausführbare Datei wählen", "Choose executable")
val Texts.extCustomInvalid get() = t("Keine ausführbare Datei gewählt.", "Not an executable file.")
val Texts.extRemove get() = t("Entfernen", "Remove")
val Texts.extOfferOnError get() = t(
    "Bei nicht abspielbaren Streams externen Player anbieten",
    "Offer external player for streams that cannot be played",
)
val Texts.extOfferOnErrorHint get() = t(
    "Aus: es wird nie automatisch etwas übergeben. Jede Übergabe erfordert Ihre Einwilligung.",
    "Off by default. Nothing is handed over automatically; every handover needs your consent.",
)
val Texts.extCancel get() = t("Abbrechen", "Cancel")
fun Texts.extConsentTitle(player: String) = t("In $player öffnen?", "Open in $player?")
val Texts.extConsentText get() = t(
    "Die Stream-Adresse wird an das externe Programm übergeben. Dessen Datenschutz und Protokollierung liegen außerhalb von C0rePlayer.",
    "The stream address is passed to the external program. Its privacy and logging behaviour is outside C0rePlayer.",
)
val Texts.extConsentCredentials get() = t(
    "Achtung: Die Adresse enthält Zugangsdaten. Der externe Player sieht sie und protokolliert sie eventuell.",
    "Warning: the address contains credentials. The external player can see them and may log them.",
)
val Texts.extConsentDontAsk get() = t("Für diese Sitzung nicht mehr fragen", "Don't ask again this session")
val Texts.extConsentOpen get() = t("Öffnen", "Open")
val Texts.extStartFailed get() = t("Externer Player konnte nicht gestartet werden.", "External player could not be started.")
val Texts.extOpenExternal get() = t("In externem Player öffnen", "Open in external player")
