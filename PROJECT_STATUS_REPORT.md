# PROJECT STATUS REPORT

Enthält ausschließlich **verifizierte** Fakten. Stand: 2026-11-29, `main` = v1.0.1.

## Release
| Version | Status | Verifikation |
|---|---|---|
| v1.0.1 | Latest | CI grün; signierte APK `versionCode 2`, Zertifikat SHA-256 `6392…d374` identisch mit v1.0.0; Download HTTP 200 |

## Gerätetests (durch Nutzer)
| Gerät | Android | Ergebnis |
|---|---|---|
| Xiaomi 25028RN03Y | 15 (API 35) | Installation, Quellen-Import, Listen/Details ok; Wiedergabe Film/Serie/Live ok (diag-2-Build mit Fix aus v1.0.1) |

## Tests (CI, `testDebugUnitTest`)
37 Testklassen in 11 Modulen, alle grün (CI-Lauf zu PR #3). Keine instrumentierten, UI- oder Screenshot-Tests.

## Toolchain (Branch `build/toolchain-2026`, PR #6 – CI und signierter R8-Release grün)
Gradle 9.9.3 · AGP 9.5.3 · Kotlin 2.4.21 · KSP 2.3.14 · Compose BOM 2026.11.01 · Media3 1.11.1 · Room 2.8.5 · Hilt 2.60.1 · OkHttp 5.5.1 · compileSdk 37.2 · targetSdk 36 · minSdk 29. Lint in CI (Baseline: 2 Fehler, 7 Warnungen, 1 Hinweis – Altlasten).
Auf `main` (v1.0.1): AGP 8.7.3 · Kotlin 2.1.0 · Media3 1.5.1 · compileSdk/targetSdk 35.

## PRs
#4–#11 (Pakete 0–8) am 2026-11-30 nach `main` gemergt (CI auf main grün). Paket 9: #12, #13. Paket 10: #14. Paket 11: #15, #16.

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
Offen: `failed`-Zähler noch ungenutzt; Backup enthält keine PIN/OpenSubtitles/Trakt-Zugänge/Fortschritt (Jellyfin/Emby melden sich neu an); Duplikat-Set hält URLs im RAM. Gerätetest ausstehend.

## Paket 8 – Premium-Player (Branch `feat/premium-player`, CI-Lauf 46347274873 grün)
Videoqualitätsauswahl (Auto/manuell), Wiedergabegeschwindigkeit, Sleep-Timer (Minuten / Ende des Titels), Pinch-Zoom, Smart-Zapping (letzter Kanal, Zap-Vorschau), PiP-RemoteActions, Einstellung für Hintergrundwiedergabe.
Nicht verifiziert (Gerätetest ausstehend): Zoom auf SurfaceView, Sleep-Timer-Restzeit via Wanduhr, Zap-Vorschau erst nach Caching verfügbar.

## Design-Verifikation (Roborazzi in CI, visuell geprüft)
106 Screenshots: Designsystem-Galerie (Light/Dark/OLED), Home, Live-TV (Liste, EPG, Editor), VOD (Browser, Detail, Downloads), Suche, Einstellungen, Onboarding, App-Shell, Player-Overlay – jeweils Phone (411 dp), Tablet (1280 dp), TV (960 dp) × Hell/Dunkel. Kontrast der Paletten per WCAG-Test abgesichert.
Nicht verifiziert: echte Geräte (Foldables, TV-Hardware, D-Pad-Bedienung), echte Glas-Unschärfe (Screenshots nutzen den Fallback).

## Bekannte Mängel (Bestandsaufnahme, Details in MASTERPLAN.md)
- Datenverlust-Risiko bei teilweise fehlgeschlagenem Sync; ungeschwärzte Sync-Fehlermeldungen (behoben in PR #5, noch nicht auf main).
- Cast ohne MIME-Typ; MediaSession veraltet nach Player-Neubau (behoben in PR #5, noch nicht auf main).
- Kein FFmpeg-Decoder (AC3/EAC3/DTS nur per Hardware); keine Wiedergabe-Statistiken.
- Kein App-Icon, kein Splash, kein Designsystem-Modul; UI-Texte hart codiert (behoben in PR #7, noch nicht auf main).
- Nicht TV-/D-Pad-tauglich; keine adaptiven Layouts; kein Paging (behoben in PR #8, noch nicht auf main).
- Keine Baseline Profiles.
