# Changelog

Zweisprachige Release Notes (EN/DE): [GitHub Releases](https://github.com/klatschanstalt/C0rePlayer/releases).

## 2.20.5 – 2026-12-06 · Schnellerer Release-Lauf
### Geändert
- Schnellerer Release-Lauf: Ein Release startet nur für Commits, deren CI bereits grün ist; die Unit-Tests und der doppelte Linux-Paket-Selbsttest laufen dort nicht noch einmal.

## 2.20.4 – 2026-12-06 · Übergangskopie foss.apk entfernt
### Entfernt
- Übergangskopie `C0rePlayer-android-foss.apk` entfällt. Wer noch die frühere foss-Variante (bis 2.19.x) nutzt, installiert einmal `C0rePlayer-android.apk` von Hand (gleiche Paket-ID und Signatur, Daten bleiben erhalten); danach aktualisiert der eingebaute Updater wieder automatisch.

## 2.20.3 – 2026-12-06 · Kotlin 2.5.0, SQLite 2.7.1 (Desktop)
### Geändert
- Desktop-Datenbank: gebündeltes SQLite (androidx.sqlite) 2.7.1.
- Kotlin 2.5.0 (inkl. Compose-Compiler-Plugin); Hilt liest die neuen Kotlin-Metadaten über eine an Kotlin gekoppelte `kotlin-metadata-jvm`-Version.
- Release-Workflows: actions/download-artifact v8 (bricht bei abweichender Prüfsumme eines Artefakts ab).

## 2.20.2 – 2026-12-06 · Sync-Warnungen, Cast-Relay, Abhängigkeiten
### Behoben
- Sync-Warnungen (z. B. fehlgeschlagener EPG-Import, übersprungene Einträge, Teilfehler einzelner Bereiche) werden nach einer Aktualisierung wieder angezeigt – auf Android im Aktualisieren-Fenster, unter Windows und Linux in der Quellenübersicht.
- Google Cast mit Header-Relay: Nach dem Beenden einer Cast-Sitzung ist der Relay-Port sofort wieder frei, statt kurzzeitig belegt zu bleiben.

### Geändert
- Release-Aufbewahrung: Auf der Releases-Seite bleiben nur die zwei neuesten Versionen. Nach jeder Veröffentlichung prüft der Release-Workflow das neue Release (Dateien, Prüfsummen, Signatur, Latest-Links) und entfernt erst danach ältere Releases; Git-Tags bleiben erhalten.
- Abhängigkeiten aktualisiert: Compose BOM 2026.12.00, Hilt 2.61, KSP 2.3.15, Haze 2.2.0, Roborazzi 1.81.0, action-gh-release 3.0.5.
- Kompatibilitätsübersicht: Hardware-Dekodierung, HDR-Ausgabe, Audio-Passthrough zum AV-Receiver und Google Cast sind auf echter Hardware verifiziert und nicht mehr als „noch nicht verifiziert“ gekennzeichnet.

## 2.20.1 – 2026-12-05 · RTSP-Aufnahme auf Android
### Neu
- Aufnahme von RTSP-Streams (Android): Ein unsichtbarer zweiter Player liest den Stream und kopiert die kodierten Daten ohne Dekodierung und Neukodierung in eine fragmentierte MP4-Datei (bleibt auch bei Abbruch lesbar). Unterstützt werden H.264, H.265 und AV1 sowie AAC, AC-3, E-AC-3 und Opus; bei Verbindungsproblemen wird einmal mit RTP über TCP wiederholt. Andere Codecs und verschlüsselte Streams werden abgelehnt, es wird kein Kopierschutz umgangen. Echtes Kameragerät/IPTV-Netz nicht getestet.

## 2.20.0 – 2026-12-05 · User-Agent-Auswahl, Cast-Relay, HLS-Downloads, DASH-Aufnahme, SSM; eine Android-APK
### Neu
- User-Agent-Auswahl (Android sowie Windows/Linux): Im Quellen-Editor und unter Einstellungen › Wiedergabe lassen sich gängige User-Agents (u. a. VLC, Kodi, TiviMate, IPTV Smarters, ExoPlayer, Browser, Smart-TV) per Auswahlfeld wählen, mehrfach in beliebiger Reihenfolge und mit eigenem Eintrag. Die Reihenfolge ist eine Ersatzkette: Lehnt der Server den ersten ab (HTTP 401/403, bei Playlist und EPG auch 400/406/451), wird der nächste versucht – bei Playlist-/EPG-Abruf, Wiedergabe, Download und Aufnahme. Ein Standard-User-Agent gilt für Quellen ohne eigene Liste. Ohne Auswahl bleibt das bisherige Verhalten; bestehende Einträge und Backups bleiben gültig.
- M3U-Playlists: User-Agent und Referrer pro Sender bzw. Film/Serie aus der Playlist werden übernommen und haben bei der Wiedergabe Vorrang vor dem User-Agent der Quelle (Datenbank-Migration auf Version 7, vorhandene Daten bleiben erhalten; die Werte erscheinen nach der nächsten Aktualisierung der Playlist).
- Google Cast für Streams mit User-Agent- oder Referrer-Pflicht (Android sowie Windows/Linux): Ein lokales Relay der App holt den Stream mit den nötigen Headern ab und reicht ihn an das Cast-Gerät weiter (HLS-Playlists werden umgeschrieben, Range-Abrufe unterstützt). Es läuft nur während einer Cast-Sitzung, ist auf das lokale Netz und das Sitzungs-Token beschränkt und ruft nur die Hosts des Streams ab. Streams ohne eigene Header werden weiter direkt übertragen. Ohne LAN-Verbindung erscheint ein Hinweis; unter Windows muss ggf. die Firewall eingehende Verbindungen erlauben.
- HLS-Downloads auf Windows und Linux: Filme und Serien, die als HLS (m3u8) geliefert werden, lassen sich jetzt herunterladen (bisher nur Direktdateien). Bei Master-Playlists wird die Variante mit der höchsten Auflösung/Bandbreite gewählt, eine separate Audiospur der Standardsprache wird als zweite Datei neben dem Video gespeichert und beim Abspielen automatisch dazugeladen. Unterstützt werden TS und fMP4, Byte-Ranges und AES-128; Segmente werden parallel (3) mit Wiederholung und Backoff geladen, Pause/Fortsetzen überspringt bereits geladene Segmente, bei zu wenig Speicherplatz erscheint eine klare Meldung. Live-Streams werden mit dem Hinweis „bitte aufnehmen“ abgelehnt, DRM-geschützte Streams (SAMPLE-AES, Widevine/FairPlay) werden nicht umgangen. Es gilt die User-Agent-Liste der Quelle.
- Aufnahme von DASH-Streams (Android): ungeschützte MPDs mit fMP4-Segmenten (SegmentTemplate, SegmentTimeline, SegmentList; Live mit periodischem MPD-Abruf) werden ohne Neukodierung aufgenommen; getrennte Video- und Audiospuren werden in eine MP4-Datei zusammengeführt. MPDs mit `ContentProtection` werden abgelehnt, ebenso WebM/TS-Segmente und mehrperiodige Video-on-Demand-MPDs.
- Aufnahme von RTSP- und DASH-Streams (Windows/Linux): Da FFmpeg diese Protokolle selbst liest, läuft die Aufnahme über eine zweite libmpv-Instanz im Kopiermodus (Matroska, ohne Neukodierung). Auf Android siehe „Unveröffentlicht“.
- Quellenspezifischer Multicast (SSM, IGMPv3/MLDv2): `udp://quelle@gruppe:port` bzw. `rtp://[quelle]@[gruppe]:port` (IPv4 und IPv6) sowie `?sources=` werden auf Android per Gruppenbeitritt mit Quelle und unter Windows/Linux über FFmpegs `sources`-Parameter wiedergegeben und aufgenommen. Echtes IPTV-Netz und Gerät sind nicht getestet.

### Geändert
- Store-Vertrieb (Google Play, F-Droid) eingestellt: Es gibt nur noch eine Android-APK mit Google Cast (`C0rePlayer-android.apk`), verteilt über GitHub Releases und den eingebauten Updater. Die Varianten `play`/`foss`, das App-Bundle und die Store-Metadaten entfallen. Paket-ID, Signatur und Nutzerdaten bleiben unverändert; bisherige foss-Installationen wechseln per Updater automatisch (Übergangsdatei `C0rePlayer-android-foss.apk` im Release). Auf Geräten ohne Google-Dienste läuft die App weiter, nur ohne Cast.

## 2.19.0 – 2026-12-05 · Vollständige Backups, Windows und Linux ohne Beta
### Neu
- Backups (Android und Windows/Linux) sichern jetzt auch Kindersicherungs-PIN (nur als Hash), OpenSubtitles- und Trakt-Zugang sowie den Wiedergabefortschritt von Filmen, Episoden und Sendern. Nach dem Import wird der Fortschritt den neu geladenen Inhalten zugeordnet; ältere Backups bleiben lesbar und lassen vorhandene PIN und Zugänge unverändert. Catch-up-Fortschritt ist weiterhin nicht enthalten. Die Wiederherstellung verlangt bei gesetzter PIN deren Eingabe (Fehlversuchssperre gilt).

### Geändert
- Windows und Linux gelten nicht mehr als Beta: Updater auf echten Geräten bestätigt, Funktionsumfang und Design gleich wie auf Android. Hardwareabhängige Funktionen (Passthrough, HDR-Ausgabe, Hardware-Dekodierung auf echter GPU) bleiben in der [Kompatibilitätsübersicht](docs/compatibility.de.md) als „noch nicht verifiziert“ gekennzeichnet.

### Verbessert
- Windows und Linux: Übersetzte Grafik-Shader des GPU-Modus werden dauerhaft zwischengespeichert – auf Rechnern ohne Grafiktreiber (Software-Grafik, VMs) startet die Wiedergabe ab dem zweiten Mal deutlich schneller.

## 2.18.0 – 2026-12-04 · Untertitel-Versatz auf Android, gemeinsames Theme
### Neu
- Android: Untertitel-Versatz im Untertitel-Menü (−/+ 100 ms, bis ±10 s, für die laufende Sitzung) – damit sind Untertitel-Funktionen auf allen Plattformen gleich.
### Intern
- Designsystem: Das Theme (`C0reTheme`) ist jetzt eine gemeinsame Datei für Android und Desktop; plattformspezifisch sind nur noch kleine Anpassungspunkte (Systemfarben, Unschärfe-Fähigkeit, Vibration, TV-Erkennung, Dialog-Sicherheitsflag).

## 2.17.0 – 2026-12-04 · Gleicher Funktionsumfang auf Windows, Linux und Android
### Neu
- Windows und Linux: Startseite wie auf Android (Weiterschauen, Live-Events der nächsten Stunden, Favoriten mit laufender Sendung, neue Filme und Serien).
- Windows und Linux: Player-Optionen (Taste `M`): Audioverzögerung, Wiedergabegeschwindigkeit, Sleep-Timer, Bildmodus/Zoom, Qualitätswahl, OpenSubtitles-Suche (mit eigenem API-Schlüssel), Statistik und „In externem Player öffnen“; Senderwechsel im Player (Bild ↑/↓, Rücktaste für den letzten Sender) und aktuelle/nächste Sendung bei Live-TV.
- Windows und Linux: Sendungs-Erinnerungen mit Vorlaufzeit als Systembenachrichtigung (im TV-Guide setzbar), Hintergrund-Abgleich im eingestellten Intervall, EPG-Zeitversatz je Quelle, Warnung bei unverschlüsselten `http://`-Quellen, Quelle per QR-Code teilen, Bestand je Quelle, Hilfe und Änderungsprotokoll, lokales Absturzprotokoll (Einstellungen → Über; kein Upload).
- Windows und Linux: „Gesperrte Kategorien ausblenden“ wirkt jetzt in Live-TV, TV-Guide, Filmen, Serien, Suche und Startseite (Entsperren per PIN für die laufende Sitzung).
- Android: „Gesperrte Kategorien ausblenden“ (Einstellungen → Kindersicherung, mit PIN) blendet gesperrte Kategorien in Live-TV, TV-Guide, Filmen, Serien, Downloads, Suche und Startseite aus; Entsperren für die laufende Sitzung per PIN.
- Android: Untertitel-Position, „Nur erzwungene Untertitel“, lokale Untertiteldatei laden, Dialog-Verstärkung und Stereo-Downmix.
- Android: Updater-Ende-zu-Ende-Test auf dem Emulator in der CI (installierte Version → neue Version über den Systemdialog).

## 2.16.0 – 2026-12-04 · LGPL-libmpv für Windows, Lizenzhinweise und SBOM
### Neu
- Lizenzkonformität: `THIRD-PARTY-NOTICES.md` (Drittkomponenten, Lizenz- und Quellenangaben) und `licenses/` (vollständige Lizenztexte GPL-2.0, GPL-3.0, LGPL-2.1, LGPL-3.0, Apache-2.0) liegen jetzt in MSI, ZIP, deb (mit `copyright` im Debian-Format) und Arch-Paket bei.
- Desktop (Einstellungen → Über) und Android (Einstellungen → Datenschutz): „Open-Source-Lizenzen“ zeigt die Hinweise zu Drittkomponenten.
- Windows: libmpv stammt jetzt aus einem eigenen LGPL-Build (mpv v0.42.0 mit `-Dgpl=false`, FFmpeg n9.0.3 ohne GPL-Teile) statt aus einem GPL-Build; Build-Workflow, Quell-Commits und Lizenzen aller enthaltenen Bibliotheken sind offengelegt.
- Releases enthalten CycloneDX-SBOMs für Android (play, foss) und Desktop (inkl. libmpv) und führen sie in `SHA256SUMS`.
- Windows-Build: Der Hash der entpackten `libmpv-2.dll` wird ausgegeben und gegen `packaging/windows/libmpv.sha256` geprüft (Abweichung bricht den Build ab).

## 2.15.0 – 2026-12-04 · Audio, Bild, Untertitel und stabilere Android-Wiedergabe
### Neu
- Windows und Linux: Einstellungen → Wiedergabe → Audio & Bild: Audiogerät, Passthrough (AC-3, E-AC-3, DTS, DTS-HD, TrueHD) für AV-Receiver, exklusiver Modus (Windows), Lautstärke angleichen, Dialog-Verstärkung, Kanal-Layout/Downmix, Deinterlacing, Tone-Mapping, Qualitätsprofile (Maximale Qualität, Kino, Live/Sport, Energiesparen, Kompatibilität) sowie Untertitel-Position, -Farbe, -Kodierung und „nur erzwungene Untertitel“. Passthrough, exklusiver Modus und HDR-Ausgabe sind hardwareabhängig und noch nicht auf echter Hardware geprüft.
- Windows und Linux: Spurmenü im Player (Ton- und Untertitelspuren, externe Untertiteldatei laden, Untertitel-Versatz).
- Android: Einstellung „Lautstärke angleichen“; „In externem Player öffnen“ im Player-Menü und optional bei nicht abspielbaren Streams (immer mit Rückfrage).
### Verbessert
- Android: Eine Wiedergabeüberwachung erkennt hängende Streams (zu langes Puffern, stehende Position bei Live, eingefrorenes Bild) und baut sie mit steigenden Wartezeiten neu auf; bei Live-Sendern mit Alternativ-Adressen wird danach gewechselt.
- Android: Der Decoder-Modus „Nur Hardware“ nutzt jetzt ausschließlich Hardware-Decoder und meldet klar, wenn keiner verfügbar ist.

## 2.14.0 – 2026-12-04 · Systemdiagnose, adaptive Wiedergabe und externe Player
### Neu
- Alle Plattformen: Systemdiagnose unter Einstellungen → Wiedergabe. Sie zeigt System, Decoder, Formate und Protokolle (Desktop über libmpv, Android über MediaCodec) und lässt sich bereinigt exportieren, ohne Quellen-Adressen, Zugangsdaten und Benutzernamen.
- Windows und Linux: Wiedergabe-Statistik im Player (Taste `I`): Codec, Auflösung, Bildrate, Bitrate, Hardware-Dekodierung, Puffer, verworfene Bilder.
- Kompatibilitätsübersicht (`docs/compatibility.md`), erstellt aus einer automatischen Codec-/Container-Testmatrix in der CI.
- Windows und Linux: Adaptive Wiedergabe. Scheitert ein Stream am Hardware-Decoder oder an der Bildausgabe, versucht der Player bis zu drei alternative Einstellungen (andere Hardware-Dekodierung, Software-Dekodierung, Software-Ausgabe) und merkt sich die funktionierende Einstellung pro Sender (gespeichert wird nur ein Hash der Adresse).
- Windows und Linux: Externe Player (VLC, mpv, MPC-HC/BE, PotPlayer, SMPlayer, Celluloid, eigener Player) werden erkannt und lassen sich unter Einstellungen → Wiedergabe → Externe Player festlegen. Auf Wunsch bietet der Player bei nicht abspielbaren Streams die Übergabe an, immer mit Rückfrage und mit Warnung, wenn die Adresse Zugangsdaten enthält.
### Behoben
- Windows und Linux: Auf Rechnern ohne nutzbare Grafikbeschleunigung (z. B. virtuelle Maschinen) meldete der Player den gescheiterten Hardware-Decoder-Versuch als Fehler, obwohl die Wiedergabe per Software-Dekodierung weiterläuft.

## 2.13.1 – 2026-12-04 · Stabilere Wiedergabe und signierte Updates

(2.13.0 wurde wegen eines Fehlers im Veröffentlichungsablauf nicht veröffentlicht; 2.13.1 enthält denselben Inhalt.)
### Neu
- Windows und Linux: Unterbrochene Streams werden automatisch wieder aufgebaut, mit steigenden Wartezeiten und einer Obergrenze aus den Einstellungen („Smart Reconnect“, „Maximale Wiederverbindungen“). Eine Wiedergabeüberwachung erkennt hängende Live-Streams und zu lange Pufferpausen. Filme setzen an der letzten Position fort. Das Ende eines Films, Pausen und reine Audio-Streams gelten nicht als Fehler.
- Windows und Linux: Die Audioverzögerung aus den Einstellungen wirkt jetzt im Player.
### Sicherheit
- Desktop-Updater: Releases enthalten eine OpenPGP-Signatur der Prüfsummen (`SHA256SUMS.asc`), die der Updater vor der Installation mit dem eingebauten Release-Schlüssel prüft. Updates werden in einem privaten temporären Verzeichnis abgelegt und unmittelbar vor der Installation erneut geprüft.
- Fehlermeldungen des Players werden vor Anzeige und Protokollierung von Zugangsdaten und Tokens bereinigt.
### Behoben
- Desktop: Das Schließen eines Players konnte sich mit noch laufenden Befehlen überschneiden (mögliches Abstürzen beim Senderwechsel oder Schließen). Befehle laufen jetzt auf einem eigenen Thread und werden vor der Freigabe abgeschlossen.
- Desktop: Starten und Schließen von Playern (Miniplayer, Multi-View) blockiert die Oberfläche nicht mehr.
- Desktop: Multi-View schließt Player zuverlässig, wenn ein Slot während des Ladens geändert wird. Es laufen höchstens sechs Player gleichzeitig.
- Desktop: Bildpuffer der Software-Ausgabe werden freigegeben (geringerer Speicherverbrauch).

## 2.12.2 – 2026-12-04 · Desktop: letzte Einstellungen mit echter Funktion
### Neu
- Windows und Linux: Die bisher als „Nur unter Android“ markierten Einstellungen haben jetzt echte Desktop-Gegenstücke:
  - **Dynamische Farben:** übernimmt die Akzentfarbe des Systems (Windows-Akzentfarbe, GNOME- bzw. KDE-Akzent).
  - **Nur im WLAN:** Der automatische Abgleich pausiert bei getakteten Verbindungen (z. B. mobiler Hotspot). Der manuelle Abgleich bleibt jederzeit möglich.
  - **Tunneling:** direkter Hardware-Pfad mit allen verfügbaren Decodern. Standard bleibt die geprüfte Decoder-Auswahl.
- Desktop: Trakt-Scrobbling. Filme und Episoden werden beim Abspielen, Pausieren und Beenden an Trakt gemeldet, sofern Trakt verbunden ist.

## 2.12.1 – 2026-12-04 · Desktop: volle Einstellungen, Steuerleiste im GPU-Modus
### Behoben
- Windows und Linux: Im GPU-Modus (Standard unter Windows) blieben Steuerleiste und Mauszeiger beim Abspielen dauerhaft sichtbar. Beide verschwinden jetzt nach 5 Sekunden ohne Maus- oder Tastatureingabe, das Video nutzt dann die volle Höhe.
### Neu
- Desktop-Einstellungen mit dem vollen Umfang der Android-App:
  - Trakt-Anmeldung per Gerätecode
  - Kategorien verwalten (umbenennen, sortieren, ausblenden, per PIN sperren)
  - Quellen-Übersicht mit „Quelle hinzufügen“ und „Alle synchronisieren“
  - Nachtmodus (Dynamikkompression)
  - Bildrate (weiche Anpassung an den Bildschirm)
  - Hintergrundwiedergabe und automatischer Miniplayer beim Minimieren
- Punkte, die es technisch nur unter Android gibt (Dynamische Farben, Tunneling, Nur im WLAN), erscheinen auf dem Desktop als „Nur unter Android verfügbar“.
### Sicherheit
- Der Updater lädt ausschließlich über HTTPS.
### Intern
- Neuer Ende-zu-Ende-Test des Updaters in der CI: Unter Windows (MSI) und Linux (deb) wird eine installierte Version über den Updater auf eine neuere Version aktualisiert und das Ergebnis geprüft.

## 2.12.0 – 2026-12-04 · Updater und einheitliches Design
### Neu
- **Updater in allen Apps:** C0rePlayer vergleicht die installierte Version mit dem neuesten GitHub-Release (automatisch höchstens einmal am Tag, abschaltbar, oder per „Nach Updates suchen“). Ist eine neuere Version verfügbar, lädt „Herunterladen und installieren“ das passende Paket, prüft seine SHA-256-Prüfsumme gegen `SHA256SUMS` und installiert es über die bestehende Version (Einstellungen und Daten bleiben erhalten).
  - Android: Installation über den System-Paketinstaller (einmalige Freigabe „Unbekannte Apps installieren“). Bei Installation aus Google Play oder F-Droid ist der Updater aus; dort kommen Updates über den Store.
  - Windows: Das MSI aktualisiert die bestehende Installation, danach startet die App neu. Die portable Version öffnet die Release-Seite.
  - Linux: Installation des `.deb` bzw. Arch-Pakets nach Bestätigung (pkexec). Wer die signierte Paketquelle nutzt, bekommt Updates weiterhin über die Systemaktualisierung.
- **Einheitliches Design:** Windows und Linux nutzen jetzt dasselbe Designsystem „C0re Liquid Glass“ wie die Android-App (Glas-Navigation, Karten, Schalter, Dialoge, Player-Leiste, Farben und Schrift).
- **Desktop-Einstellungen wie unter Android:** gleiche Gliederung und gleiche Texte, u. a. Darstellung (Hell/Dunkel/System, OLED-Schwarz, Glaseffekte), Wiedergabe (Spulschritt, bevorzugte Tonspur, Smart-Reconnect), Untertitel (Sprache, Größe, Hintergrund, Umriss), TV-Guide (Zeitversatz, Aufbewahrung, Hintergrund-Abgleich, Erinnerungen), Dienste (OpenSubtitles, Trakt), Speicher (Cache, TV-Guide leeren, Backup) und Erweitert (Decoder, Puffer). Sprache, Untertitelstil, Decoder und Puffer wirken direkt im Desktop-Player.
### Verbessert
- Navigationsleiste auf Tablets, TV und Desktop etwas breiter, damit lange Beschriftungen nicht abgeschnitten werden.

## 2.11.1 – 2026-12-04 · Linux: signierte Paketquelle und Systemsprache
### Neu
- Linux: Signierte Paketquellen für Debian/Ubuntu (apt) und Arch (pacman). Nach einmaliger Einrichtung kommt jede neue Version mit dem normalen Systemupdate (`apt full-upgrade` bzw. `pacman -Syu`), apt bzw. pacman prüfen die Signatur jedes Pakets (Schlüssel-Fingerabdruck `FF840C31127D19B79FA58540AA680D5E0E4B9FF5`). Anleitung im README.
### Behoben
- Linux (Beta): Bei deutscher oder einer anderen Systemsprache mit Dezimalkomma startete kein Video („mpv_create failed“), danach schloss sich die App. libmpv bekommt jetzt das benötigte Zahlenformat.
- Windows und Linux: Ein Fehler beim Start des Players wird angezeigt und beendet die App nicht mehr (auch in Multi-View und Miniplayer).
- Desktop: Im TV-Guide bleiben Sendungstitel am sichtbaren Rand stehen; Sender ohne Logo zeigen keinen leeren Kasten mehr.
- Desktop: Die Steuerleiste im Player blendet sich nach 5 Sekunden ohne Maus- oder Tastatureingabe aus (vorher blieb sie dauerhaft sichtbar), der Mauszeiger ebenso; jede echte Bewegung oder Taste zeigt sie wieder.
- Desktop: Harmlose Meldungen beim Durchprobieren der Hardware-Decoder (z. B. „Cannot load libcuda.so.1“) erscheinen nicht mehr als Fehler.
### Intern
- Linux-Tests in Debian, Ubuntu und Arch sowie der End-to-End-Test laufen mit deutscher Systemsprache.

## 2.11.0 – 2026-12-04 · Linux (Beta)
### Neu
- **C0rePlayer für Linux (Beta, x86_64)** mit demselben Funktionsumfang wie unter Windows (TV-Guide, Multi-View, Miniplayer, Downloads, Aufnahme, Cast, Profile/PIN/Backup):
  - `.deb` für Debian 12+, Ubuntu 22.04+ und Derivate (Linux Mint, Pop!_OS, elementary OS …): Installation mit `sudo apt install ./C0rePlayer-linux-amd64.deb`, libmpv kommt aus der Distribution.
  - `.pkg.tar.zst` für Arch Linux und Derivate (Manjaro, EndeavourOS …): Installation mit `sudo pacman -U`, PKGBUILD unter `packaging/arch`.
  - Desktop-Eintrag, AppStream-Metadaten, Icons; Daten nach XDG unter `~/.local/share/c0replayer`.
### Verbessert
- Desktop: Die GPU-Video-Ausgabe nutzt notfalls Software-OpenGL und wechselt bei Bedarf automatisch und an gleicher Stelle in den kompatiblen Modus (z. B. in virtuellen Maschinen oder ohne passende Treiber).
- Desktop: Fortsetzen an der gespeicherten Position funktioniert mit allen libmpv-Versionen (0.34 und neuer).
### Behoben
- Linux: Die App konnte sich nach dem Schließen des Videos in der GPU-Ausgabe durch einen X11-Fehler beenden.
### Intern
- Vor jeder Veröffentlichung werden die Linux-Pakete in Debian 12, Ubuntu 22.04, Ubuntu 24.04 und Arch installiert und getestet; dazu der vollständige End-to-End-Test unter X11.

## 2.10.3 – 2026-12-03 · Windows-Installer
### Behoben
- Windows (Beta): Die Installation brach auf PCs ohne Microsoft-Visual-C++-Laufzeit mit „A DLL required for this install to complete could not be run“ ab. Der Installer wird jetzt ohne zusätzliche DLL-Aktionen gebaut, installiert pro Benutzer ohne Administratorrechte und ersetzt ältere Versionen automatisch.
### Intern
- Vor jeder Veröffentlichung wird die MSI auf Windows wirklich installiert, die installierte App getestet und wieder deinstalliert.

## 2.10.1 – 2026-12-03 · Windows: Kinderprofil und Abnahmetests
### Behoben
- Windows (Beta): In Kinderprofilen erscheinen gesperrte Kategorien beim Öffnen von Live-TV, Filmen, Serien und Suche nicht mehr kurz, bevor der Filter greift.
### Intern
- Automatische Tests für Google Cast (nachgebauter Cast-Empfänger, vollständiger Protokollablauf) und den Miniplayer (echtes Fenster auf Windows).

## 2.10.0 – 2026-12-03 · Windows: voller Funktionsumfang
### Neu (Windows, Beta)
- **TV-Guide:** Programmraster mit Zeitleiste, Jetzt-Linie und Filtern; Klick auf eine laufende Sendung spielt ab.
- **Multi-View:** bis zu 4 Live-Sender im 2×2-Raster, Ton auf der gewählten Kachel.
- **Miniplayer:** kleines Fenster immer im Vordergrund (Bild-im-Bild), zurück ins Hauptfenster an gleicher Stelle.
- **Downloads** von Filmen und Episoden (Pause/Fortsetzen, Wiedergabe offline) und **Aufnahme** ungeschützter Live-Streams.
- **Google Cast:** Geräte im Heimnetz finden und Streams übertragen.
- **Profile, Kinder-PIN und gesperrte Kategorien** (in Kinderprofilen ausgeblendet) sowie **verschlüsselte Backups**, kompatibel mit der Android-App.
### Intern
- Der Windows-E2E-Test vor jeder Veröffentlichung prüft zusätzlich Download, Aufnahme und Multi-View.

## 2.9.1 – 2026-12-03 · Windows-Wiedergabe
### Verbessert
- Windows (Beta): Der kompatible Video-Modus (Software) gibt Videos jetzt flüssig mit voller Bildrate aus; libmpv rendert in Videoauflösung, das Skalieren übernimmt die Grafik-Pipeline (vorher spürbar ruckelig auf schwächeren CPUs).
### Intern
- Automatischer End-to-End-Test der Windows-App vor jeder Veröffentlichung: Playlist über HTTP abgleichen, Film auflösen und in beiden Video-Modi abspielen (Fortsetzen, Spulen, Auflösung, Laufzeit, Tonspur, Bildrate).

## 2.9.0 – 2026-12-03 · Windows (Beta)
### Neu
- **C0rePlayer für Windows 10/11 (Beta, x64):** Live-TV mit EPG-Programminformationen, Filme, Serien mit Staffeln, Volltextsuche, Favoriten und Fortsetzen; Quellen M3U (URL oder Datei), Xtream, Plex, Jellyfin, Emby und Stremio; Wiedergabe über libmpv (Grafikkarte oder Software). Als Installer (`C0rePlayer-windows-x64.msi`, ohne Adminrechte) und portables ZIP auf GitHub Releases, nicht signiert (Prüfsummen und Build-Herkunft wie bei den APKs).
### Intern
- Gemeinsamer Kern für Android und Windows: Modelle, Parser, Netzwerk-Clients, Quellen-Abgleich, Datenbank und verschlüsselte Einstellungen werden aus denselben Quellen gebaut. Keine Funktionsänderung in der Android-App.

## 2.8.0 – 2026-12-02 · Widget & Datenschutz
### Behoben
- Favoriten-Widget aktualisiert sich jetzt auch ohne laufende App: nach Hintergrund-Abgleich, Profilwechsel, Favoriten- oder Sperränderungen sowie nach Neustart und Update.
### Neu
- Eintrag „Datenschutzerklärung“ (https://c0re.pw/privacy/) unter Einstellungen › Diagnose & Über.
### Verbessert
- Listen laufen randlos hinter die Systemleisten; erster und letzter Eintrag bleiben voll sichtbar.
### Intern
- Öffentliches Repository aufgeräumt (englische/deutsche README, Community-Vorlagen), CI prüft Dateibestand und gesamte Git-Historie auf Secrets.

## 2.7.1 – 2026-12-01 · Sicherheit & Flüssigkeit
### Sicherheit
- Kindersicherung: Sender aus Erinnerungs-Benachrichtigungen werden wie Deep Links geprüft (PIN-Sperre, Profilfilter); fremde Apps können gesperrte Sender nicht mehr über die Erinnerungs-Aktion starten.
### Verbessert
- D-Pad-Fokusrahmen, Druck-Animation und Lade-Platzhalter animieren ohne Neuaufbau der Oberfläche (flüssigere Listen auf TV und Tablets).
- Listen nutzen Inhaltstypen für effizienteres Wiederverwenden beim Scrollen.
- Bildschirmtastatur verkleinert das Fenster, Eingabefelder bleiben sichtbar.

## 2.7.0 – 2026-12-01 · Qualität & Zugänglichkeit
### Verbessert
- D-Pad-Fokus auf Karten, Programm-(EPG-)Zellen und Mini-Player sauber abgerundet, ohne überlappenden Text.
- Besserer Kontrast für ausgewählte Tabs und „Alle anzeigen“; größere Filter-Chips (48 dp).
- Korrekte Einzahl/Mehrzahl in Meldungen (Deutsch/Englisch).
- Eingabefelder modernisiert; Passwort-/PIN-Felder sicher maskiert.
- Sender-Shortcuts lernen aus der Nutzung.
### Behoben
- Aufnahmen enden bei der Android-15-Zeitbegrenzung für Hintergrunddienste sauber.
### Sicherheit
- Guava auf mindestens 33.8.0 angehoben (GHSA-xxph-c9ww-hj94); vollständige SBOM sowie Secret- und CVE-Prüfung.
### Intern
- Aktuelle Media3-/Material3-APIs, strikter Gradle Configuration Cache, Compose-Previews, Glance 1.2.0.

## 2.6.0 – 2026-12-01 · Store-Vorbereitung
### Neu
- Google-Play-App-Bundle (`C0rePlayer-play.aab`) im Release; Prüfung der 16-KB-Seitenausrichtung für APKs und AAB.
- Release-Absicherung: Tag/Version/Paket-ID/Signatur werden vor der Veröffentlichung geprüft; signierte App wird auf dem Emulator frisch und als Update über die Vorgängerversion installiert und gestartet.
- Releases enthalten SHA256SUMS, R8-Mapping, Abhängigkeitsliste und Herkunftsnachweis.
- Fastlane-Metadaten (Store-Texte DE/EN, Änderungshinweise) und Datenschutzerklärung.
### Lieferkette
- FFmpeg-Erweiterung aus dem unveränderlichen Build `ffmpeg-media3-1.11.1-573f2b8-r26b`.

## 2.5.0 – 2026-12-01 · Build-Varianten
### Neu
- Zwei Varianten mit gleicher Paket-ID und Signatur: `play` (mit Google Cast und FFmpeg-Audiodecodern) und `foss` (ohne Google-Dienste; FFmpeg nur, wenn aus Quellcode gebaut übergeben). Releases enthalten zusätzlich `C0rePlayer-android-foss.apk`.
- CI prüft, dass die `foss`-Variante keine proprietären Abhängigkeiten (Google Play Services, Firebase, Cast) enthält.
### Lieferkette
- FFmpeg-Erweiterung wird aus festem Commit/Tag gebaut; Releases dafür sind unveränderlich und enthalten Build-Infos sowie LGPL-Hinweise. Wiederverwendbares Build-Skript für Quellbuilds (F-Droid).

## 2.4.0 – 2026-12-01 · Sicherheits-Härtung (Repository-Audit)
### Sicherheit
- Zugangsdaten und Tokens werden nicht mehr in gespeicherten Stream-, Bild-, Fortschritts- oder Download-URLs abgelegt (Platzhalter, Auflösung erst zur Laufzeit aus dem verschlüsselten Speicher; Datenbank v6 mit Migration). Auch Playlist-/EPG-Adressen mit Zugangsdaten liegen nur noch verschlüsselt vor (einmalige Umstellung beim Start).
- Einheitlicher Weiterleitungsschutz für Import, Bilder, Wiedergabe, Downloads und Aufnahme: HTTPS→HTTP blockiert, sensible Header bei Serverwechsel entfernt, max. 10 Weiterleitungen.
- QR-Export ohne Zugangsdaten übernimmt keine Pfad-Tokens mehr; bei verdächtigen Links nur verschlüsselte Übertragung.
### Behoben
- M3U-Refresh leert die Bibliothek nicht mehr bei HTML-Fehlerseite, leerer Antwort oder Abbruch; neuer Bestand wird atomar aktiviert. Leere Antworten anderer Quellen behalten den Bestand mit Warnung.
- Backup-Wiederherstellung mit Rückfallpunkt: Rollback bei Fehler/Abbruch, Wiederaufnahme nach Prozessende; Umfang des Backups wird angezeigt.
- Verbindungstest für M3U prüft tatsächlich den Playlist-Kopf; Sync- und Netzwerkmeldungen auf Deutsch und Englisch.
### Bekannte Grenzen
- Offline-Downloads werden nach dem Update einmal neu geladen (neuer Cache-Schlüssel); Xtream-Timeshift-Fortsetzungspositionen entfallen.

## 2.3.0 – 2026-12-01
### Neu
- Volle Unterstützung für Android 17 (targetSdk 37).
- Lokales Netzwerk: Vor dem ersten Zugriff auf Server/Streams im Heimnetz (Plex/Jellyfin/Emby, lokale Playlists, Multicast) fragt die App die neue Berechtigung „Lokales Netzwerk“ mit kurzer Erklärung an; Status und Freigabe unter Einstellungen › Quellen.
### Geprüft (ohne Änderung nötig)
- Hintergrund-Audio-Härtung (Media3-MediaSessionService), Widget-Bitmap-Limit, Reflection/native Bibliotheken, Ausrichtung auf großen Bildschirmen, URI-Grants, Certificate Transparency.
### Bekannte Grenzen
- Sync-Fehler wegen fehlender Heimnetz-Berechtigung zeigen noch die allgemeine Fehlermeldung.

## 2.2.0 – 2026-12-01
### Neu
- In-App-Miniplayer: Beim Verlassen des Players läuft der Stream mit Bild in einem schwebenden, verschiebbaren Glas-Fenster weiter (Play/Pause, Schließen, Tippen = Vollbild ohne Neuladen).
- Navigation: Start, Live-TV, Filme, Serien, Einstellungen; Filme und Serien getrennt, Suche als Suchleiste/Lupe oben (mit Zurück).
- Profilwechsel direkt in Start, Live-TV, Filme und Serien (Avatar oben, PIN beim Verlassen des Kinderprofils).
- Startseite nach Nutzervorlage: Playlist-Umschalter, Suchleiste, Weiterschauen, Favoriten-Kacheln, kompakter TV-Führer mit „Alle anzeigen“; Sheets „Meine Playlists“, Playlist-Details mit Serverinfos und Synchronisieren mit Checkliste.
- Aktive Playlist: Inhalte optional auf eine Quelle beschränkbar (Standard: alle).
- Einstellungen neu gegliedert: zentrierter Titel, gruppierte Bereiche, Unterseiten mit Zurück-Button, Stepper „− Wert +“, Auswahllisten, Hilfe und Änderungsprotokoll.
### Behoben
- Bild-im-Bild beim Minimieren startete nicht zuverlässig (Puffern zählte nicht als aktiv; Fallback über onUserLeaveHint auf allen Android-Versionen).
- Kein Bild mehr nach Verlassen des Players bei weiterlaufendem Ton.

## 2.1.0 – 2026-12-01 · „C0re Liquid Glass“
### Neu
- Vollständiges UI-Redesign im Liquid-Glass-Stil: ausschließlich Blau, Schwarz, Weiß und Grautöne (kein Lila/Gelb/Grün/Rot – auch Live, Aufnahme und Fehler sind blau bzw. neutral mit Icon+Text).
- Designsystem v2: neue Palette (Light: Weiß/Eisblau, Dark: Schwarz/Dunkelblau, OLED), Typografie-Skala mit tabellarischen Ziffern, Motion-Tokens, einheitliche Rounded-Icons, Glas-Komponenten (schwebende Navigation, TopBar, Buttons, Chips, Segment-Tabs, Switch, Slider, Textfeld, Dialog, Bottom-Sheet, Snackbar), animierter Hintergrund, Shimmer-Skeletons, Lichtkanten.
- Alle Screens überarbeitet: Shell mit schwebender Glas-Navigation (Phone) bzw. Glas-Rail (Tablet/TV), Onboarding, Startseite mit Hero, Suche, Live-TV und EPG, Filme & Serien, Player-Overlay und -Menüs, Einstellungen im gruppierten Glasstil, alle Dialoge.
- Animierte Seitenübergänge, flüssiger Light/Dark-Wechsel, Mikrointeraktionen mit Haptik; reduzierte Animationen und Geräte ohne Blur erhalten ressourcenschonende Fallbacks.
- 90/120 Hz: höchste Bildrate außerhalb der Wiedergabe (nicht im Energiesparmodus).
### Sicherheit
- Dialoge mit Zugangsdaten/Codes setzen FLAG_SECURE über `GlassDialog(secure = true)`.
### Bekannte Grenzen
- Über dem Video bewusst kein Echtzeit-Blur (Performance); Glas dort als Scrim + Lichtkante.
- Kleine Textreste am linken Rand sehr schmaler EPG-Zellen; Inhalte scrollen nicht hinter die schwebende Leiste.
- Dialoge/Bottom-Sheets sind nur über die Rahmen-Komponente screenshot-getestet; Gerätetests ausstehend.

## 2.0.3 – 2026-11-30
### Verbessert
- Importbericht zählt unverwertbare Einträge als „fehlerhaft“ (M3U: ungültige URL oder lokales Schema wie file:// – wird aus Sicherheitsgründen nicht mehr importiert; XMLTV: unlesbare Startzeit; Xtream: fehlerhafte Elemente), getrennt von „übersprungen“.
- Key-Event-UI-Tests für Player-Tasten (Play/Pause, Kanal ±, letzter Kanal, Spulen) und D-Pad-Fokusnavigation – Abnahme Paket 6 (OK-Taste auf Kacheln nur per Gerätetest prüfbar).
- Statusbericht/Masterplan aktualisiert.

## 2.0.2 – 2026-11-30
### Verbessert
- Generiertes Baseline-Profil (9 364 Regeln, CI-Emulator): Kaltstart −5,9 % (Median 692 → 651 ms, Perf-Lauf 46488409793).
- Abhängigkeiten aktualisiert (Dependabot): xz 1.12, ZXing 3.5.4, UiAutomator 2.4.1, Kotlin-Build-Logic 2.4.21, GitHub-Actions (checkout v7, setup-java v6, upload-artifact v7, setup-gradle 6.4.1, action-gh-release 3.0.4).
- `perf.yml`: generiertes Profil wird geprüft (nur ART-Regeln) und als Branch zur Übernahme bereitgestellt.

## 2.0.1 – 2026-11-30
### Verbessert
- Favoriten pro Profil (DB v5, Migration v4→v5; Backups enthalten Favoriten je Profil, ältere Backups werden dem Standardprofil zugeordnet).
- Compose-UI-Tests der Kernflows (19 Tests: Home, Live-TV, VOD, Suche, Quellen-Editor, Player).
- `perf.yml` kann ein Baseline-Profil auf dem CI-Emulator generieren (`generate_profile`, Artefakt `baseline-prof`); erste Generierung erfolgreich (9 361 Regeln), Übernahme ins Repo steht noch aus.
### Bekannte Grenzen
- Favoriten aus neuen Backups sind für App-Versionen < 2.0.1 nicht sichtbar.

## 2.0.0 (versionCode 3)

Update über v1.0.x ohne Neuinstallation (gleiche Paket-ID und Signatur; Room-Migrationen bis v4).

### Neu
- Android TV in derselben APK: Leanback-Launcher, D-Pad-Fokus, 10-Fuß-Layouts; adaptive Layouts für Phone, Tablet, Foldable.
- Designsystem „C0re Glass“ (Light/Dark/OLED, Dynamic Color optional), App-Icon, Splash, Onboarding; UI vollständig DE + EN.
- Player: FFmpeg-Audio (AC3/EAC3/DTS/MP2, LGPL), Qualitätsauswahl, Geschwindigkeit, Sleep-Timer, Pinch-Zoom, Smart-Zapping, PiP-Aktionen, Statistik-Overlay, HDR/Dolby-Vision-Erkennung, Bildwiederholraten-Anpassung, Nachtmodus, Stream-Failover, UDP/RTP-Multicast.
- Aufnahme ungeschützter TS/HLS-Live-Streams (keine DRM-Umgehung).
- Quellen: Encoding-Erkennung (BOM/Windows-1252), XMLTV `.xz`, Importbericht, Duplikaterkennung, Profile inkl. Kinderprofil, verschlüsseltes Backup, QR-Übertragung von Quellen.
- Deep Links `c0replayer://`, App-Shortcuts, Glance-Widget „Favoriten“, lokales Carousel „Für dich“.

### Verbessert
- Sync verliert bei Teilausfällen keine Daten mehr; defekte JSON-Elemente werden übersprungen; Foreground-Worker für lange Importe.
- Cast mit MIME-Typ, MediaSession nach Player-Neubau korrekt gebunden, Audio-Delay übersteht Sink-Reset, kein Retry bei 401/403/404.
- Paging3 für große Bibliotheken; EPG-Jetzt-Linie tickt; Toolchain modernisiert (Gradle 9, AGP 9, Kotlin 2.4, Media3 1.11, targetSdk 36).
- Performance: Baseline-Profil-Infrastruktur, Compose-Stabilitätskonfiguration, Coil mit gemeinsamem OkHttp; Messung per `perf.yml`.

### Sicherheit
- Security-Audit ohne kritische/hohe Befunde; `network_security_config` (Klartext begründet, nur System-CAs), Warnung bei `http://`-Quellen, Redirect-Schutz HTTPS→HTTP, API-`callTimeout` 180 s, Entpack-Limits, Action-Pinning und Dependabot.
- Schwärzung von URLs/Zugangsdaten in Fehlern und Absturzberichten, Session-Controller nur eigene App/System, Backup-Regeln schließen verschlüsselte DataStores aus, PIN-Sperre unabhängig von der Wanduhr.

### Bekannte Grenzen
- Gerätetests ausstehend: echte TV-Hardware/D-Pad, HDR/Dolby Vision, Multicast-Netz, Display-Moduswechsel, Aufnahme bei Verbindungslimit, FFmpeg ohne Hardware-AC-3/DTS, Widget/Scanner/Shortcuts, Zoom auf SurfaceView.
- Favoriten global statt pro Profil; Widget aktualisiert nur bei geöffneter App; Backup ohne PIN/OpenSubtitles/Trakt-Zugänge/Fortschritt.
- Baseline-Profil handgeschrieben, auf dem Emulator ohne messbaren Gewinn; kein SSM-Multicast; DASH/RTSP nicht aufnehmbar; Android 15 begrenzt `dataSync`-Dienste auf 6 h/Tag.
