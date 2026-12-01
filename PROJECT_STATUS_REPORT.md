# PROJECT STATUS REPORT

Enthält ausschließlich **verifizierte** Fakten. Stand: 2026-12-01, `main` = v2.7.1 (`versionCode 14`, targetSdk/compileSdk 37; geprüft am veröffentlichten Release-APK v2.7.1 per `aapt2 dump badging`). Änderungen auf offenen Branches gelten erst nach grüner CI.

## QA-Umgebung, Previews, Sicherheit (PR #49, Branch `qa/devenv-preview-security`, Stand 5f0dfd0)
**CI auf 5f0dfd0:** `ci.yml` 46648019756 grün (Unit-Tests, Debug-APKs play/foss, 16 KB, Roborazzi, Lint, Lizenzen), `qa.yml` 46648019602 grün (R8-Analyse, SBOM), `reproducible.yml` 46648038300 grün (foss-APK bit-identisch). Auf dem Vorgängerstand 88d03ff: `release.yml`-Dispatch 46637393431 – R8 play/foss, AAB, Signatur, 16-KB-Prüfung unter strengem Configuration Cache erfolgreich, Abbruch erwartungsgemäß am Gate „versionCode 12 nicht größer als Vorgänger 12“ (kein Versionssprung, nichts veröffentlicht). PR #49 gemergt (bf97a0f).
**Emulator (perf.yml, API 34, Macrobenchmark, App-Start):** je 2 Läufe Branch/main am selben Tag – Branch 2530 / 2114 ms, main 2162 / 2678 ms (Median timeToInitialDisplay mit Baseline-Profil): keine messbare Regression, hohe Runner-Streuung (Werte vom 30.11. ~650 ms nicht vergleichbar).
**Lokal (VPS, `scripts/gradle-local.sh`, `configuration-cache-problems=fail`):** 716 Unit-/Robolectric-Tests (inkl. neuer Touch- und Kontrasttests), 0 Fehler; Debug-APKs play/foss; Lint play/foss; Roborazzi-Aufnahme; `dependencies`, POM- und SBOM-Init-Skripte; Release/Bundle/Benchmark per Dry-Run. Ressourcen: voller Lauf ab `clean` 6–8 min, Spitze 6,1 GB von 7,7 GB RAM.
**Configuration Cache:** dauerhaft strikt (`org.gradle.configuration-cache.problems=fail`).
**Compose-Previews:** 32 Funktionen → 151 PNG + Komponentenbaum-JSON per Android CLI ohne Emulator (`scripts/render-previews.sh`, App: `:app-mobile@fossDebug`). Automatische Prüfung (strikt): 0 Überlappungen/abgeschnittene Texte; 7 Kontrast-Hinweise, sämtlich geprüfte Fehlalarme (deaktivierter Button, verschobener Detailbereich). FR: keine Übersetzung, Fallback Englisch (Nutzerentscheidung 2026-12-01).
**Durch Previews gefundene und behobene Fehler:** eckige Fokus-/Ripple-Fläche und Text über dem Fokusrahmen bei D-Pad-Fokus (PosterCard, Weiterschauen, EPG-Sender/-Sendungen, Mini-Player, Schalterzeilen); Kontrast ausgewählter Nav-/Tab-Texte (hell 3,6:1, dunkel 4,49:1) und „Alle anzeigen“ auf Ambient-Verlauf (~3,6:1) → ≥ 4,5:1 (Tests). Filter-Chips: Touch-Fläche 48 dp (Nutzerentscheidung, Test).
**Warnungen:** Kotlin-Produktivcode und Tests: 0 (vorher 22 + 15; u. a. Textfelder auf TextFieldState/BasicSecureTextField, Media3 1.11, Material3 1.5, Compose-Test v2). Lint: 58 → 3 Hinweise + Baseline-Info, Rest begründet (Klartext-Netzwerkkonfiguration für IPTV, TV-Banner-Vektor in Pflichtgröße). ShellCheck: alle Skripte sauber.
**Sicherheit:** SBOM CycloneDX 1.6 + SPDX 2.3 aus aufgelösten Graphen: foss 264 / play 288 Bibliotheken + 8 / 12 native `.so`. Grype (DB 2026-12-01): vorher 1 High (Guava 33.3.1, GHSA-xxph-c9ww-hj94, transitiv über Media3), nach Constraint (jetzt ≥ 33.8.0) **0 bekannte CVEs**; Trivy-Gegenprüfung identisch. gitleaks: 0 Funde (Historie + Arbeitsverzeichnis). Release-Manifest: Backup aus, `dataExtractionRules`/`networkSecurityConfig` gesetzt, exportiert nur Launcher, Widget-Receiver, Playback-Service (Controller-Prüfung `isTrusted`) und permission-geschützte Bibliotheks-Komponenten; foss frei von GMS/Firebase/Cast. Signatur v2, Zertifikat `6392…d374` = `release/signing-cert.sha256` = F-Droid `AllowedAPKSigningKeys`. Keine eigene JNI (nur vorgebaute FFmpeg-JNI). Nicht abgedeckt: CVE-Prüfung nativer Bibliotheken.
**Distribution (v2.6.0-Artefakte + Branch):** AAB valide (bundletool 1.18.3), ABI-/Dichte-Splits, native Libs unkomprimiert, 16-KB-Ausrichtung; Play-Download je Gerät ≈ 5,9 MB (Universal-APK 18,0 MB, foss 10,4 MB); 32-bit-FFmpeg 4 KB (Warnung). R8: Optimierung 98,13 %, Shrinking 98,35 %, Obfuskierung bewusst aus. F-Droid-Rezept konsistent (v2.6.0/12, Tag, FFmpeg aus gepinnten Quellen, keine Binärdateien), Reproduzierbarkeit bestätigt.
**Toolchain (funktional geprüft):** JDK 21, Gradle 9.9.3, Android CLI 1.1.16919734, SDK-Build-Tools/apksigner/aapt2, NDK r28c (16-KB-Linkage geprüft) und r30, Clang, CMake 4.1.2, Ninja 1.12.1, FFmpeg/FFprobe, Node/npm/pnpm, Playwright 1.65.1 + Chromium (nur README-Workflow), jq, ShellCheck, Syft, Grype, Trivy, gitleaks, bundletool. ADB nicht gestartet (startet einen Server-Daemon; kein Gerät vorhanden, CLAUDE.md §0).
**Emulator-UI-Smoke (qa.yml 46653287955, API 34):** release-artige Benchmark-APKs play und foss frisch installiert und gestartet: Prozess läuft, kein Absturz/ANR, UI im uiautomator-Dump sichtbar.
**Play-Richtlinien (Skill play-policy-insights, 9 Prüfziele):** Status konform; Hinweise: Foreground-Service-Deklaration in der Play Console (in docs/play bereits beschrieben) und fehlendes `onTimeout` im Aufnahmedienst (dataSync-Limit Android 15+) → behoben (Aufnahme wird regulär finalisiert, Nutzer benachrichtigt). Bericht lokal in `.qa/play-policy/`.
**F-Droid:** `fdroid lint` (fdroidserver 2.4.6, offizielle Kategorienliste) ohne Befund; Rezept in kanonischer `rewritemeta`-Form inkl. Build 2.7.0/13.
**Release v2.7.1 (versionCode 14, veröffentlicht):** Kindersicherungs-Fix (Erinnerungs-Intent), Modifier.Node/contentType, adjustResize; CHANGELOG, Fastlane-Changelogs DE/EN (14.txt), F-Droid-Rezept (fdroid lint/rewritemeta 2.4.6 ohne Befund).
**Nicht durchführbar (kein Gerät auf dem VPS):** D-Pad-Fokus und Cast (`RemoteCastPlayer`) auf echter Hardware, Multicast mit neuer Join-API im echten Netz, Benachrichtigungsrecht auf Android 13+, Textfeld-Eingabe/IME auf Geräten (Robolectric-Tests grün).
**Release:** v2.7.0 veröffentlicht über `release.yml` 46703583219 (Tag auf bf97a0f): build-release, release-gate (Emulator) und publish grün; Details im Release-Abschnitt.

**Nachweise Werkzeuge & Konfiguration (2026-12-01, lokal):**
- *Configuration Cache:* `problems=fail` aktiv; 12 Tasks über alle Varianten (Debug/Release/Benchmark, play/foss inkl. Unit-Tests, Lint, AAB) per Dry-Run: Lauf 1 „entry stored“ (24 s), Lauf 2 „entry reused“ (11 s), 0 Probleme. Warnmodus damit ersetzt.
- *Cache-Isolation:* `GRADLE_USER_HOME=.gradle-local` (5,5 GB), gemeinsamer Cache nur read-only (`GRADLE_RO_DEP_CACHE`), `--no-daemon`, nach Läufen 0 Gradle-/Kotlin-Daemons aktiv. Cache-Pfade unverändert.
- *Toolchain (Funktion geprüft):* Android CLI 1.1.16919734 (`cmdline-tools/latest/bin/android`, nicht im PATH; preview/analyze/skills), JDK 21.0.13, Gradle 9.9.3, NDK r28c + r30, CMake 4.1.2/Ninja, Clang 21 (NDK), FFmpeg/FFprobe 7.1.5, Node 24.22.3/npm 11.19.1/pnpm 12.25.1, jq 1.7, Playwright 1.65.1 (Chromium 159 headless gestartet; Import nur über absoluten Pfad, global installiert), ShellCheck 0.10.0 (13 Skripte + Statusline ohne Befund), Bundletool 1.18.3 (`validate` v2.7.0-AAB ok), Syft 1.57.2 (SBOM-Konvertierung; APK-Inventar liefert 0 Pakete, da R8 die Maven-Metadaten entfernt – maßgeblich ist daher die Gradle-SBOM), Grype 0.122.1, Trivy 0.76.2. ADB 1.0.41 vorhanden, Server nicht gestartet (Daemon-Verbot). Keine globalen Installationen.
- *Skills:* alle 16 unter `.claude/skills/` mit gültigem Frontmatter erkannt (Claude Code und `android skills list`), lokale Referenzen auflösbar, alle 8 Python-Skripte syntaktisch gültig, protobuf 7.36 in `.qa/venv`. Ausgeführt mit Ergebnis: play-policy-insights (konform), r8-analyzer (98 % Optimierung), android-cli, media3-cast-integration (RemoteCastPlayer); als Code-Audit (nur lesend, je Skill-Checkliste) zusätzlich:
  - *android-intent-security:* **behoben** – Erinnerungs-Intent `ACTION_PLAY_CHANNEL` (MainActivity exportiert) umging `DeepLinkGate`/PIN-Sperre; läuft jetzt durch das Gate, nur beim echten Start. PendingIntents IMMUTABLE/explizit, Deep-Link-Parser begrenzt, Playback-Service prüft Controller.
  - *android-permissions-security:* keine eigenen Permissions/Provider; vermeintliche Befunde geprüft und verworfen (PiP-Receiver über `ContextCompat` geschützt, `RECEIVE_BOOT_COMPLETED` für `PlatformScheduler` nötig, CAMERA aus zxing-Manifest).
  - *android-jni-security:* kein eigener JNI-Code; FFmpeg-JNI per SHA-256 gepinnt, `.so` mit RELRO, BIND_NOW, Stack-Protector (readelf).
  - *anr-audit-and-fix:* kein Main-Thread-Blocking; einziges `runBlocking` auf ExoPlayer-Ladethread (OfflineDownloadManager).
  - *jetpack-compose-performance:* **behoben** – Fokusrahmen-Animation las Alpha in der Composition (Recomposition pro Frame je Karte), jetzt Draw-Phase; **behoben** – `c0reFocusIndication`, `pressScale`, `skeleton` von `Modifier.composed` auf `Modifier.Node` umgestellt (Skalierung/Rahmen/Shimmer ohne Recomposition, neue Locals `LocalC0reColorScheme`/`LocalC0reShapes`, Tests `ModifierNodeTest`); `contentType` in 19 Lazy-Listen. Roborazzi vorher/nachher: 114/127 Bilder byte-identisch, 13 mit max. 1–2/255 Farbabweichung (Kantenglättung), 0 Pixel > 8 – optisch unverändert. Lokal 719 Tests, 0 Fehler; Lint unverändert 3 begründete Hinweise. Baseline-Profil und Stabilitätskonfiguration vorhanden.
  - *edge-to-edge:* **behoben** – `windowSoftInputMode=adjustResize`. IME in Glas-Dialogen per Emulator-Journey verifiziert (PIN-Dialog: Dialog rückt über die Ziffern-Tastatur, unterstes Feld und Schaltflächen sichtbar; qa.yml 46748801190). **behoben (Freigabe des Nutzers)** – Scaffold-Padding als `contentPadding` der Listen (Home, Live-TV-Kanalliste, VOD-Browser inkl. Zweispalter, Downloads, Suche, Kategorie-Editor; Hilfen in `designsystem/layout/PaddingValuesExt.kt`): Inhalte scrollen unter Topbar bzw. fixierte Kopfzeilen, letztes Element vollständig erreichbar. Multi-View (fixes 2×2-Raster) und EPG-Raster unverändert. Roborazzi in Ruhelage 127/127 byte-identisch; 723 Tests grün, Lint unverändert.
  - *adaptive / navigation-3 / navigation-event:* abweichend per Architekturentscheidung (Navigation Compose 2 mit typsicheren Routen, eigene Glas-Shell statt NavigationSuiteScaffold, `configChanges` für unterbrechungsfreie Wiedergabe); Predictive Back aktiv, 4× `BackHandler` (Legacy-API, funktionsfähig).
  - *agp-9-upgrade:* vollständig umgesetzt (AGP 9.5.3, eingebautes Kotlin, keine Alt-Flags).
  - *testing-setup:* Unit/Robolectric/Compose-UI/Roborazzi/Migration/Macrobenchmark vorhanden; Lücken: keine instrumentierten Tests, keine State-Restoration-Tests.
  - *android-profiler:* ausgeführt über Perfetto in der CI-Journey (siehe Geräte-Journeys).
  `.claude/skills/` ist nicht versioniert.
- *Subagents:* 4× code-scout für die Skill-Audits (Intent/Permission, JNI/ANR, Compose/Edge-to-Edge, Adaptive/Nav/AGP/Testing), isolated-builder (Lint/Plurals/Strings, RecordingService-Timeout – nachkorrigiert), Policy-Worker/Critic-Agenten für play-policy-insights, code-scout für Recherche; keine rekursive Delegation, lokale Builds nur durch den Haupt-Agent.

**Geräte-Journeys (qa.yml `device-journeys`, CI-Emulator API 34 mit KVM; Lauf 46734836352, Freigabe des Nutzers für ADB/Emulatoren):** der VPS selbst hat kein KVM/keine CPU-Virtualisierung und kein angeschlossenes Gerät – lokal nicht ausführbar.
- *Telefon (play, Pixel 6):* Onboarding per Touch, Suche per Deep Link, Bildschirmtastatur erscheint/übernimmt Eingabe/blendet per Zurück aus, Glas-Dialog (PIN) bleibt über der Tastatur, Querformat ohne Absturz, kein Absturz/ANR. Kaltstart (Emulator ohne GPU, Richtwert) Median ≈ 1,8–2,3 s, mit `speed-profile` kaum schneller.
- *TV (foss, Android TV):* Leanback-Eintrag, Onboarding nur per D-Pad (Fokus „Later“, DPAD_CENTER), Startfokus „Home“, D-Pad wechselt über 6 Fokusziele (Rail, Suche, Aktion), Zurück ohne Absturz.
- *Perfetto (android-profiler-Triage, `scripts/trace_summary.py`):* kein Datenverlust; `bindApplication` 47 ms, `MainActivity.onCreate` ≈ 106 ms, Composition 30–77 ms. Längster Frame (erster Frame, ≈ 2,1 s): Main-Thread schläft, während der RenderThread in `flush commands` (≈ 1,8 s) hängt – Software-GL (SwiftShader) des GPU-losen Emulators, kein blockierender App-Code. Belastbare Start-/Jank-Werte nur auf echter Hardware.
- *Benchmark-Build* jetzt `profileable` (Release unverändert).
- *Multicast/UDP/RTP:* `UdpStreamDataSourceTest` mit echten Sockets – Unicast-TS, RTP-Entpackung, Multicast-Gruppenbeitritt und Empfang, fehlender Port. In CI ausgeführt (ci.yml 46755345241: 723 Tests, 0 Fehler, 0 übersprungen); auf dem VPS übersprungen, da der Host Multicast nicht lokal zustellt (auch ohne App-Code geprüft). Offen bleibt der Test im echten IPTV-Netz (IGMP über Router/WLAN, `MulticastLock`).
- *Nicht im Emulator testbar:* Cast (kein Empfänger) – Gerätetest durch den Nutzer.

## Release
| Version | Status | Verifikation |
|---|---|---|
| v2.7.1 | aktuell, GitHub-Release 2026-12-01 (`versionCode 14`) | `release.yml` 46740983412 grün (Build, Emulator-Gate, Publish); PR-CI inkl. Geräte-Journeys grün; Prüfsummen APK play/foss + AAB lokal bestätigt, AAB valide (bundletool), Zertifikat `6392…d374` identisch für play und foss |
| v2.7.0 | Vorgänger (`versionCode 13`) | `release.yml` 46703583219 grün (Build, Emulator-Gate, Publish); Assets: APK play/foss, AAB, Mapping, Abhängigkeitsliste, SHA256SUMS; Prüfsummen lokal bestätigt; Signatur v2, Zertifikat `6392…d374` identisch für play und foss |
| v2.3.0 | Vorgänger (`versionCode 9`) | CI grün (PR #35) |
| v2.0.0 | Vorgänger | CI grün (Paket 12) |
| v1.0.1 | Vorgänger | CI grün; signierte APK `versionCode 2`, Zertifikat SHA-256 `6392…d374` identisch mit v1.0.0; Download HTTP 200 |

## Gerätetests (durch Nutzer)
| Gerät | Android | Ergebnis |
|---|---|---|
| Xiaomi 25028RN03Y | 15 (API 35) | Installation, Quellen-Import, Listen/Details ok; Wiedergabe Film/Serie/Live ok (diag-2-Build mit Fix aus v1.0.1) |

## Tests (CI, `testDebugUnitTest`)
112 JVM-Testklassen (`src/test`, inkl. Robolectric) sowie 16 Dateien mit Compose-UI-Tests (Robolectric) und Roborazzi-Screenshots; keine instrumentierten Tests (`androidTest`). Grün auf `main` laut CI zu PR #35; neue Branches erst nach eigenem CI-Lauf.

## Toolchain (auf `main`)
Gradle 9.9.3 · AGP 9.5.3 · Kotlin 2.4.21 · KSP 2.3.14 · Compose BOM 2026.11.01 (Material3 1.5.0) · Media3 1.11.1 · Room 2.8.5 · Hilt 2.60.1 · OkHttp 5.5.1 · compileSdk 37.2 · targetSdk 37 · minSdk 29. Lokal: JDK 21.0.13, SDK `/opt/android-sdk` (Build-Tools 34–37, Plattformen 35–37.2, NDK r28c/r30, CMake 4.1.2, Ninja 1.12.1), Android CLI 1.1.16919734, bundletool 1.18.3, Syft 1.57.2, Grype 0.122.1, Trivy 0.76.2, gitleaks 8.30.1.

## PRs
#4–#11 (Pakete 0–8) am 2026-11-30 nach `main` gemergt (CI auf main grün). Paket 9: #12, #13. Paket 10: #14. Paket 11: #15, #16. Paket 12: #17.

## Paket 7 – Multimedia-Engine (Branch `feat/player-engine`, CI-Lauf 46343446670 grün: Unit-Tests, Debug-APK, Screenshots, Lint)
FFmpeg-Audio (LGPL, eigener Build), MIME-Erkennung, Reconnect VOD, Stream-Failover (gleiche `tvg-id`), UDP/RTP + MulticastLock, Statistik-Overlay (Experte), HDR/DV-Erkennung, Bildwiederholraten-Anpassung, Nachtmodus (DRC), Aufnahme ungeschützter TS/HLS-Streams.
Nicht verifiziert (Gerätetest ausstehend): Multicast im echten Netz, HDR/DV-Displays, Display-Moduswechsel auf TV, Aufnahme bei Anbietern mit Verbindungslimit, FFmpeg-Decoder auf Geräten ohne Hardware-AC-3/DTS.

## Paket 11 – Performance (CI 46361291694 grün; Perf-Workflow-Lauf 46364060158, Emulator API 34 x86_64)
Benchmark-APK (R8, debug-signiert): 17,8 MB (Download 8,4 MB), 41 524 definierte / 47 041 referenzierte Dex-Methoden.
Kaltstart (timeToInitialDisplay, Median): ohne Kompilierung 1174 ms, mit Baseline-Profil 1167 ms (−0,6 %, im Rauschen). Das handgeschriebene Wildcard-Profil bringt auf dem Emulator keinen messbaren Gewinn; nächster Schritt: Profil per `BaselineProfileGenerator` erzeugen und einchecken.
Maßnahmen: profileinstaller, Compose-Stabilitätskonfiguration (`core.model`), Codec-Inventar einmalig im Hintergrund, globaler Coil-Loader mit gemeinsamem OkHttp (20 % Memory, 128 MB Disk), StrictMode im Debug. Vorher-Werte vor Paket 11 nicht messbar (benchmark-BuildType existierte nicht); Messung künftig per `perf.yml` (workflow_dispatch) wiederholbar.

## Paket 10 – Zusatzfunktionen (Branch `feat/extras`, CI-Lauf 46359114234 grün)
Deep Links (`c0replayer://channel|vod|search|livetv`), App-Shortcuts (statisch + zuletzt gesehene Kanäle), Glance-Widget „Favoriten“, lokales Carousel „Für dich“, QR-Übertragung von Quellen (ZXing, optional verschlüsselte Zugangsdaten, FLAG_SECURE), Kinderprofil-Sperre im Player.
Offen: Favoriten global statt pro Profil; Widget aktualisiert nur bei geöffneter App; Gerätetests (Widget, Scanner, Shortcuts) ausstehend.

## Paket 9 – Quellen & Datenpflege (Branch `feat/data-sources`, CI-Läufe 46351733395 und 46353015382 grün)
M3U-Encoding-Erkennung (BOM UTF-8/16, Fallback Windows-1252), XMLTV `encoding=` + `.xz`, Importbericht (übersprungen/Duplikate), Duplikaterkennung pro Import, Profile inkl. Kinderprofil (DB v3, Migrationstest v2→v3; Filter in Live-TV, VOD, Home, Suche), verschlüsseltes Backup (PBKDF2 210k + AES-256-GCM) mit Export/Import über SAF.
Nachgezogen (#13, CI 46356064061): Fortschritt pro Profil (DB v4, Migrationstest v3→v4), Kinderprofil in Kategorie-Editor, VOD-Detail, Downloads; Profil löschen entfernt dessen Fortschritt.
Offen: `failed`-Zähler noch ungenutzt; Backup enthält keine PIN/OpenSubtitles/Trakt-Zugänge/Fortschritt (Jellyfin/Emby melden sich neu an; Umfang wird im Restore-Dialog angezeigt); Duplikat-Set hält URLs im RAM. Gerätetest ausstehend.

## Paket 8 – Premium-Player (Branch `feat/premium-player`, CI-Lauf 46347274873 grün)
Videoqualitätsauswahl (Auto/manuell), Wiedergabegeschwindigkeit, Sleep-Timer (Minuten / Ende des Titels), Pinch-Zoom, Smart-Zapping (letzter Kanal, Zap-Vorschau), PiP-RemoteActions, Einstellung für Hintergrundwiedergabe.
Nicht verifiziert (Gerätetest ausstehend): Zoom auf SurfaceView, Sleep-Timer-Restzeit via Wanduhr, Zap-Vorschau erst nach Caching verfügbar.

## Design-Verifikation (Roborazzi in CI, visuell geprüft)
106 Screenshots: Designsystem-Galerie (Light/Dark/OLED), Home, Live-TV (Liste, EPG, Editor), VOD (Browser, Detail, Downloads), Suche, Einstellungen, Onboarding, App-Shell, Player-Overlay – jeweils Phone (411 dp), Tablet (1280 dp), TV (960 dp) × Hell/Dunkel. Kontrast der Paletten per WCAG-Test abgesichert.
Nicht verifiziert: echte Geräte (Foldables, TV-Hardware, D-Pad-Bedienung), echte Glas-Unschärfe (Screenshots nutzen den Fallback).

## Wartung v2.0.1 (CI 46473486537 grün; Profil-Generierung 46473107182 grün)
Favoriten pro Profil (DB v5), 19 Compose-UI-Tests (Paket-5-Abnahme nun erfüllt), Baseline-Profil-Generierung auf CI. Gerätetests offen.

## Store-Vorbereitung (v2.6.0 + Paket 15)
Play: AAB, 16-KB-Prüfung, Release-Validierung und Emulator-Gate (frisch + Upgrade), SHA256SUMS/Mapping/Abhängigkeitsliste, Datenschutz- und Play-Unterlagen in docs/. F-Droid: foss-Build bit-identisch reproduzierbar (Lauf 46587443549, ohne FFmpeg), fdroiddata-Vorlage in metadata/, Lizenzliste. Fastlane-Metadaten DE/EN. Offen (Nutzer): GitHub Pages für Datenschutzerklärung, Play-Konto/Signatur-Entscheidung/Upload, F-Droid-Antrag, Gerätetests. Technisch verifiziert: foss-APK und selbst gebaute FFmpeg-AAR bit-identisch reproduzierbar (Lauf 46594329202), Lizenzen aller 264 foss-Abhängigkeiten frei (CI 46591008228), F-Droid-Rezept mit srclibs.

## v2.5.0 – Build-Varianten (CI 46579432332 grün)
`play`/`foss`, Google Cast in `:core:cast`, foss-Abhängigkeitsprüfung in der CI, FFmpeg-Build gepinnt (CP-06). Offen: erster Lauf des neuen FFmpeg-Workflows (unveränderlicher Tag), danach .tag/.sha256 aktualisieren; Gerätetest foss-Variante ohne FFmpeg.

## v2.4.0 – Härtung nach Repository-Audit (CI 46572996667, 46573874586 grün)
Audit-Befunde CP-01 bis CP-05 und CP-10 umgesetzt (siehe CHANGELOG/DECISIONS). Offen: CP-06 (Paket 13), CP-07/08 (Paket 14), CP-09 Gerätetests (Upgrade aus alten APKs, Xiaomi Android 15, Android TV, Foldable).

## v2.3.0 – Android 17 (CI 46568534150 grün)
targetSdk 37; Berechtigung „Lokales Netzwerk“ mit Erklärung, Status in den Einstellungen. Übrige Android-17-Änderungen geprüft, ohne Handlungsbedarf. Gerätetest auf Android 17 offen (Berechtigungsdialog, Heimnetz, Multicast, Tablet-Hochformat).

## v2.2.0 (CI 46554275837 grün)
Miniplayer, PiP-Fix, Profilwechsel in Top-Bars, getrennte Filme/Serien-Navigation, Startseite/Einstellungen nach Nutzervorlage, aktive Playlist. Visuell geprüft anhand Roborazzi (inkl. Playlist-Sheets). Gerätetest offen: PiP auf realen Geräten/ROMs, Miniplayer-Gesten.

## v2.1.0 – Redesign „C0re Liquid Glass“ (CI 46534380898 grün)
Designsystem v2 und alle Screens neu gestaltet; drei QA-Runden anhand der Roborazzi-Screenshots (Phone/Tablet/TV, Light/Dark/OLED; Vorher-Lauf 46499693831, Nachher 46534380898): Farbregel durchgehend eingehalten, Kontrast-, Überlappungs- und Breitenfehler behoben. Offen: Gerätetests (Blur, 120 Hz, Haptik, TV-Fokus), kleine Textreste am Rand schmaler EPG-Zellen.

## v2.0.2
Generiertes Baseline-Profil eingecheckt (#30): Kaltstart Median 692 → 651 ms (−5,9 %), APK 17,8 MB, 41 579 Dex-Methoden (Perf-Lauf 46488409793). Dependabot-Updates #18–#26 gemergt, CI und Perf auf main grün.

## Abschlussprüfung v2.0.0
| Paket | Ergebnis | Begründung |
|---|---|---|
| 0 Doku-Basis | erfüllt | Dokumente vorhanden und konsistent mit CLAUDE.md |
| 1 Kritische Fixes | erfüllt | Fixes mit Regressionstests, CI grün |
| 2 Toolchain | erfüllt | CI + signierter R8-Release grün; OSV-Scan in Paket 12 nachgeholt |
| 3 Designsystem | erfüllt | Roborazzi-Screenshots Light/Dark, WCAG-Kontrasttest |
| 4 Strings | erfüllt | DE + EN, Lint ohne Funde |
| 5 Frontend | erfüllt | Screenshot-Matrix (106) und 19 Compose-UI-Tests der Kernflows (v2.0.1); Foldable-Hardware ungetestet |
| 6 Android TV | erfüllt (CI) | Launcher, Fokus, Tasten; Key-Event-UI-Tests für Player-Tasten und D-Pad-Fokus (v2.0.3, Player über Test-Harness ohne Hilt); echte TV-Hardware ungetestet |
| 7 Multimedia | teilweise | Unit-/Robolectric-Tests grün; Hardware-abhängige Punkte ausstehend |
| 8 Premium-Player | teilweise | Logik- und Screenshot-Tests grün; Gerätetest (Zoom, Sleep-Timer) ausstehend |
| 9 Quellen/Datenpflege | erfüllt (CI) | Tests und Migrationen v2→v5 grün; Importbericht mit übersprungen/fehlerhaft/Duplikaten (v2.0.3); Gerätetest offen |
| 10 Zusatzfunktionen | erfüllt (CI) | Bewertungen in DECISIONS.md; Favoriten pro Profil (v2.0.1); Gerätetests (Widget, Scanner, Shortcuts) offen |
| 11 Performance | erfüllt | Messwerte dokumentiert (Baseline-Profil ohne messbaren Gewinn, Folgeaufgabe) |
| 12 Audit & Abschluss | erfüllt | Audit, Netzwerkhärtung, CVE-Prüfung, Docs final |

**Audit-Ergebnis:** keine kritischen oder hohen Befunde. SEC-01..07 (mittel/niedrig) durch Maßnahmen behoben bzw. begründet akzeptiert: `network_security_config` (Klartext begründet, nur System-CAs), Klartext-Warnung, HTTPS→HTTP-Redirect-Schutz, API-`callTimeout` 180 s, Entpack-Limits (2 GiB / XZ 256 MiB), Action-Pinning, Dependabot, Minimal-Rechte in Workflows. Details: SECURITY.md, DECISIONS.md.
**OSV-Abhängigkeitsprüfung:** 14 Pakete ohne Befund; Compose, Navigation, AGP u. a. wurden nicht abgefragt (kein vollständiger Abdeckungsnachweis); Dependabot überwacht weiter.

### Externe Grenzen / Gerätetests ausstehend
- Reale TV-Hardware, D-Pad, Foldables; HDR10/Dolby Vision-Displays, Audio-Passthrough, Display-Moduswechsel.
- Multicast im echten Netz, Aufnahme bei Anbietern mit Verbindungslimit, FFmpeg auf Geräten ohne Hardware-AC-3/DTS.
- Widget, QR-Scanner, Shortcuts, Backup-Roundtrip auf Gerät, Zoom auf SurfaceView, Akkuverbrauch, reale Provider.
- Echte Glas-Unschärfe (Screenshots nutzen Fallback). Bisher getestet: nur Xiaomi (Android 15).

## Bekannte Grenzen
- Favoriten global statt pro Profil; Widget aktualisiert nur bei geöffneter App.
- Backup ohne PIN, OpenSubtitles/Trakt-Zugänge und Fortschritt.
- Baseline-Profil handgeschrieben (Generator als Folgeaufgabe); kein SSM-Multicast; DASH/RTSP nicht aufnehmbar.
