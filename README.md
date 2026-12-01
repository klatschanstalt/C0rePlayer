<div align="center">

  <h1>📺 C0rePlayer</h1>
  <p><strong>Moderner, 100 % kostenloser & werbefreier IPTV- und Medienserver-Client für Android Smartphones, Tablets & Android TV</strong></p>

  <p>
    <a href="https://github.com/klatschanstalt/C0rePlayer/releases/latest">
      <img src="https://img.shields.io/github/v/release/klatschanstalt/C0rePlayer?label=Download%20APK&logo=android&logoColor=white&color=3DDC84" alt="Download APK" />
    </a>
    <a href="https://github.com/klatschanstalt/C0rePlayer/blob/main/LICENSE">
      <img src="https://img.shields.io/badge/Lizenz-MIT-blue.svg" alt="MIT License" />
    </a>
    <img src="https://img.shields.io/badge/Android-10%E2%80%9317-3DDC84?logo=android&logoColor=white" alt="Android 10 bis 17 (minSdk 29, targetSdk 37)" />
    <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.1" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  </p>

  <p>
    <a href="#-download--installation">Download</a> •
    <a href="#-funktionsumfang">Features</a> •
    <a href="#-architektur">Architektur</a> •
    <a href="#-selbst-kompilieren">Build</a> •
    <a href="https://github.com/klatschanstalt/C0rePlayer/issues">Feedback & Issues</a>
  </p>

</div>

---

> [!IMPORTANT]
> **Rechtlicher Hinweis (Bring Your Own Content):**
> **C0rePlayer** ist ein reiner Medien- und IPTV-Player. Die App enthält **keinerlei vorinstallierte TV-Sender, Playlists, Filme, Serien oder Streams** und bietet selbst keine Inhalte an. Nutzer müssen ihre eigenen, legalen Quellen (z. B. eigene M3U-Playlists, Xtream Codes oder selbst gehostete Medienserver wie Plex, Jellyfin und Emby) hinterlegen.

---

## 📥 Download & Installation

Die fertige Android-App (`.apk`) steht kostenlos und ohne Registrierung unter **[GitHub Releases](https://github.com/klatschanstalt/C0rePlayer/releases)** bereit:

| Schritt | Aktion |
| :---: | :--- |
| **1** | Öffne die **[Releases-Seite](https://github.com/klatschanstalt/C0rePlayer/releases)** auf deinem Android-Smartphone, Tablet oder Android TV und lade **`C0rePlayer-android.apk`** herunter. |
| **2** | Tippe auf die heruntergeladene Datei (erlaube bei Bedarf einmalig *„Installation unbekannter Apps“* für deinen Browser). |
| **3** | **Update:** Neue Version einfach über die installierte App installieren – gleiche Paket-ID und Signatur, Quellen und Einstellungen bleiben erhalten. |
| **4** | Öffne **C0rePlayer → Einstellungen → Quellen** und füge deine Playlist oder deinen Medienserver hinzu. |

---

## ✨ Funktionsumfang

Alle Funktionen sind **dauerhaft kostenlos** – ohne Paywall, ohne Abo-Modell und ohne Werbebanner.

### 📡 Quellen & Medienserver

| Quelle | Unterstützte Standards & Details |
| :--- | :--- |
| **IPTV-Playlists** | Unbegrenzt viele **M3U / M3U8**-Listen sowie vollständige **Xtream Codes API** (Live, VOD, Serien) |
| **Medienserver** | Direkte Einbindung von **Plex**, **Jellyfin**, **Emby** und **Stremio** |
| **TV-Guide (EPG)** | Speichersicherer Streaming-Parser für **XMLTV** inkl. manuellem Zeitversatz (EPG-Offset) |
| **Auto-Sync** | Automatischer Hintergrund-Abgleich von Playlists & EPG via Android `WorkManager` (Intervall & WLAN-Filter wählbar) |

### 🎬 High-End Videoplayer (`Media3 / ExoPlayer + FFmpeg`)
* **💎 Maximale Bild- & Tonqualität:** Unterstützung für **4K HDR10, Dolby Vision & Dolby Atmos** sowie Software-Audio-Decoder-Fallback für AC3, EAC3, DTS und `.ts`-Live-Streams.
* **🔄 Smart Reconnects:** Erkennt Verbindungsabbrüche oder Timeouts im Hintergrund und baut den Stream automatisch neu auf, während das letzte Bild stehen bleibt.
* **⊞ Multi-View (2×2 Grid):** Bis zu **4 Live-Streams gleichzeitig** auf einem Bildschirm ansehen – mit Einzel-Audio-Umschaltung und Hardware-Decoder-Schutz.
* **🎚️ Audio-Sync-Kalibrator:** Echtzeit-Anpassung der Tonspur (`-2000 ms` bis `+2000 ms` in 25-ms-Schritten) bei asynchronem Ton.
* **💬 Untertitel & OpenSubtitles:** Eingebettete Spuren, anpassbares Styling (Größe, Farbe, Hintergrund) sowie optionale Live-Suche über **OpenSubtitles.com**.
* **👆 Touch-Gesten & Casting:** Wischen für Helligkeit, Lautstärke, Spulen und Kanalwechsel, systemweites **Picture-in-Picture (PiP)** sowie **Google Cast / Chromecast**.

### 📅 EPG, Catch-up, Offline & Datenschutz
* **🏟️ Live-Sport- & Event-Carousels:** Automatische Erkennung laufender und kommender Sportereignisse aus dem EPG direkt auf dem Startbildschirm.
* **⏪ Catch-up & Timeshift:** Bereits gelaufene Sendungen direkt aus dem TV-Guide abrufen (*Xtream*, *Flussonic* und *Shift*).
* **⬇️ Offline-Downloads:** Filme, Serienfolgen und Catch-up-Sendungen lokal herunterladen und unterwegs ohne Internet ansehen.
* **🔒 Lokaler Datenschutz:** Alle Zugangsdaten und API-Keys werden lokal über den **Android Keystore (AES-GCM)** verschlüsselt gespeichert. Integrierter **PIN-Tresor** für Live-TV- und VOD-Kategorien.
* **📱 Adaptives Tablet- & Smartphone-UI:** Automatischer Wechsel zwischen Bottom-Navigation (Smartphone Hochformat) und Navigation Rail / Split-Screen (Tablets & Querformat).

### 🆕 Neu in v2.0.0 (Pakete 0–12, Details im [CHANGELOG](CHANGELOG.md))
* **Android TV** in derselben APK (Leanback, D-Pad-Fokus, 10-Fuß-Layouts) sowie adaptive Layouts für Phone, Tablet und Foldable.
* **Designsystem „C0re Glass“** (Light/Dark/OLED), Onboarding, vollständig **Deutsch + Englisch**.
* **Premium-Player:** Qualitätsauswahl, Geschwindigkeit, Sleep-Timer, Zoom, Smart-Zapping, Statistik-Overlay, Nachtmodus, Bildwiederholraten-Anpassung, Stream-Failover, UDP/RTP-Multicast, **Aufnahme** ungeschützter Live-Streams.
* **Daten & Profile:** Encoding-Erkennung, XMLTV `.xz`, Importbericht, Duplikaterkennung, Profile inkl. **Kinderprofil**, **verschlüsseltes Backup**, **QR-Übertragung** von Quellen.
* **Komfort:** Deep Links (`c0replayer://`), App-Shortcuts, Favoriten-Widget, lokale Empfehlungen „Für dich“.
* **Performance & Sicherheit:** Baseline-Profil-Infrastruktur, Security-Audit ohne kritische/hohe Befunde, Netzwerkhärtung.

---

## 🏗️ Architektur

C0rePlayer setzt auf eine modulare **Clean Architecture** mit **Kotlin**, **Jetpack Compose**, **Dagger Hilt**, **Room (SQLite FTS5/FTS4)** und **AndroidX Media3**:

<details>
<summary><strong>📂 Modulstruktur anzeigen (Gradle-Module)</strong></summary>

```text
C0rePlayer/
├── app-mobile/          # Einstiegspunkt für Smartphones & Tablets (Adaptive Navigation, PiP)
├── baselineprofile/     # Macrobenchmark & Baseline-Profil (nur mit -Pc0re.perf=true)
├── build-logic/         # Gradle Convention Plugins
├── core/
│   ├── model/           # Domain-Modelle
│   ├── designsystem/    # Tokens & Glass-Komponenten
│   ├── common/          # Dispatcher, Result-Wrapper & Hilfsklassen
│   ├── database/        # Room-Datenbank inkl. SQLite FTS5/FTS4-Volltextsuche
│   ├── datastore/       # AES-GCM verschlüsselter Einstellungs- & Credential-Speicher
│   ├── network/         # API-Clients (Xtream, Plex, Jellyfin, Emby, Stremio, OpenSubtitles, Trakt)
│   ├── parsers/         # Speichersichere Streaming-Parser für M3U und XMLTV
│   ├── data/            # SourceSyncRepository & WorkManager Hintergrund-Synchronisation
│   └── player/          # Media3 ExoPlayer-Engine, Multi-View-Pool, Audio-Delay & Cast
└── feature/
    ├── home/            # Startbildschirm, Weiterschauen & Live-Event-Carousels
    ├── livetv/          # 60-FPS 2D-EPG-Zeitleiste, Sender-Editor & PIN-Schutz
    ├── vod/             # Filme & Serien-Detailseiten, Staffel-Matrix & Offline-Downloads
    ├── search/          # Globale Echtzeit-Volltextsuche
    ├── player-ui/       # Touch-HUD, Gestensteuerung, Multi-View-Grid & Untertitel-Styler
    └── settings/        # Quellen-Verwaltung, Hintergrund-Sync-Intervalle & API-Keys
```

</details>

---

## 🛠️ Bauen

**Über CI:** Kein lokales Gradle nötig. GitHub Actions baut und testet jeden Push/PR (`ci.yml`: Unit-Tests, Debug-APK, Lint, Screenshots); Releases (`release.yml`, Tag `v*`) werden signiert und veröffentlicht. Die Debug-APK liegt als Artefakt im jeweiligen CI-Lauf.

**Performance-Messung:** Der manuelle Workflow `perf.yml` (`workflow_dispatch`) misst auf einem Emulator Kaltstart, APK-Größe und Methodenanzahl (Ergebnisse in `PROJECT_STATUS_REPORT.md`).

<details>
<summary><strong>Optional: lokal bauen (JDK 21 + Android SDK)</strong></summary>

```bash
git clone https://github.com/klatschanstalt/C0rePlayer.git
cd C0rePlayer
cp secrets.properties.example secrets.properties   # optional: eigene API-Keys
./gradlew :app-mobile:assemblePlayDebug --no-daemon
```

**Varianten:** `play` (mit Google Cast und vorgebauter FFmpeg-Audio-Erweiterung, GitHub-APK `C0rePlayer-android.apk`) und `foss` (ohne Google-Play-Dienste/Cast, `C0rePlayer-android-foss.apk`, z. B. für F-Droid; gleiche Paket-ID und Signatur). Die `foss`-Variante bindet FFmpeg nur ein, wenn eine selbst gebaute AAR per `-Pc0re.ffmpegAar=<Pfad>` übergeben wird (Bauskript: `scripts/build-ffmpeg-extension.sh`); ohne sie fehlen die Software-Audio-Decoder (AC-3/DTS/…), die App läuft trotzdem.

</details>

---

## 📦 F-Droid

Die Variante `foss` ist für F-Droid vorbereitet (MIT, GMS-frei, reproduzierbar geprüft in `reproducible.yml`). Metadaten-Vorlage: [`metadata/com.c0replayer.mobile.yml`](metadata/com.c0replayer.mobile.yml); Ablauf, AntiFeatures und Lizenzen: [docs/fdroid/README.md](docs/fdroid/README.md).

---

## 🔒 Sicherheit

Keine Werbung, kein Tracking; Zugangsdaten verschlüsselt (Android Keystore). Sicherheitsmodell, Meldeweg und Audit-Ergebnis: [SECURITY.md](SECURITY.md).

---

## 📄 Lizenz

Dieses Projekt steht unter der **[MIT License](LICENSE)** – frei nutzbar, veränderbar und teilbar für jeden.

**FFmpeg-Hinweis:** Für AC3/EAC3/DTS/MP2 nutzt C0rePlayer die Media3-FFmpeg-Audio-Erweiterung, eigens gebaut unter der **LGPL**. Der Build ist im Workflow `ffmpeg-extension.yml` nachvollziehbar. Die App enthält keine DRM-Umgehung.
