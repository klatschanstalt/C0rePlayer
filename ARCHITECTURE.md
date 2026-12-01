# ARCHITECTURE – C0rePlayer

Struktur und Abläufe. Status: `PROJECT_STATUS_REPORT.md`; offener Plan: `MASTERPLAN.md`.

## Module

```
app-mobile ──► feature:* ──► core:data ──► core:database, core:datastore, core:network, core:parsers
    │              │                         │
    │              └──► core:player ◄────────┘ (PlaybackTracker, ContentResolver über core:model)
    └──► core:common, core:model (von allen genutzt)
```

| Modul | Verantwortung |
|---|---|
| `app-mobile` | Application (Hilt, WorkManager, CrashReporter), `MainActivity`, `NavigationSuiteScaffold`, PiP, Deep-Link aus Erinnerungen |
| `core:model` | Domain-Modelle und Schnittstellen (`ContentResolver`, `PlaybackTracker`) |
| `core:common` | Dispatcher, `AppResult`/`AppError`, Text-Normalisierung, Absturzberichte + Schwärzung |
| `core:data` | Quellen-Sync (M3U, Xtream, Plex, Jellyfin, Emby, Stremio, XMLTV), WorkManager-Scheduling, Verbindungstest, Stream-Auflösung, Trakt |
| `core:database` | Room Version 6 (Migrationen 1→6 in `C0reDatabase.ALL_MIGRATIONS`; Profile, Fortschritt pro Profil; Migrationstests), FTS5 (FTS4-Fallback), Batch-Writer (1.000er-Transaktionen) |
| `core:datastore` | AES-256-GCM-verschlüsselter DataStore (Keystore), PIN (PBKDF2) |
| `core:network` | OkHttp/Retrofit-Clients, `UrlRedactor`, tolerante JSON-Dekodierung, `ApiHttpClient` (API-`callTimeout` 180 s, Redirect-Schutz HTTPS→HTTP; Streams nutzen den Basis-Client) |
| `core:parsers` | Streaming-M3U, XMLTV (XmlPullParser), Sport-Klassifikator, `CatchupUrlBuilder` |
| `core:player` | Media3-Engine (`C0rePlayerManager`, `PlayerFactory`), Reconnect, Audio-Delay, Multi-View, Downloads, `MediaSessionService`, anbieterneutrale Cast-Schnittstelle `CastController` (+ `NoOpCastController`); keine GMS-/Cast-Abhängigkeit |
| `core:cast` | Google-Cast-Implementierung von `CastController` (`CastManager`, `C0reCastOptionsProvider`; einziges Modul mit `media3-cast`/`play-services-cast`), nur in der Variante `play` eingebunden |
| `core:designsystem` | Tokens, Glass-Komponenten (Haze, mit Fallback), Theme, Multipreview-Annotationen und `C0rePreviewTheme` |
| `feature:*` | home, livetv (EPG-Grid, Kategorien-Editor), vod, search, player-ui, settings |

## Build-Varianten (Dimension `distribution`)
Gleiche Paket-ID `com.c0replayer.mobile`, gleiche Signatur, kein `versionNameSuffix`; `BuildConfig.DISTRIBUTION` = `play`/`foss`.

| | `play` | `foss` |
|---|---|---|
| Cast | `:core:cast` via `playImplementation`, Hilt-Bindung `CastManager` → `CastController` (`app-mobile/src/play`) | `NoOpCastController` (`app-mobile/src/foss`), Cast-Button ausgeblendet |
| FFmpeg-Audio | vorgebaute AAR aus `app-mobile/libs` (SHA-256-geprüft, CI lädt vom Tag in `media3-decoder-ffmpeg.tag`) | nur mit `-Pc0re.ffmpegAar=<Pfad>` (Quellcode-Build, z. B. F-Droid, `scripts/build-ffmpeg-extension.sh`); sonst ohne Software-Audio-Decoder |
| GMS/Firebase | nur über `:core:cast` | verboten; `scripts/check-foss-deps.sh` (CI) prüft `fossReleaseRuntimeClasspath` |

Tasks: `:app-mobile:assemblePlayDebug|assembleFossDebug`, `testPlayDebugUnitTest|testFossDebugUnitTest`, `lintPlayDebug|lintFossDebug`, `assemblePlayRelease|assembleFossRelease`, `assemblePlayBenchmark`. Release-Assets: `C0rePlayer-android.apk` (play, unverändert) und `C0rePlayer-android-foss.apk`.

## Kernabläufe
- **Sync:** `SyncScheduler` → `SourceSyncWorker` → `SourceSyncRepository` → Parser/Client → `BatchWriter` (syncToken) → `removeStale`.
- **Wiedergabe:** Route → `PlayerViewModel.resolveAndPlay` → `ContentResolver` (Stream-URL, Header) → `C0rePlayerManager.play` → ExoPlayer; Fortschritt/Trakt über `PlaybackTracker`.
- **Absturzberichte:** `CrashReporter` (Uncaught-Handler) + `CrashReportStore` → Dialog beim nächsten Start (geschwärzt).

## Build & Auslieferung
Convention-Plugins in `build-logic`; Versionskatalog `gradle/libs.versions.toml` (einzige Quelle der Bibliotheksversionen). Workflows in `.github/workflows`:

| Workflow | Zweck |
|---|---|
| `ci.yml` | Push/PR: Unit-/Robolectric-/Roborazzi-Tests, Debug-APKs play/foss, Lint, Lizenz-/foss-Prüfung, Testübersicht |
| `qa.yml` | Job `r8-and-sbom` (R8-Konfigurationsanalyse, SBOM), `emulator-smoke` (Start-Smoke play/foss), `device-journeys` (Telefon-/TV-Journeys auf dem Emulator, Perfetto-Triage) |
| `release.yml` | Tag `v*`: `build-release` (signierte APK play/foss, AAB, Validierung, 16-KB-Prüfung, SHA256SUMS), `release-gate` (ruft `release-gate.yml`), `publish` (Provenance, GitHub-Release) |
| `release-gate.yml` | Wiederverwendbar: Emulator-Smoke und Upgrade-Test des Release-Kandidaten |
| `reproducible.yml` | Wöchentlich/manuell: foss-APK zweimal bauen und bitweise vergleichen (optional mit FFmpeg) |
| `perf.yml` | Manuell: Macrobenchmark (Kaltstart, APK-Größe, Methodenanzahl) über `:baselineprofile` |
| `ffmpeg-extension.yml` | Manuell: baut die FFmpeg-Audio-Erweiterung und veröffentlicht unveränderliche Pre-Releases |
| `fastlane-assets.yml` | Manuell: rendert Fastlane-/Store-Bilder |
| `readme-assets.yml` | Manuell: rendert die README-Screenshots und schreibt sie ins Repository |
| `readme-preview.yml` | PR/manuell: Vorschau-Rendering der README |

Release-Prüfungen (Tag/Version, Zertifikat, Assets): Details in `SECURITY.md`.

**FFmpeg-Erweiterung:** `ffmpeg-extension.yml` baut über `scripts/build-ffmpeg-extension.sh` aus festem Media3-Tag, festem FFmpeg-Commit und NDK-Eingabe unveränderliche Pre-Releases `ffmpeg-media3-<media3>-<ffmpeg-sha7>-<ndk>` (nie gelöscht/überschrieben) mit BUILD-INFO, LGPL-/Apache-Texten und NOTICE. Die App-CI lädt über `scripts/fetch-ffmpeg-aar.sh` vom Tag in `app-mobile/libs/media3-decoder-ffmpeg.tag` und prüft `app-mobile/libs/media3-decoder-ffmpeg.sha256`.

## Qualitätssicherung lokal
- `scripts/gradle-local.sh`: einziger erlaubter lokaler Gradle-Einstieg (Regeln in `CLAUDE.md` §3).
- `scripts/render-previews.sh` + `scripts/preview_lint.py`: Compose-Previews aus `src/debug` per Android CLI (Multipreviews in `:core:designsystem`), mit Überlappungs-/Kontrastprüfung.
- `scripts/security-scan.sh`: SBOM, CVE-Scan, Secrets (Berichte in `.qa/`, nicht versioniert).
- `scripts/device-journeys.sh`: Telefon-/TV-Journeys auf einem Emulator (in der CI über `qa.yml`).
- `scripts/trace_summary.py`: fasst Perfetto-Traces (Start, Composition) zusammen.

## Weitere Bausteine
- **Adaptive UI:** Layouts und TV/D-Pad in `app-mobile`/`feature:*` auf Basis von `core:designsystem`.
- **Profile & Kindersicherung:** Profile in DB v3/v4, Kinderprofil filtert PIN-gesperrte Kategorien in Live-TV, VOD, Home, Suche, Player.
- **Backup & Transfer:** Backup-Format `C0RB` (PBKDF2 + AES-256-GCM, Export/Import über SAF); QR-Übertragung einer Quelle (ZXing, optional verschlüsselte Zugangsdaten) auf Basis derselben Krypto.
- **Recommender:** reine Funktion in `core:data` für das lokale Carousel „Für dich“.
- **Einstiegspunkte:** Deep Links `c0replayer://` (`DeepLinks`, `DeepLinkPolicy`), App-Shortcuts (`LauncherIntegration`), Glance-Widget „Favoriten“.
- **Aufnahme:** `RecordingService` + `StreamRecorder` (TS/HLS, ungeschützt) in `core:player`.
- **`:baselineprofile`:** Macrobenchmark-Modul, nur mit `-Pc0re.perf=true` eingebunden; Messung über `perf.yml`.
- **Netzwerksicherheit:** `network_security_config.xml` (Klartext erlaubt, nur System-CAs; Begründung in DECISIONS.md/SECURITY.md).

## Ausblick
Offene Punkte und Grenzen: `MASTERPLAN.md` und `PROJECT_STATUS_REPORT.md`.
