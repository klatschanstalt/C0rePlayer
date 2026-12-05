package com.c0replayer.desktop.ui

val Texts.miniPlayer: String get() = t("Miniplayer", "Mini player")
val Texts.expand: String get() = t("Vergrößern", "Expand")
val Texts.multiView: String get() = t("Multi-View", "Multi-view")
val Texts.multiViewHint: String
    get() = t(
        "Klick: Ton wählen · Doppelklick oder Enter: maximieren · 1–4: Kachel wählen · Esc: zurück",
        "Click: pick audio · double-click or Enter: maximise · 1–4: select tile · Esc: back",
    )
val Texts.addChannel: String get() = t("Sender hinzufügen", "Add channel")
val Texts.replaceChannel: String get() = t("Sender ersetzen", "Replace channel")
val Texts.removeChannel: String get() = t("Entfernen", "Remove")
val Texts.chooseChannel: String get() = t("Sender wählen", "Choose channel")
val Texts.noChannelsFound: String get() = t("Keine Sender gefunden.", "No channels found.")
val Texts.castTitle: String get() = t("Auf Gerät übertragen", "Cast to device")
val Texts.castButton: String get() = "Cast"
val Texts.castSearching: String get() = t("Suche Cast-Geräte im lokalen Netz …", "Searching for Cast devices on the local network …")
val Texts.castNoDevices: String get() = t("Keine Geräte gefunden.", "No devices found.")
val Texts.castReachableHint: String
    get() = t(
        "Hinweis: Das Cast-Gerät lädt den Stream selbst. Die Stream-Adresse muss für das Gerät erreichbar sein (gleiches Netz, kein lokaler Zugang nur für diesen PC).",
        "Note: the Cast device fetches the stream itself. The stream address must be reachable from the device (same network, not local to this PC only).",
    )
val Texts.castConnectedTo: String get() = t("Verbunden mit", "Connected to")
val Texts.castStop: String get() = t("Übertragung beenden", "Stop casting")
val Texts.castFailed: String get() = t("Cast fehlgeschlagen", "Cast failed")
val Texts.castRescan: String get() = t("Erneut suchen", "Search again")
val Texts.multiViewResolveFailed: String get() = t("Stream konnte nicht aufgelöst werden.", "Stream could not be resolved.")
val Texts.castRelayNoLan: String
    get() = t(
        "Dieser Stream braucht besondere Anfrage-Header; dafür ist eine LAN-/WLAN-Verbindung dieses PCs nötig, es wurde aber keine gefunden.",
        "This stream needs special request headers; that requires a LAN/Wi-Fi connection on this PC, but none was found.",
    )
val Texts.castRelayFirewall: String
    get() = t(
        "Das Cast-Gerät erreicht den PC nicht. Bitte in der Firewall eingehende Verbindungen für C0rePlayer im privaten Netzwerk erlauben.",
        "The Cast device cannot reach this PC. Please allow incoming connections for C0rePlayer on the private network in your firewall.",
    )
