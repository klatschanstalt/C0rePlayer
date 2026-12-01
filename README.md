<p align="center"><b>🇩🇪 Deutsch</b> · <a href="README.en.md">🇬🇧 English</a></p>

<p align="center"><img src="docs/banner.svg" alt="C0rePlayer – Premium-IPTV-Player für Android" width="100%"></p>

<p align="center">
  <a href="https://github.com/klatschanstalt/C0rePlayer/releases/latest"><img src="https://img.shields.io/github/v/release/klatschanstalt/C0rePlayer?label=release&labelColor=0A1224&color=1F6BFF&logo=github&logoColor=white" alt="Release"></a>
  <img src="https://img.shields.io/badge/Android-10%E2%80%9317-1F6BFF?labelColor=0A1224&logo=android&logoColor=white" alt="Android 10-17">
  <a href="https://github.com/klatschanstalt/C0rePlayer/blob/main/LICENSE"><img src="https://img.shields.io/badge/Lizenz-MIT-3D8BFF?labelColor=0A1224" alt="MIT"></a>
  <a href="https://github.com/klatschanstalt/C0rePlayer/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/klatschanstalt/C0rePlayer/ci.yml?branch=main&label=CI&labelColor=0A1224&color=1F6BFF" alt="CI"></a>
  <br>
  <img src="https://img.shields.io/badge/Kotlin-Compose-3D8BFF?labelColor=0A1224&logo=kotlin&logoColor=white" alt="Kotlin Compose">
  <img src="https://img.shields.io/badge/F--Droid-ready-1F6BFF?labelColor=0A1224" alt="F-Droid ready">
  <img src="https://img.shields.io/badge/Keine%20Werbung%20%C2%B7%20Kein%20Tracking-FFFFFF?labelColor=0A1224&color=FFFFFF" alt="Keine Werbung, kein Tracking">
</p>

# C0rePlayer

**Inhalt**

- [Screenshots](#galerie)
- [Highlights](#highlights)
- [Alle Funktionen](#funktionen)
- [Varianten & Download](#download)
- [Schnellstart](#schnellstart)
- [Technik](#technik)
- [Datenschutz](#datenschutz)
- [Mitwirken](#mitwirken)
- [Lizenz](#lizenz)
- [FAQ](#faq)

---

**C0rePlayer** ist ein kostenloser, werbefreier Player für IPTV-Playlists und Medienserver auf Android-Smartphones, Tablets, Foldables und Android TV. Eine App passt sich jedem Bildschirm und jeder Eingabe an: Touch, D-Pad, Fernbedienung und Tastatur. Sie vereint einen schnellen Media3-Player, ein flüssiges EPG-Raster, Profile mit Jugendschutz und ein gläsernes Design in Blau, Schwarz und Weiß mit Light-, Dark- und OLED-Theme. Kein Konto, keine Werbung, kein Tracking.

> [!IMPORTANT]
> **Bring Your Own Content (BYOC):** C0rePlayer enthält **keine Sender, Playlists, Filme, Serien oder Streams** und bietet selbst keine Inhalte an. Die App startet leer. Hinterlege nur eigene, legale Quellen (z. B. eigene M3U-Playlist, Xtream-Konto oder selbst gehosteten Plex-/Jellyfin-/Emby-Server). DRM und Kopierschutz werden nie umgangen.

---

<a id="galerie"></a>

## 🖼️ Screenshots

### Smartphone

<p align="center"><img src="docs/screenshots/phone-home-dark.png" width="30%" alt="Start"> <img src="docs/screenshots/phone-livetv.png" width="30%" alt="Live-TV"> <img src="docs/screenshots/phone-epg.png" width="30%" alt="EPG"></p>

<p align="center"><sub>Start · Live-TV · EPG</sub></p>

<p align="center"><img src="docs/screenshots/phone-player.png" width="30%" alt="Player"> <img src="docs/screenshots/phone-player-menu.png" width="30%" alt="Wiedergabe (VOD)"> <img src="docs/screenshots/phone-vod.png" width="30%" alt="Filme & Serien"></p>

<p align="center"><sub>Player · Wiedergabe (VOD) · Filme & Serien</sub></p>

<p align="center"><img src="docs/screenshots/phone-vod-detail.png" width="30%" alt="Details"> <img src="docs/screenshots/phone-search.png" width="30%" alt="Suche"> <img src="docs/screenshots/phone-playlists.png" width="30%" alt="Meine Playlists"></p>

<p align="center"><sub>Details · Suche · Meine Playlists</sub></p>

<p align="center"><img src="docs/screenshots/phone-sync.png" width="30%" alt="Synchronisieren"> <img src="docs/screenshots/phone-settings.png" width="30%" alt="Einstellungen"> <img src="docs/screenshots/phone-onboarding.png" width="30%" alt="Onboarding"></p>

<p align="center"><sub>Synchronisieren · Einstellungen · Onboarding</sub></p>

### Tablet & Android TV

<p align="center"><img src="docs/screenshots/tablet-home.png" width="48%" alt="Tablet"> <img src="docs/screenshots/tablet-epg.png" width="48%" alt="Tablet EPG"></p>

<p align="center"><sub>Tablet · Tablet EPG</sub></p>

<p align="center"><img src="docs/screenshots/tv-home.png" width="48%" alt="Android TV"> <img src="docs/screenshots/tv-livetv.png" width="48%" alt="Android TV Live"></p>

<p align="center"><sub>Android TV · Android TV Live</sub></p>

### Hell / Dunkel

<p align="center"><img src="docs/screenshots/phone-home-dark.png" width="48%" alt="Dunkel"> <img src="docs/screenshots/phone-home-light.png" width="48%" alt="Hell"></p>

<p align="center"><sub>Dunkel · Hell</sub></p>

<p align="center"><img src="docs/screenshots/phone-appearance.png" width="48%" alt="Darstellung"> <img src="docs/screenshots/design-glass-light.png" width="48%" alt="Glas-Komponenten (hell)"></p>

<p align="center"><sub>Darstellung · Glas-Komponenten (hell)</sub></p>

<sub>Die Screenshots stammen aus den UI-Tests der App und zeigen Platzhalterdaten.</sub>

---

<a id="highlights"></a>

## ✨ Highlights

- 🎬 **Filme & Serien:** getrennte Browser, Details, Staffeln, Offline-Downloads
- 📺 **Live-TV:** Kategorien, Favoriten, Catch-up, Erinnerungen
- 🗓️ **EPG:** flüssiges 2D-Raster mit Viewport-Culling und Jetzt-Linie
- 🔒 **Jugendschutz:** Profile, Kinderprofil, PIN
- ⚡ **Schnell:** Streaming-Parser für riesige Playlists, Baseline-Profil
- 🌗 **Liquid Glass:** Blau/Schwarz/Weiß, Hell, Dunkel, OLED, 90/120 Hz
- 📡 **Viele Quellen:** M3U, Xtream, Plex, Jellyfin, Emby, Stremio, XMLTV
- 🧒 **Kinderprofil:** eingeschränkte Inhalte, PIN zum Verlassen
- 🪟 **Multi-View & PiP:** bis zu 4 Streams, System-PiP, In-App-Miniplayer

---

<a id="funktionen"></a>

## 🧩 Alle Funktionen

Alle Funktionen sind kostenlos, ohne Paywall und ohne Abo. Hardware-abhängige Funktionen sind entsprechend gekennzeichnet.

### Quellen & Import

| Funktion | Details |
|:---|:---|
| M3U / M3U8 | Streaming-Parser für sehr große Listen, Encoding-Erkennung, `.xz`-Unterstützung |
| Xtream Codes | Live, Filme, Serien |
| Plex · Jellyfin · Emby · Stremio | Direkte Einbindung eigener Server und Add-ons |
| XMLTV (EPG) | Streaming-Parser (kein DOM), `.xz`, manueller Zeitversatz |
| Importbericht & Duplikate | Zusammenfassung nach jedem Import, Duplikaterkennung |
| Aktive Playlist | Inhalte optional auf eine Quelle beschränken (Standard: alle) |
| QR-Übertragung | Quellen zwischen Geräten übertragen, optional ohne Zugangsdaten |
| Backup | Verschlüsseltes Backup und Wiederherstellung mit Rückfallpunkt |
| Auto-Sync | Hintergrund-Abgleich via WorkManager, Intervall und WLAN-Filter wählbar |

### Startseite

- Playlist-Umschalter und Suchleiste
- Weiterschauen
- Favoriten-Kacheln
- Kompakter TV-Führer mit „Alle anzeigen“
- „Für dich“: lokale Empfehlungen
- Profil-Avatar mit schnellem Wechsel
- Sheets „Meine Playlists“, Playlist-Details mit Serverinfos und Sync-Checkliste

### Live-TV & EPG

- 2D-EPG-Raster mit Viewport-Culling und Jetzt-Linie
- Kategorien, Favoriten, Kategorie-Editor (umbenennen, sortieren, ausblenden, PIN-Sperre)
- Catch-up/Timeshift (Xtream, Flussonic, Shift), sofern die Quelle es bietet
- Sendungs-Erinnerungen (Benachrichtigungen)
- Live-Sport-/Event-Carousels aus dem EPG

### Filme & Serien

- Getrennte Film- und Serien-Browser über alle Quellen
- Detailansichten, Staffel-/Episoden-Matrix
- Offline-Downloads (Media3 DownloadManager)
- Fortschritt und „Weiterschauen“, pro Profil

### Suche

Echtzeit-Volltextsuche (SQLite FTS5) über Sender, EPG-Sendungen, Filme und Serien.

### Player

| Funktion | Details |
|:---|:---|
| Media3 / ExoPlayer | Gesten: Helligkeit, Lautstärke, Spulen, Doppeltipp Play/Pause; Tonspur- und Untertitel-Menü |
| FFmpeg-Audio (Variante play) | Software-Decoder für AC-3/E-AC-3/DTS/MP2 |
| Qualität, Geschwindigkeit, Sleep-Timer | Qualitätsauswahl, Wiedergabegeschwindigkeit, Sleep-Timer |
| Pinch-Zoom, Smart-Zapping | Zoom-Modi, Wechsel zum letzten Kanal |
| Audio-Delay | -2000 ms bis +2000 ms |
| Untertitel | Eingebettete Spuren, Styling, Suche über OpenSubtitles mit eigenem API-Key |
| Statistik-Overlay | Technische Stream-Infos |
| Multi-View 2×2 | Bis zu 4 Streams mit Decoder-Schutz (Hardware-abhängig) |
| PiP | System-Bild-im-Bild mit Aktionen; schwebender In-App-Miniplayer |
| Hintergrundwiedergabe | Ton läuft über MediaSession-Dienst weiter |
| Aufnahme | Nur lokale Aufnahme ungeschützter Streams |
| Cast | Google Cast (Variante play, geräteabhängig) |
| HDR / Dolby Vision | Erkennung und Wiedergabe, wo das Gerät es unterstützt |
| Bildratenanpassung | Anpassung der Display-Bildwiederholrate (geräteabhängig) |
| Reconnect & Failover | Reconnect mit Exponential-Backoff ohne Player-Neustart; Stream-Failover |
| Multicast | UDP/RTP-Multicast (benötigt Berechtigung „Lokales Netzwerk“) |

### Profile & Jugendschutz

- Mehrere Profile, Kinderprofil mit eingeschränkten Inhalten
- PIN-Schutz für Kategorien und zum Verlassen des Kinderprofils
- Fortschritt und Favoriten werden pro Profil geführt

### Design

- Designsystem „C0re Glass“ (Liquid Glass) in Blau/Schwarz/Weiß
- Light-, Dark- und OLED-Theme
- Animationen mit Option für reduzierte Bewegung; 90/120-Hz-tauglich
- Adaptive Layouts für Phone, Tablet, Foldable und TV; Split-Screen; vollständiger D-Pad-Fokus
- Oberfläche auf Deutsch und Englisch

### Android-Integration

- Android 17 (targetSdk 37) inkl. Ablauf für die Berechtigung „Lokales Netzwerk“
- Favoriten-Widget, App-Shortcuts, Deep Links (`c0replayer://`)
- Trakt-Anmeldung und Scrobbling (optional, eigener API-Key)
- Benachrichtigungen für Erinnerungen und Downloads

### Sicherheit & Datenschutz

- Zugangsdaten per Android Keystore (AES-GCM) verschlüsselt; keine Tokens/Zugangsdaten in gespeicherten URLs oder der Datenbank
- Einheitlicher Weiterleitungsschutz (HTTPS→HTTP blockiert, sensible Header entfernt, max. 10 Weiterleitungen)
- `FLAG_SECURE` auf sensiblen Bildschirmen, gehärtete Netzwerk-Sicherheitskonfiguration
- Keine Werbung, kein Tracking, kein Konto; verschlüsseltes Backup mit Rollback bei Fehlern

### Performance

- Baseline-Profil: Kaltstart-Median 692 → 651 ms (−5,9 %) im Emulator-Lauf
- Streaming-Parser für Playlists >100.000 Zeilen und XMLTV >100 MB; Room-Batches à 1.000
- Viewport-Culling im EPG-Raster

---

<a id="download"></a>

## 📥 Varianten & Download

Beide Varianten haben dieselbe Paket-ID `com.c0replayer.mobile` und Signatur; der Funktionsumfang ist ansonsten gleich. Downloads: [GitHub Releases](https://github.com/klatschanstalt/C0rePlayer/releases).

| Merkmal | GitHub | foss | Play | F-Droid |
|:---|:---:|:---:|:---:|:---:|
| Cast | ✓ | – | ✓ | – |
| FFmpeg-Audio | ✓ | Quellb. | ✓ | Quellb. |
| Google-Dienste | Cast | – | Cast | – |
| Status | verfügbar | verfügbar | geplant | geplant |

- `C0rePlayer-android.apk` (Variante play)
- `C0rePlayer-android-foss.apk` (Variante foss)
- `C0rePlayer-play.aab` (Google Play), F-Droid baut foss aus dem Quellcode

### Download prüfen

Releases enthalten `SHA256SUMS`, das R8-Mapping, eine Abhängigkeitsliste und einen Herkunftsnachweis.

```bash
sha256sum -c SHA256SUMS
gh attestation verify C0rePlayer-android.apk --repo klatschanstalt/C0rePlayer
```

SHA-256-Fingerabdruck des Signaturzertifikats (öffentlicher Wert):

```text
639236bef7bc2e844a9ea65205ac204e639d2236fc16c42f7884dedbba2fd374
```

---

<a id="schnellstart"></a>

## 🚀 Schnellstart

1. **Installieren:** `C0rePlayer-android.apk` von den [Releases](https://github.com/klatschanstalt/C0rePlayer/releases/latest) laden und öffnen (einmalig „Installation unbekannter Apps“ für den Browser erlauben). Updates werden über die bestehende App installiert; Quellen und Einstellungen bleiben erhalten.
2. **Quelle hinzufügen:** *Einstellungen → Quellen* (oder das Onboarding) öffnen und eigene M3U-/Xtream-/Plex-/Jellyfin-/Emby-/Stremio-Quelle und optional einen XMLTV-Guide hinzufügen.
3. **Schauen:** Sender, Film oder Serie wählen oder danach suchen.

**Systemanforderungen:** Android 10 oder neuer (API 29–37), Smartphone, Tablet, Foldable oder Android TV / Google TV; Cast benötigt die Variante play und Google-Dienste auf dem Gerät.

---

<a id="technik"></a>

## 🛠️ Technik

Modulare Clean Architecture; das Diagramm zeigt die wichtigsten Abhängigkeiten (vereinfacht).

```mermaid
flowchart TB
  APP[app-mobile] --> FEAT[feature:*]
  FEAT --> DS[core:designsystem]
  FEAT --> DATA[core:data]
  FEAT --> PLAYER[core:player]
  DATA --> NET[core:network]
  DATA --> PARS[core:parsers]
  DATA --> DB[core:database]
  DATA --> STORE[core:datastore]
  NET & PARS & DB & STORE & PLAYER --> MODEL[core:model]
  DATA & PLAYER --> COMMON[core:common]
```

<sub>feature:* = home, livetv, vod, search, player-ui, settings</sub>

| Bereich | Technologie |
|:---|:---|
| Kotlin | 2.4.21 |
| Android Gradle Plugin | 9.5.3 |
| Jetpack Compose | BOM 2026.11.01, Material 3 |
| Media3 / ExoPlayer | 1.11.1 |
| Room (FTS5) | 2.8.5 |
| Hilt | 2.60.1 |
| OkHttp | 5.5.1 |
| Retrofit | 3.0.0 |
| Coil | 3.6.3 |
| Haze (glass blur) | 2.1.0 |
| Roborazzi | 1.79.0 (Screenshot-Tests) |

Versionen stammen aus `gradle/libs.versions.toml`. Details: [ARCHITECTURE.md](ARCHITECTURE.md), [DECISIONS.md](DECISIONS.md).

### Bauen

**Über CI:** Kein lokales Gradle nötig. GitHub Actions baut und testet jeden Push/PR (`ci.yml`: Unit-Tests, Debug-APK, Lint, Screenshots); Releases (`release.yml`, Tag `v*`) werden signiert und veröffentlicht. Die Debug-APK liegt als Artefakt im jeweiligen CI-Lauf. Der manuelle Workflow `perf.yml` misst Kaltstart, APK-Größe und Methodenanzahl.

<details>
<summary><strong>Optional: lokal bauen (JDK 21 + Android SDK)</strong></summary>

```bash
git clone https://github.com/klatschanstalt/C0rePlayer.git
cd C0rePlayer
cp secrets.properties.example secrets.properties   # optional: eigene API-Keys
./gradlew :app-mobile:assemblePlayDebug --no-daemon
```

**Varianten:** `play` (Google Cast und vorgebaute FFmpeg-Audio-Erweiterung) und `foss` (ohne Google-Play-Dienste/Cast; gleiche Paket-ID und Signatur, z. B. für F-Droid). `foss` bindet FFmpeg nur ein, wenn eine selbst gebaute AAR per `-Pc0re.ffmpegAar=<Pfad>` übergeben wird (Bauskript: `scripts/build-ffmpeg-extension.sh`); ohne sie fehlen die Software-Audio-Decoder (AC-3/DTS/…), die App läuft trotzdem. F-Droid-Details: [docs/fdroid/README.md](docs/fdroid/README.md).

</details>

### Qualität

- Unit-Tests, Robolectric-Tests und Roborazzi-Screenshot-Tests (Light/Dark/OLED, Phone/Tablet/TV)
- Android Lint, Lizenzprüfung gegen eine Allowlist, Prüfung auf proprietäre Abhängigkeiten in `foss`
- Reproduzierbare Builds, geprüft in `reproducible.yml`; Prüfung der 16-KB-Seitenausrichtung
- Release-Gate: Prüfung von Tag/Version/Paket-ID/Signatur sowie Emulator-Installation (frisch und als Update)

---

<a id="datenschutz"></a>

## 🔐 Datenschutz

C0rePlayer hat keine Werbung, keine Analyse und kein Konto. Zugangsdaten und API-Keys bleiben verschlüsselt auf deinem Gerät; die App kontaktiert nur die von dir eingerichteten Quellen und Dienste (z. B. dein Playlist-Server, OpenSubtitles oder Trakt mit eigenem Key). Details: [docs/privacy-policy.md](docs/privacy-policy.md) und [SECURITY.md](SECURITY.md).

---

<a id="mitwirken"></a>

## 🤝 Mitwirken

Fehlerberichte und Ideen sind als [Issues](https://github.com/klatschanstalt/C0rePlayer/issues) willkommen. Pull Requests: ein Thema pro Branch, die CI muss grün sein; siehe [AGENTS.md](AGENTS.md) und [CHANGELOG.md](CHANGELOG.md). Keine echten Playlist-URLs, Zugangsdaten oder API-Keys in Issues oder Code.

---

<a id="lizenz"></a>

## 📄 Lizenz

Dieses Projekt steht unter der **[MIT-Lizenz](LICENSE)**.

**FFmpeg-Hinweis:** Für AC-3/E-AC-3/DTS/MP2 nutzt die Variante play die Media3-FFmpeg-Audio-Erweiterung, separat unter der **LGPL** gebaut. Der Build ist im Workflow `ffmpeg-extension.yml` nachvollziehbar. Die App enthält keine DRM-Umgehung.

---

<a id="faq"></a>

## ❓ FAQ

**Warum gibt es keine Sender?**  
C0rePlayer ist ein Player, kein Inhalteanbieter. Mitgelieferte Sender oder Playlists wären rechtlich problematisch; du bringst deine eigenen mit.

**Was ist BYOC?**  
Bring Your Own Content: Die App startet leer, und du fügst nur Quellen hinzu, die du nutzen darfst.

**play oder foss?**  
Gleiche Paket-ID, Signatur und Funktionen, außer: play bringt Google Cast und die FFmpeg-Audiodecoder mit; foss hat keine Google-Dienste und keine proprietären Abhängigkeiten.

**Läuft die App auf Android TV?**  
Ja, dieselbe APK unterstützt Android TV / Google TV mit Leanback-Launcher-Eintrag und D-Pad-Fokus. Das Verhalten kann je nach Gerät variieren.

**Ist sie wirklich kostenlos?**  
Ja: keine Käufe, kein Abo, keine Werbung, kein Konto.
