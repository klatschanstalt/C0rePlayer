# CLAUDE.md — C0rePlayer (Android Smartphones & Tablets)

## 0. KRITISCHE SERVER- & SESSION-ISOLATION (OBERSTE PRIORITÄT)
Dieses Projekt läuft auf einem Produktiv-Server, auf dem bereits zahlreiche andere Dienste, Container und Projekte aktiv sind. **Verstöße gegen diese Regeln sind strikt untersagt:**

1. **Strikte Verzeichnis-Grenze (`/Projects/C0rePlayer`):**
   * Jede Datei-Operation (`Read`, `Write`, `Edit`, `Glob`, `Grep`) und jeder Shell-Befehl muss ausschließlich innerhalb von `/Projects/C0rePlayer` stattfinden.
   * Greife **niemals** auf `../`, andere Ordner in `/Projects/`, `/home/`, `/root/`, `/etc/`, `/var/` oder `/srv/` zu.
2. **Kein Session- oder Projekt-Übertrag:**
   * Ignoriere vollständig alle Erinnerungen, Muster, Code-Fragmente, Konventionen oder Dateien aus anderen Sessions oder anderen Projekten auf diesem Server.
   * Behandle `/Projects/C0rePlayer` als 100 % eigenständiges Greenfield-Projekt und halte dich ausschließlich an die Spezifikationen in dieser `CLAUDE.md`.
3. **Schutz laufender Server-Dienste:**
   * Führe **niemals** `docker`, `systemctl`, `service`, `kill`, `pkill`, `apt`, `sudo` oder Netzwerk-Daemons/Server-Prozesse aus.
   * Starte Gradle immer ohne langlebigen Daemon (`--no-daemon` bzw. `org.gradle.daemon=false`) und nutze ausschließlich den lokalen Cache `GRADLE_USER_HOME=/Projects/C0rePlayer/.gradle-local`.
4. **Regeln für Skills & Sub-Agents:**
   * Du darfst Skills und Sub-Agents (`Task`-Tool, insbesondere den Agenten `isolated-builder`) aktiv nutzen, um Module parallel zu entwickeln.
   * **Pflicht:** Übergib jedem gestarteten Sub-Agent im Prompt explizit die Anweisung, dass er sich strikt innerhalb von `/Projects/C0rePlayer` bewegen, keine externen Dateien lesen und exakt die Regeln dieser `CLAUDE.md` einhalten muss.
5. **Open-Source & GitHub-Sicherheit (`klatschanstalt/C0rePlayer`):**
   * Schreibe niemals echte API-Keys, Passwörter, Server-IPs oder Test-Playlist-URLs in den Quellcode.
   * Führe keine `git push --force` Befehle aus; arbeite mit sauberen lokalen Commits pro Sprint.

---

## 1. Produkt-Spezifikation & Scope
* **Zielplattform:** Android Smartphones, Tablets, Foldables sowie Android TV / Google TV (minSdk 29 / Android 10 bis zum aktuellen targetSdk), Hoch- und Querformat, Split-Screen, systemweites Picture-in-Picture (PiP), Touch, D-Pad, Fernbedienung und Tastatur.
* **Eine APK für alle Geräte:** Android TV wird in derselben App (`:app-mobile`, gleiche Paket-ID und Signatur) unterstützt – Leanback-Launcher-Eintrag, D-Pad-Fokus und 10-Fuß-Layouts in den bestehenden Compose-Screens. Kein separates TV-Modul.
* **Kein Billing / Kein VPN / Kein DVR-Server:** Keine Paywalls, keine In-App-Käufe, kein VPN-Client, kein DVR-Server. Lokale Aufnahme ungeschützter Streams ist erlaubt; keine Umgehung von DRM/Kopierschutz.
* **Update-Kompatibilität:** Paket-ID `com.c0replayer.mobile`, Signaturzertifikat und Nutzerdaten (Room-Migrationen, DataStore-Schlüssel) bleiben über alle Versionen erhalten.
* **100 % Kostenloses Funktionsmodell:** Alle Funktionen (inkl. unbegrenztem EPG-Scrollen, Event-Carousels mit direktem Kanalstart, Push-Erinnerungen, OpenSubtitles-Suche über benutzerdefinierbaren API-Key, 4K HDR/Dolby Vision/Atmos, 4x Multi-View, Audio-Sync, Catch-up und Offline-Downloads) sind uneingeschränkt frei zugänglich.
* **Striktes BYOC (Bring Your Own Content):** Die App startet komplett leer ohne vorinstallierte Sender, Logos oder Demo-URLs (Google Play Store Compliance).

---

## 2. Multi-Modul-Architektur (`C0rePlayer`)
* `:app-mobile` — Einstiegspunkt, NavigationSuiteScaffold (BottomBar auf Phones, NavigationRail auf Tablets), PiP-Controller, WorkManager-Initialisierung.
* `:core:model` — Reine Kotlin Domain-Modelle (`SourceConfig`, `Channel`, `Category`, `EpgProgram`, `VodItem`, `Episode`, `WatchProgress`, `PlayerSettings`).
* `:core:common` — Coroutine-Dispatcher, `AppResult<T>`, Fehlerklassen, Zeit-/Format-Helfer.
* `:core:data` — Datenschicht: `SourceSyncRepository` (Quellen-Sync für M3U, Xtream, Plex, Jellyfin, Emby, Stremio inkl. XMLTV-EPG), `SourceSyncWorker`/`SyncScheduler` (WorkManager-Hintergrund-Abgleich), `SourceConnectionTester`, `SourceContentResolver`, Trakt-Anmeldung und -Scrobbling (`TraktRepository`, `TraktScrobbler`).
* `:core:database` — Room Datenbank (`C0reDatabase`) inkl. SQLite **FTS5** Volltextsuche, DAOs, Indizes und Transaktions-Batching.
* `:core:datastore` — Verschlüsselter DataStore (Zugangsdaten, PIN-Hash für Kindersicherung, optionale User-API-Keys für OpenSubtitles/Trakt, Player-Präferenzen).
* `:core:network` — OkHttp + Retrofit Clients für **Xtream Codes API**, **Plex**, **Jellyfin**, **Emby**, **Stremio Addons**, **OpenSubtitles.com REST API** und **Trakt.tv OAuth/Sync**.
* `:core:parsers` — Speicherschonender Streaming-M3U/M3U8-Parser (`BufferedReader.useLines`), Event-basierter Streaming-XMLTV-Parser (`XmlPullParser`, kein DOM!) und `CatchupUrlBuilder` (Xtream, Flussonic, Shift).
* `:core:player` — Media3 ExoPlayer Engine, `SmartReconnectLoadErrorPolicy`, `AudioDelayProcessor` (`-2000ms` bis `+2000ms`), `MultiViewController` (bis zu 4 Streams + Hardware-Decoder-Schutz), Media3 `DownloadManager` (Offline-VOD/Catch-up) und Google Cast (`CastPlayer`).
* `:feature:home` — Startbildschirm: Weiterschauen, Live-Sport/Event-Carousels aus dem EPG, Favoriten-Schnellstart, neu hinzugefügte VOD-Inhalte.
* `:feature:livetv` — 60-FPS 2D-EPG-Raster (Viewport-Culling), Kategorien-Verwaltung (Umbenennen, Sortieren, Ausblenden, PIN-Sperre), Sender-Favoriten, Catch-up-Abruf & Erinnerungen.
* `:feature:vod` — Filme- & Serien-Browser über alle Quellen hinweg, Detailansichten, Staffel-/Episoden-Matrix, Offline-Download-Verwaltung.
* `:feature:search` — Echtzeit-Suche über SQLite FTS5 (Sender, EPG-Sendungen, Filme, Serien gleichzeitig).
* `:feature:player-ui` — Videoplayer-Overlay mit Touch-Gesten (links Helligkeit, rechts Lautstärke, horizontal Spulen, Doppeltipp Play/Pause), Tonspur-/Untertitel-Menü (inkl. OpenSubtitles-Suche & Styling), Audio-Delay-Slider, 2x2 Multi-View-Grid, PiP- und Cast-Buttons.
* `:feature:settings` — Quellen-Manager (M3U, Xtream, Plex, Jellyfin, Emby, Stremio), EPG-Zeitversatz, Kindersicherungs-PIN, OpenSubtitles/Trakt API-Key-Eingabe, Cache-Verwaltung.

---

## 3. Technische Pflicht-Standards
* **OOM-Sicherheit:** Playlists mit >100.000 Zeilen und XMLTV-Dateien mit >100 MB dürfen niemals komplett in den RAM geladen werden. Nutze Streaming-Parser und Room-Batches à 1.000 Einträge.
* **Smart Reconnects:** Bei `HttpDataSourceException` im Live-Stream führt ExoPlayer einen automatischen Exponential-Backoff-Reconnect durch, ohne den Player zu schließen.
* **Multi-View Hardware-Schutz:** Prüfe `MediaCodecList` vor dem Öffnen weiterer Slots; Slot 0 nutzt Hardware-Decoding, Slots 1–3 fallen bei Bedarf automatisch auf Software-Decoding oder niedrigere Bitraten zurück.
* **Verifikation über CI, lokal nur begrenzt:** Maßgeblich ist GitHub Actions (`ci.yml`: Unit-Tests, Debug-APKs play/foss, Lint, Roborazzi; `release.yml`: signierter R8-Release). Lokale Gradle-Läufe sind seit 2026-12-01 mit Freigabe des Nutzers erlaubt, aber **ausschließlich** über `scripts/gradle-local.sh` (kein Daemon, `--max-workers=2`, Heap 2,5 GB, Kotlin in-process, ein Build gleichzeitig, isolierter `GRADLE_USER_HOME=.gradle-local`, gemeinsamer Cache nur read-only per `GRADLE_RO_DEP_CACHE`). **Lokale Release-/R8-/Benchmark-Builds bleiben verboten** (ein lokaler Release-Build hat den Server zum Absturz gebracht); der Wrapper blockiert sie, Dry-Run (`-m`) ist erlaubt. Compose-Previews: `scripts/render-previews.sh`. Nur der Haupt-Agent baut lokal; Sub-Agents nie.
* **Arbeitsablauf:** Jedes Arbeitspaket aus `MASTERPLAN.md` auf eigenem Branch mit eigenem PR; ein Paket gilt erst als erledigt, wenn die CI grün ist. Gemergt und getaggt wird nur durch den Nutzer bzw. mit seiner ausdrücklichen Zustimmung.
* **Projektdokumentation:** `MASTERPLAN.md` (Plan), `PROJECT_STATUS_REPORT.md` (nur verifizierter Stand), `ARCHITECTURE.md`, `DECISIONS.md`, `SECURITY.md`, `AGENTS.md` – nach jedem Paket aktualisieren, keine Redundanz.

---

## 4. Autonomer 5-Sprint-Ausführungsplan (abgeschlossen mit v1.0.0)
Historisch – die laufende Weiterentwicklung folgt `MASTERPLAN.md`. Arbeite alle 5 Sprints nacheinander selbstständig ab. Nach jedem Sprint: (1) Unit-Tests & Debug-APK bauen, (2) eventuelle Compiler-/Testfehler beheben, (3) lokalen Git-Commit erstellen.

1. **Sprint 1 — Domain-Modelle, Room + FTS5 Datenbank & Encrypted DataStore:**
   * Implementiere `:core:model`, `:core:common`, `:core:database` (alle Entities, DAOs, Composite-Indizes, FTS5-Triggers) und `:core:datastore`. Schreibe Room- & FTS5-Unit-Tests.
2. **Sprint 2 — Streaming-Parser & API-Konnektoren:**
   * Implementiere in `:core:parsers` den Streaming-M3U-Parser, Streaming-XMLTV-Parser (inkl. Sport-Event-Classifier) und `CatchupUrlBuilder`. Implementiere in `:core:network` die Clients für Xtream Codes, Plex, Jellyfin, Emby, Stremio, OpenSubtitles und Trakt. Schreibe Parser-Unit-Tests mit großen Mock-Streams.
3. **Sprint 3 — Media3 Player Engine, Multi-View, Audio-Sync & Downloads:**
   * Implementiere in `:core:player` den `C0rePlayerManager`, `SmartReconnectLoadErrorPolicy`, `AudioDelayProcessor`, `MultiViewController`, `OfflineDownloadManager` und `CastManager`. Schreibe Unit-Tests für `AudioDelayProcessor` und `CatchupUrlBuilder`.
4. **Sprint 4 — Adaptive UI: Home, 60-FPS EPG & Live-TV:**
   * Implementiere `:feature:home` und `:feature:livetv` (inkl. 2D-EPG-Timeline mit Viewport-Culling, Kategorien-Editor, PIN-Tresor und WorkManager-Erinnerungen) sowie die adaptive Navigation in `:app-mobile`.
5. **Sprint 5 — VOD, FTS5-Suche, Touch-Player-UI, PiP & Settings:**
   * Implementiere `:feature:vod`, `:feature:search`, `:feature:player-ui` (Touch-Gesten, 2x2 Multi-View, Untertitel-Styler, Audio-Delay-HUD), `:feature:settings` und Picture-in-Picture in `:app-mobile`. Führe den finalen Gesamt-Build durch.
