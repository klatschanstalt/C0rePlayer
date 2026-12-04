package com.c0replayer.desktop.ui

// Einstellungs-Texte; Formulierungen 1:1 aus feature/settings (strings.xml DE/EN).
val Texts.stGroupGeneral get() = t("Allgemein", "General")
val Texts.stGroupProfiles get() = t("Profile & Jugendschutz", "Profiles & parental controls")
val Texts.stGroupIntegrations get() = t("Integrationen", "Integrations")
val Texts.stGroupStorage get() = t("Speicher", "Storage")
val Texts.stGroupInfo get() = t("Info", "Info")
val Texts.stSectionEpgSync get() = t("TV-Guide & Abgleich", "TV guide & sync")
val Texts.stSectionAppearance get() = t("Darstellung", "Appearance")
val Texts.stSectionPlayback get() = t("Wiedergabe", "Playback")
val Texts.stSectionSubtitles get() = t("Untertitel", "Subtitles")
val Texts.stSectionAdvanced get() = t("Erweitert", "Advanced")
val Texts.stSectionParental get() = t("Kindersicherung", "Parental controls")
val Texts.stSectionProfiles get() = t("Profile", "Profiles")
val Texts.stSectionServices get() = t("Dienste (optional, kostenlos)", "Services (optional, free)")
val Texts.stSectionStorage get() = t("Speicher & Cache", "Storage & cache")
val Texts.stSectionAbout get() = t("Diagnose & Über", "Diagnostics & about")
val Texts.stBack get() = t("Zurück", "Back")
val Texts.stSave get() = t("Speichern", "Save")
val Texts.stVersion get() = t("App-Version", "App version")

val Texts.stBackgroundSync get() = t("Quellen & TV-Guide im Hintergrund aktualisieren", "Update sources & TV guide in the background")
val Texts.stSyncOff get() = t("Aus", "Off")
fun Texts.stEveryHours(hours: Long) = if (hours == 1L) t("Jede Stunde", "Every hour") else t("Alle $hours Stunden", "Every $hours hours")
val Texts.stEpgOffset get() = t("Globaler EPG-Zeitversatz", "Global EPG time offset")
val Texts.stEpgKeep get() = t("EPG aufbewahren", "Keep EPG")
fun Texts.stDays(n: Int) = if (n == 1) t("1 Tag", "1 day") else t("$n Tage", "$n days")
val Texts.stReminders get() = t("Sendungs-Erinnerungen", "Programme reminders")
val Texts.stRemindersSummary get() = t("Benachrichtigung vor Beginn vorgemerkter Sendungen", "Notification before bookmarked programmes start")
val Texts.stReminderLead get() = t("Vorlaufzeit", "Lead time")
fun Texts.stMinutes(n: Int) = "$n min"
fun Texts.stSeconds(n: Int) = "$n s"
fun Texts.stPercent(n: Int) = "$n %"

val Texts.stTheme get() = t("Design", "Theme")
val Texts.stThemeSystem get() = t("System", "System")
val Texts.stThemeLight get() = t("Hell", "Light")
val Texts.stThemeDark get() = t("Dunkel", "Dark")
val Texts.stThemeOled get() = "OLED"
val Texts.stGlass get() = t("Glaseffekte", "Glass effects")
val Texts.stGlassSummary get() = t(
    "Hintergrundunschärfe für Leisten und Overlays; schwache Geräte nutzen automatisch eine deckende Fläche",
    "Background blur for bars and overlays; weak devices automatically use a solid surface",
)

val Texts.stSeekStep get() = t("Spulschritt", "Seek step")
val Texts.stPreferredAudio get() = t("Bevorzugte Tonspur (z. B. de)", "Preferred audio track (e.g. en)")
val Texts.stPreferredSubtitles get() = t("Bevorzugte Untertitel (z. B. de)", "Preferred subtitles (e.g. en)")
val Texts.stSmartReconnect get() = t("Smart Reconnect", "Smart Reconnect")
val Texts.stSmartReconnectSummary get() = t(
    "Live-Streams bei Verbindungsabbrüchen automatisch neu verbinden",
    "Automatically reconnect live streams after connection drops",
)
val Texts.stMaxReconnects get() = t("Max. Reconnect-Versuche", "Max. reconnect attempts")

val Texts.stSubtitlesEnabled get() = t("Untertitel standardmäßig zeigen", "Show subtitles by default")
val Texts.stSubtitlesEnabledSummary get() = t("Untertitel automatisch einschalten, wenn vorhanden", "Turn on subtitles automatically when available")
val Texts.stSubtitleSize get() = t("Textgröße", "Text size")
val Texts.stSubtitleBackground get() = t("Hintergrund", "Background")
val Texts.stSubtitleBgNone get() = t("Keiner", "None")
val Texts.stSubtitleBgSemi get() = t("Halbtransparent", "Semi-transparent")
val Texts.stSubtitleBgSolid get() = t("Deckend", "Solid")
val Texts.stSubtitleOutline get() = t("Kontur", "Outline")
val Texts.stSubtitleOutlineSummary get() = t("Dunkler Rand um die Buchstaben für bessere Lesbarkeit", "Dark edge around the letters for better readability")

val Texts.stExpertMode get() = t("Expertenmodus", "Expert mode")
val Texts.stExpertModeSummary get() = t(
    "Fortgeschrittene Wiedergabe-Optionen und den User-Agent von Quellen anzeigen",
    "Show advanced playback options and the user agent of sources",
)
val Texts.stExpertHint get() = t(
    "Die Standardwerte passen für die meisten Geräte. Ändere erweiterte Optionen nur bei Wiedergabeproblemen.",
    "The defaults suit most devices. Only change advanced options if playback causes problems.",
)
val Texts.stDecoder get() = t("Decoder", "Decoder")
val Texts.stDecoderHwPreferred get() = t("Hardware bevorzugt", "Prefer hardware")
val Texts.stDecoderHwOnly get() = t("Nur Hardware", "Hardware only")
val Texts.stDecoderSwPreferred get() = t("Software bevorzugt", "Prefer software")
val Texts.stBuffer get() = t("Puffer (Sekunden)", "Buffer (seconds)")

val Texts.stOpenSubtitlesConfigured get() = t("Eigener API-Key hinterlegt", "Your own API key is stored")
val Texts.stOpenSubtitlesMissing get() = t("Eigenen kostenlosen API-Key eintragen", "Enter your own free API key")
val Texts.stOpenSubtitlesHint get() = t(
    "Lege kostenlos einen Account und einen API-Consumer auf opensubtitles.com an und trage deinen eigenen Key ein. Benutzername/Passwort sind nur für Downloads nötig.",
    "Create a free account and an API consumer on opensubtitles.com and enter your own key. Username/password are only required for downloads.",
)
val Texts.stOpenSubtitlesKey get() = t("API-Key", "API key")
val Texts.stOpenSubtitlesUser get() = t("Benutzername (optional)", "Username (optional)")
val Texts.stOpenSubtitlesPassword get() = t("Passwort (optional)", "Password (optional)")
val Texts.stCredentialsClearHint get() = t("Leer speichern entfernt die hinterlegten Daten.", "Saving empty fields removes the stored data.")
val Texts.stMsgOpenSubtitlesRemoved get() = t("OpenSubtitles-Zugang entfernt", "OpenSubtitles access removed")
val Texts.stMsgOpenSubtitlesSaved get() = t("OpenSubtitles-Zugang gespeichert", "OpenSubtitles access saved")
val Texts.stTraktConnected get() = t("Verbunden – Fortschritt wird synchronisiert", "Connected – progress is being synced")
val Texts.stTraktConfigured get() = t("App-Daten hinterlegt, noch nicht verbunden", "App data stored, not connected yet")
val Texts.stTraktMissing get() = t("Eigene Trakt-App (Client-ID/Secret) eintragen", "Enter your own Trakt app (client ID/secret)")
val Texts.stTraktSetupHint get() = t(
    "Erstelle unter trakt.tv/oauth/applications eine eigene App (Redirect-URI: urn:ietf:wg:oauth:2.0:oob) und trage Client-ID und Secret ein.",
    "Create your own app at trakt.tv/oauth/applications (redirect URI: urn:ietf:wg:oauth:2.0:oob) and enter the client ID and secret.",
)
val Texts.stTraktClientId get() = t("Client-ID", "Client ID")
val Texts.stTraktClientSecret get() = t("Client-Secret", "Client secret")
val Texts.stTraktSaveClient get() = t("App-Daten speichern", "Save app data")
val Texts.stMsgTraktClientSaved get() = t("Trakt-App-Daten gespeichert", "Trakt app data saved")

val Texts.stOfflineDownloads get() = t("Offline-Downloads", "Offline downloads")
val Texts.stOfflineDownloadsSummary get() = t("Heruntergeladene Filme und Episoden verwalten", "Manage downloaded movies and episodes")
val Texts.stDownloadsFolder get() = t("Download-Ordner öffnen", "Open downloads folder")
val Texts.stClearImageCache get() = t("Bild-Cache leeren", "Clear image cache")
val Texts.stClearImageCacheSummary get() = t("Senderlogos und Poster neu laden", "Reload channel logos and posters")
val Texts.stClearEpg get() = t("EPG-Daten löschen", "Delete EPG data")
val Texts.stClearEpgSummary get() = t("Programmdaten werden beim nächsten Sync neu geladen", "Programme data will be reloaded on the next sync")
val Texts.stMsgImageCacheCleared get() = t("Bild-Cache geleert", "Image cache cleared")
val Texts.stMsgEpgCleared get() = t(
    "EPG-Daten gelöscht – sie werden bei der nächsten Synchronisierung neu geladen",
    "EPG data deleted – it will be reloaded on the next sync",
)
