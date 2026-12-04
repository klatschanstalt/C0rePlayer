package com.c0replayer.desktop.ui

// Texte der Paritäts-Lücken zu Android: Startseite, Erinnerungen, gesperrte Kategorien, Quellen-Editor,
// Absturzprotokoll, Hilfe und Änderungsprotokoll, Quellen-Statistik.
val Texts.navHome get() = t("Start", "Home")
val Texts.homeWelcome get() = t("Willkommen bei C0rePlayer", "Welcome to C0rePlayer")
val Texts.homeContinue get() = t("Weiterschauen", "Continue watching")
val Texts.homeLiveEvents get() = t("Live-Events", "Live events")
val Texts.homeFavorites get() = t("Favoriten", "Favourites")
val Texts.homeNewMovies get() = t("Neue Filme", "New movies")
val Texts.homeNewSeries get() = t("Neue Serien", "New series")

val Texts.reminderSet get() = t("Erinnerung setzen", "Set reminder")
val Texts.reminderRemove get() = t("Erinnerung entfernen", "Remove reminder")
val Texts.reminderOpen get() = t("Sender öffnen", "Open channel")
fun Texts.reminderText(title: String, channel: String) = t("$title startet bald auf $channel", "$title starts soon on $channel")

val Texts.stUnlockCategories get() = t("Gesperrte Kategorien anzeigen (PIN)", "Show locked categories (PIN)")
val Texts.stRelockCategories get() = t("Gesperrte Kategorien wieder ausblenden", "Hide locked categories again")
val Texts.stLockedHiddenHint get() = t(
    "Gesperrte Kategorien sind ausgeblendet, bis du sie per PIN für diese Sitzung einblendest.",
    "Locked categories are hidden until you reveal them with your PIN for this session.",
)

val Texts.sourceEpgOffset get() = t("EPG-Zeitversatz (Minuten)", "EPG time offset (minutes)")
val Texts.sourceCleartextWarning get() = t(
    "Achtung: Diese Adresse nutzt http:// - die Verbindung ist unverschlüsselt und Zugangsdaten bzw. Token werden im Klartext übertragen. Nutze https://, falls der Server es unterstützt.",
    "Warning: this address uses http:// - the connection is unencrypted and credentials or tokens are sent in plain text. Use https:// if the server supports it.",
)
val Texts.sourceStatsLabel get() = t("Bestand", "Content")
fun Texts.sourceStats(channels: Int, movies: Int, series: Int, programs: Int) = t(
    "$channels Sender · $movies Filme · $series Serien · $programs Sendungen",
    "$channels channels · $movies movies · $series series · $programs programmes",
)

val Texts.crashTitle get() = t("Letzter Absturzbericht", "Last crash report")
val Texts.crashNone get() = t("Kein Absturzbericht gespeichert.", "No crash report stored.")
val Texts.crashHint get() = t(
    "Berichte werden nur auf diesem Gerät gespeichert und nie automatisch hochgeladen. Prüfe den Inhalt vor dem Teilen.",
    "Reports are stored only on this device and are never uploaded automatically. Check the content before sharing it.",
)
val Texts.crashCopy get() = t("Kopieren", "Copy")
val Texts.crashSave get() = t("Als Datei speichern", "Save as file")
val Texts.crashDelete get() = t("Löschen", "Delete")
val Texts.crashDeleted get() = t("Absturzbericht gelöscht", "Crash report deleted")
val Texts.crashCopied get() = t("Absturzbericht kopiert", "Crash report copied")

val Texts.helpTitle get() = t("Hilfe", "Help")
val Texts.changelogTitle get() = t("Änderungsprotokoll", "Changelog")
val Texts.helpItems get() = listOf(
    t("Wie füge ich Inhalte hinzu?", "How do I add content?") to t(
        "C0rePlayer startet leer. Füge unter Quellen deine eigene M3U-Playlist, Xtream-, Plex-, Jellyfin-, Emby- oder Stremio-Quelle hinzu.",
        "C0rePlayer starts empty. Add your own M3U playlist, Xtream, Plex, Jellyfin, Emby or Stremio source under Sources.",
    ),
    t("Warum ist der TV-Guide leer?", "Why is the TV guide empty?") to t(
        "Synchronisiere zuerst die Quelle. Hat die Playlist keine Guide-Adresse, trage beim Bearbeiten der Quelle eine XMLTV-URL ein. Den Zeitversatz stellst du je Quelle oder unter TV-Guide & Abgleich ein.",
        "Synchronize the source first. If the playlist has no guide address, enter an XMLTV URL when editing the source. Adjust the time offset per source or under TV guide & sync.",
    ),
    t("Wie funktioniert der Miniplayer?", "How does the mini player work?") to t(
        "Nutze den Miniplayer-Button im Player; bei aktivem automatischem Bild-in-Bild öffnet er sich auch beim Minimieren des Fensters.",
        "Use the mini player button in the player; with automatic picture-in-picture it also opens when the window is minimized.",
    ),
    t("Wie übertrage ich meine Daten auf ein anderes Gerät?", "How do I move my data to another device?") to t(
        "Exportiere unter Speicher & Cache ein verschlüsseltes Backup mit Passwort und importiere es auf dem anderen Gerät.",
        "Under Storage & cache, export an encrypted backup with a password and import it on the other device.",
    ),
)
val Texts.changelogItems get() = listOf(
    t("Version 2.16.0", "Version 2.16.0") to t(
        "LGPL-libmpv für Windows, Lizenzhinweise und Software-Stückliste (SBOM).",
        "LGPL libmpv for Windows, licence notices and software bill of materials (SBOM).",
    ),
    t("Ältere Versionen", "Earlier versions") to t(
        "Die vollständige Historie steht im Änderungsprotokoll des Projekts (CHANGELOG.md).",
        "The full history is in the project changelog (CHANGELOG.md).",
    ),
)

val Texts.qrShare get() = t("Per QR teilen", "Share via QR")
val Texts.qrIntro get() = t(
    "Der QR-Code überträgt die Quelle an ein anderes Gerät mit C0rePlayer. Standardmäßig ohne Zugangsdaten.",
    "The QR code transfers the source to another device running C0rePlayer. By default without credentials.",
)
val Texts.qrIncludeCredentials get() = t("Zugangsdaten einschließen (mit Einmal-Code verschlüsselt)", "Include credentials (encrypted with a one-time code)")
val Texts.qrCreate get() = t("QR-Code erzeugen", "Create QR code")
val Texts.qrDone get() = t("Fertig", "Done")
val Texts.qrError get() = t("Der QR-Code konnte nicht erzeugt werden.", "The QR code could not be created.")
val Texts.qrCodeLabel get() = t("Einmal-Code", "One-time code")
val Texts.qrCodeHint get() = t("Gib diesen Code auf dem anderen Gerät ein, wenn danach gefragt wird.", "Enter this code on the other device when asked.")
val Texts.qrPlainBlocked get() = t("Diese Quelle enthält Zugangsdaten in der Adresse; sie kann nur verschlüsselt geteilt werden.", "This source has credentials in its address; it can only be shared encrypted.")
