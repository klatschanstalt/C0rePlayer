package com.c0replayer.desktop.ui

import java.util.Locale

/**
 * UI-Texte der Desktop-App (Deutsch bei deutscher Systemsprache, sonst Englisch). Feature-Pakete ergänzen eigene
 * Texte als Erweiterungen in eigenen Dateien (`val Texts.x get() = t("…", "…")`).
 */
class Texts(val de: Boolean = Locale.getDefault().language == "de") {
    fun t(german: String, english: String) = if (de) german else english

    val appTitle = "C0rePlayer"
    val navLive = t("Live-TV", "Live TV")
    val navMovies = t("Filme", "Movies")
    val navSeries = t("Serien", "Series")
    val navSearch = t("Suche", "Search")
    val navGuide = t("TV-Guide", "TV guide")
    val navSources = t("Quellen", "Sources")
    val navSettings = t("Einstellungen", "Settings")

    val emptyNoSources = t(
        "Noch keine Quelle. Füge unter „Quellen“ eine M3U-Playlist, Xtream, Plex, Jellyfin, Emby oder Stremio hinzu.",
        "No source yet. Add an M3U playlist, Xtream, Plex, Jellyfin, Emby or Stremio under “Sources”.",
    )
    val emptyCategory = t("Keine Einträge in dieser Kategorie.", "No entries in this category.")
    val allChannels = t("Alle Sender", "All channels")
    val favorites = t("Favoriten", "Favourites")
    val recentlyAdded = t("Neu hinzugefügt", "Recently added")
    val filter = t("Filtern …", "Filter …")
    val nowPlaying = t("Läuft gerade", "Now")
    val upNext = t("Danach", "Next")
    val noEpg = t("Kein Programm verfügbar", "No programme information")
    val addFavorite = t("Zu Favoriten", "Add to favourites")
    val removeFavorite = t("Aus Favoriten entfernen", "Remove from favourites")
    val play = t("Abspielen", "Play")
    val resume = t("Fortsetzen", "Resume")
    val back = t("Zurück", "Back")
    val season = t("Staffel", "Season")
    val episodesLoading = t("Episoden werden geladen …", "Loading episodes …")
    val episodesFailed = t("Episoden konnten nicht geladen werden.", "Episodes could not be loaded.")
    val searchHint = t("Sender, Sendungen, Filme und Serien durchsuchen", "Search channels, programmes, movies and series")
    val searchNothing = t("Keine Treffer.", "No results.")
    val channels = t("Sender", "Channels")
    val programs = t("Sendungen", "Programmes")

    val addSource = t("Quelle hinzufügen", "Add source")
    val editSource = t("Quelle bearbeiten", "Edit source")
    val sourceType = t("Typ", "Type")
    val sourceName = t("Name", "Name")
    val sourceUrl = t("Adresse (URL oder Datei)", "Address (URL or file)")
    val sourceUrlServer = t("Server-Adresse", "Server address")
    val username = t("Benutzername", "Username")
    val password = t("Passwort", "Password")
    val plexToken = t("Plex-Token", "Plex token")
    val epgUrl = t("EPG-URL (optional)", "EPG URL (optional)")
    val userAgent = t("User-Agent (optional)", "User agent (optional)")
    val chooseFile = t("Datei wählen …", "Choose file …")
    val testConnection = t("Verbindung testen", "Test connection")
    val connectionOk = t("Verbindung erfolgreich", "Connection successful")
    val connectionFailed = t("Verbindung fehlgeschlagen", "Connection failed")
    val save = t("Speichern", "Save")
    val cancel = t("Abbrechen", "Cancel")
    val delete = t("Löschen", "Delete")
    val syncNow = t("Jetzt abgleichen", "Sync now")
    val lastSynced = t("Zuletzt abgeglichen", "Last synced")
    val neverSynced = t("Noch nicht abgeglichen", "Not synced yet")
    val deleteConfirm = t("Quelle und alle Inhalte löschen?", "Delete source and all its content?")
    val passwordKept = t("Leer lassen, um das gespeicherte Passwort zu behalten", "Leave empty to keep the stored password")
    fun syncRunning(name: String, phase: String) = t("Gleiche „$name“ ab: $phase", "Syncing “$name”: $phase")
    fun syncDone(channels: Int, movies: Int, series: Int, programs: Int) = t(
        "Abgleich fertig: $channels Sender, $movies Filme, $series Serien, $programs Sendungen",
        "Sync finished: $channels channels, $movies movies, $series series, $programs programmes",
    )
    val phaseConnecting = t("Verbinden", "Connecting")
    val phaseChannels = t("Sender", "Channels")
    val phaseMovies = t("Filme", "Movies")
    val phaseSeries = t("Serien", "Series")
    val phaseEpg = t("EPG", "EPG")
    val phaseCleanup = t("Aufräumen", "Cleaning up")

    val renderMode = t("Video-Ausgabe", "Video output")
    val renderSoftware = t("Kompatibel (Software)", "Compatible (software)")
    val renderNative = t("Grafikkarte (empfohlen)", "Graphics card (recommended)")
    val renderHint = t(
        "„Grafikkarte“ nutzt die GPU (D3D11) und entlastet den Prozessor. „Kompatibel“ funktioniert überall und zeigt die Steuerung über dem Bild.",
        "“Graphics card” uses the GPU (D3D11) and reduces CPU load. “Compatible” works everywhere and shows controls on top of the picture.",
    )
    val privacy = t("Datenschutz", "Privacy")
    val about = t("Über", "About")
    val licenses = t("Open-Source-Lizenzen", "Open-source licenses")
    val licensesBack = t("Zurück zu „Über“", "Back to About")
    val licensesNote = t(
        "Hinweise zu Drittkomponenten (u. a. libmpv unter GPL, JNA, Kotlin, Compose) und die Lizenztexte. Exakte Versionen stehen in der SBOM des Releases.",
        "Notices for third-party components (including libmpv under GPL, JNA, Kotlin, Compose) and the license texts. Exact versions are listed in the release SBOM.",
    )
    val licensesMissing = t("Dieser Text ist in diesem Paket nicht enthalten.", "This text is not included in this package.")
    val aboutText = t(
        "C0rePlayer für Windows – kostenlos, ohne Werbung und ohne Tracking. Bring deine eigenen Inhalte mit.",
        "C0rePlayer for Windows – free, no ads, no tracking. Bring your own content.",
    )
    val dataFolder = t("Datenordner", "Data folder")

    val libMissing = t("libmpv wurde nicht gefunden. Bitte die App neu installieren.", "libmpv was not found. Please reinstall the app.")
    val playbackUnavailable = t("Diese Wiedergabe ist nicht verfügbar (Zugangsdaten oder Adresse fehlen).", "This stream is not available (credentials or address missing).")
    val audio = t("Ton", "Audio")
    val subtitles = t("Untertitel", "Subtitles")
    val fullscreen = t("Vollbild", "Full screen")
    val exitFullscreen = t("Vollbild beenden", "Exit full screen")
    val close = t("Schließen", "Close")
    val live = "LIVE"
    val shortcuts = t(
        "Leertaste Pause · ←/→ 10 s · ↑/↓ Lautstärke · F Vollbild · A Ton · S Untertitel · Esc zurück",
        "Space pause · ←/→ 10 s · ↑/↓ volume · F full screen · A audio · S subtitles · Esc back",
    )
}
