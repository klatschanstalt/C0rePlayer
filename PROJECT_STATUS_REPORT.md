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

## Toolchain
AGP 8.7.3 · Gradle 8.11.1 · Kotlin 2.1.0 · Compose BOM 2024.12.01 · Media3 1.5.1 · Room 2.6.1 · Hilt 2.53.1 · compileSdk/targetSdk 35 · minSdk 29.

## Bekannte Mängel (Bestandsaufnahme, Details in MASTERPLAN.md)
- Datenverlust-Risiko bei teilweise fehlgeschlagenem Sync; ungeschwärzte Sync-Fehlermeldungen.
- Cast ohne MIME-Typ (Absturzrisiko, nicht am Gerät verifiziert); MediaSession veraltet nach Player-Neubau.
- Kein FFmpeg-Decoder (AC3/EAC3/DTS nur per Hardware); keine Qualitätsauswahl, Geschwindigkeit, Sleep-Timer, Statistiken.
- Kein App-Icon, kein Splash, kein Designsystem-Modul; UI-Texte hart codiert (nur Deutsch).
- Nicht TV-/D-Pad-tauglich; keine adaptiven List-Detail-Layouts; kein Paging.
- Keine Baseline Profiles; kein Lint in CI.
