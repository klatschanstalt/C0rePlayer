# MASTERPLAN – C0rePlayer Next Generation

Ausgangsstand: **v1.0.1**; Abschluss: **v2.0.0** (2026-11-29). Ziel: moderne Premium-IPTV-App für Smartphones, Tablets, Foldables und Android TV in **einer** APK – updatefähig (Paket-ID, Signatur, Nutzerdaten bleiben erhalten), 100 % kostenlos, BYOC, ohne Tracking.

**Arbeitsweise:** ein Branch + PR pro Paket, Verifikation ausschließlich über CI, Merge/Tag durch den Nutzer. Status-Legende: ☐ offen · ◐ in Arbeit · ☑ erledigt (CI-verifiziert) · ⊘ blockiert/verschoben (mit Begründung).

## Reihenfolge

```
0 → 1 (v1.0.2) → 2 → 3 → 4 → 5 ∥ 6 → 7 ∥ 8 (v1.5.0) → 9 → 10 → 11 → 12 (v2.0.0)
```

## Arbeitspakete

### ☑ 0 – Doku-Basis
CLAUDE.md (TV erlaubt, CI-only, PR-Workflow), AGENTS.md, ARCHITECTURE.md, DECISIONS.md, SECURITY.md, PROJECT_STATUS_REPORT.md.
**Abnahme:** Dokumente vorhanden, widerspruchsfrei zu CLAUDE.md.

### ☑ 1 – Kritische Fixes → v1.0.2 (PR #5, CI grün)
| Bereich | Fix | Fundstelle |
|---|---|---|
| Sync | `removeStale` nur für erfolgreich geladene Inhaltsarten (Xtream VOD/Serien, Jellyfin-Live, Stremio) – kein Datenverlust bei Teilausfall/`{}`-Antwort | `core/data/.../SourceSyncRepository.kt` |
| Sync | Defektes einzelnes JSON-Element überspringen statt Gesamtabbruch | `core/network/.../XtreamClient.kt` |
| Sync | Lange Importe als Foreground-Worker (`setForeground`, `dataSync`) | `SourceSyncWorker.kt` |
| Datenschutz | `AppError.from` / `HttpStreams.toAppError` schwärzen; `UrlRedactor` erkennt Kurzform `host/user/pass/123.ts` | `core/common/AppError.kt`, `UrlRedactor.kt` |
| Player | Cast: MIME-Typ setzen, nicht castbare Formate (TS) abfangen | `core/player/.../CastManager.kt` |
| Player | MediaSession nach Player-Neubau neu binden | `C0rePlaybackService.kt`, `C0rePlayerManager.kt` |
| Player | Audio-Delay übersteht Sink-Reset; Stille blockweise schreiben | `AudioDelayProcessor.kt` |
| Player | Downloads mit Quellen-User-Agent | `OfflineDownloadManager.kt` |
| Player | Externe Untertitel ohne Re-Prepare/Trakt-STOP | `C0rePlayerManager.kt` |
| Player | Kein Retry bei 401/403/404 | `SmartReconnectLoadErrorPolicy.kt` |
| Sicherheit | Session-Controller nur eigene App + System (Media-Controller, SystemUI) | `C0rePlaybackService.kt` |
| Sicherheit | `dataExtractionRules`/Backup-Regeln: verschlüsselte DataStores ausschließen | Manifest, `res/xml` |
| Sicherheit | PIN-Sperre unabhängig von Wanduhr (elapsedRealtime + Boot-Erkennung) | `ParentalControl.kt` |
| UI | EPG-Jetzt-Linie tickt (minütlicher Takt) | `EpgViewModel.kt` |
**Abnahme:** Regressionstest je Bug, CI grün, Release-APK installierbar über v1.0.1.

### ☑ 2 – Toolchain-Modernisierung (PR #6, CI + signierter Release grün)
Gradle 9.x, AGP 9.x (eingebautes Kotlin), Kotlin 2.4.x, KSP2, Compose BOM aktuell, Media3 1.11.x, Room 2.7+, Hilt aktuell, OkHttp 5, Coil 3.x, Navigation aktuell; compileSdk 37.2 / targetSdk 36; Configuration Cache; Lint (Baseline) in CI. OSV-Scan verschoben nach Paket 12 (benötigt Gradle-Lockfiles). Exakte Versionen aus Maven-Metadaten, Begründung in DECISIONS.md.
**Abnahme:** CI grün, R8-Release baut + Zertifikatsprüfung ok, Migrationstests grün, keine neuen Lint-Fehler.

### ☑ 3 – Designsystem „C0re Glass“ + Branding (PR #7, CI grün, Screenshots geprüft)
Neues Modul `:core:designsystem`: Tokens (Farbe, Typo, Spacing, Radien, Motion), Liquid-Glass-Komponenten mit Fallback (RenderEffect-Blur ab API 31; Scrim/Verlauf auf API 29–30, Low-RAM und „Animationen reduzieren“), eigenständige Light/Dark-Paletten (WCAG AA), OLED-Schwarz, Dynamic Color optional, Skeletons, Empty/Error-States, Haptik, gemeinsame Poster/Karten (Duplikate entfernen). Branding: adaptives + monochromes Vektor-Icon, Splash (`core-splashscreen`), TV-Banner, Notification-Icon, README-/Release-Assets.
**Abnahme:** Roborazzi-Screenshot-Tests aller Komponenten in Light/Dark; Kontrastprüfung dokumentiert.

### ☑ 4 – String-Ressourcen & Mehrsprachigkeit (PR #7, CI grün)
Alle UI-Texte nach `strings.xml` (DE + EN), Locale-abhängige Formatierung, Plurals.
**Abnahme:** Lint `HardcodedText`/`SetTextI18n` ohne Funde; Screenshot-Test EN.

### ☑ 5 – Frontend-Überarbeitung (PR #8, CI grün, 106 Screenshots Phone/Tablet/TV geprüft)
Onboarding, adaptive Layouts (WindowSizeClass, List-Detail für VOD/Settings), Paging3 für große Bibliotheken, Lade-/Fehlerzustände (Home, Live-TV), EPG-Tageswahl, Kategorien Drag & Drop, Einstellungen nach Bereichen + Expertenmodus, Predictive Back, Cutouts/Insets.
**Abnahme:** Screenshot-Matrix Phone/Foldable/Tablet × Light/Dark; Compose-UI-Tests der Kernflows.

### ☑ 6 – Android TV & D-Pad (PR #8; Key-Event-UI-Tests v2.0.3; Gerätetest auf echter TV-Hardware ausstehend)
`LEANBACK_LAUNCHER` + Banner, `touchscreen required=false`, sichtbarer Fokus, Startfokus, D-Pad/Medientasten im Player, 10-Fuß-Layout.
**Abnahme:** UI-Tests mit Key-Events; TV-Screenshot-Tests; Manifest-Prüfung.

### ☑ 7 – Multimedia-Engine (PR #10, CI grün; Gerätetests ausstehend)
**Stand:** ☑ FFmpeg-Audio (7b) · ☑ MIME-Erkennung · ☑ Reconnect VOD · ☑ Stream-Failover · ☑ UDP/RTP + MulticastLock · ☑ Statistik-Overlay · ☑ HDR/DV-Erkennung · ☑ Frame-Rate-Anpassung · ☑ Lautheit/DRC (Nachtmodus) · ☑ Aufnahme (TS/HLS, ungeschützt). Gerätetest ausstehend: Multicast-Netz, HDR/DV-Displays, Display-Moduswechsel auf TV.
FFmpeg-Audio-Decoder (AC3/EAC3/DTS/MP2) über vorgebautes LGPL-Artefakt falls Media3-kompatibel; MIME-Erkennung (Content-Type, Xtream-Muster); Frame-Rate-Anpassung; HDR/DV-Fähigkeitserkennung; UDP/RTP + MulticastLock; Stream-Failover (gleiche `tvg-id`); Reconnect auch VOD; Lautheitsangleichung/DRC; Statistik-Overlay; Aufnahme ungeschützter TS/HLS-Streams. Keine DRM-Umgehung.
**Abnahme:** Unit-/Robolectric-Tests; Hardware-abhängige Punkte als „Gerätetest ausstehend“ dokumentiert.

### ☑ 8 – Premium-Player (PR #11, CI grün; Gerätetests ausstehend)
Qualitätsauswahl (Auto/manuell), Geschwindigkeit, Sleep-Timer, Zoom/Crop, Hintergrundwiedergabe (Option), PiP-RemoteActions, Smart-Zapping (letzter Sender, Vorschau), kontextbezogene Experten-Menüs.
**Abnahme:** ViewModel-/Logiktests; Screenshot-Tests der Overlays Light/Dark.

### ☑ 9 – Quellen & Datenpflege (PR #12, CI grün; Gerätetests ausstehend)
M3U-Encoding-Erkennung (BOM/Latin-1), XMLTV `encoding=` + `.xz`, Importbericht (importiert/übersprungen/fehlerhaft), Duplikaterkennung, verschlüsseltes Backup/Export/Import (Nutzerpasswort), Profile inkl. Kinderprofil (DB v3 + Migrationstest).
**Abnahme:** Importtests mit defekten/großen/Latin-1-Dateien; Backup-Roundtrip; Migrationstest v2→v3.

### ☑ 10 – Zusatzfunktionen (PR #14, CI grün) (je mit Nutzen/Aufwand/Datenschutz-Bewertung in DECISIONS.md)
App-Shortcuts, Glance-Widget „Favoriten“, Deep Links, lokale Empfehlungen, QR-Übertragung (ZXing, ohne Google-Dienste) – nur bei nachweisbarem Mehrwert.

### ☑ 11 – Performance (PR #15, #16; Messwerte im Statusbericht)
Vorher/Nachher: APK-Größe, Methodenanzahl, Kaltstart (Macrobenchmark auf CI-Emulator, falls stabil). Baseline-/Startup-Profile, Compose-Stability-Konfiguration, Main-Thread-Entlastung (MediaCodecList, SimpleCache), Coil-Konfiguration mit gemeinsamem OkHttp.
**Abnahme:** Messwerte in PROJECT_STATUS_REPORT.md.

### ☑ 12 – Sicherheits-Audit & Abschluss → v2.0.0 (PR #17, CI grün)
Audit (`security-audit`/`security-verify`), `network_security_config` (Klartext begründet), Abhängigkeits-CVE-Prüfung, Gesamtprüfung gegen Abschlusskriterien, README/Docs final.
**Abnahme:** Audit ohne kritische/hohe Befunde, CVE-Prüfung dokumentiert, Docs final (Abschlussprüfung in PROJECT_STATUS_REPORT.md).

### ☑ 13 – Build-Varianten `play` / `foss` (v2.5.0, CI 46579432332 grün)
`play` mit Google Cast und vorgebauter FFmpeg-AAR; `foss` ohne Google-Play-Dienste/Cast (No-op hinter Schnittstelle) und mit aus Quellcode gebautem FFmpeg. CI-Prüfung: keine proprietären Abhängigkeiten im `foss`-Abhängigkeitsbaum. Gleiche Paket-ID/Signatur.
**Abnahme:** beide Varianten bauen in der CI, Abhängigkeits-Check grün.

### ☑ 14 – Google Play (v2.6.0; Konto, Signatur-Entscheidung, Upload durch Nutzer)
AAB (`bundlePlayRelease`) in release.yml, CI-Check 16-KB-Seitenausrichtung aller `.so`, Datenschutzerklärung (docs/), Vorlagen für Datensicherheits-Formular, Berechtigungs-Begründungen, Altersfreigabe; Store-Text mit klarem BYOC-Hinweis.
**Abnahme:** AAB als Artefakt, 16-KB-Check grün. Konto, Signatur-Entscheidung und Upload durch den Nutzer.

### ☑ 15 – F-Droid (reproduzierbar, Lauf 46587443549; Aufnahme-Antrag durch Nutzer)
Keine Binärdateien im `foss`-Build, FFmpeg per Skript aus fester Version mit Prüfsumme, reproduzierbarer Build, Tag-basierte Updates, Vorlage `metadata/com.c0replayer.mobile.yml`, Lizenzprüfung aller Abhängigkeiten.
**Abnahme:** `foss`-Build aus sauberem Checkout reproduzierbar. Aufnahme-Antrag durch den Nutzer.

### ☑ 16 – Fastlane-Metadaten (v2.6.0)
`fastlane/metadata/android/{de-DE,en-US}/` (Titel, Kurz-/Langbeschreibung, Changelogs je versionCode aus CHANGELOG), Icon, Feature-Grafik, Screenshots Phone/Tablet/TV aus Roborazzi mit Beispieldaten.
**Abnahme:** Struktur vollständig und von F-Droid/Play lesbar.

### ☑ 17 – QA-Umgebung, Previews, SBOM (PR #49; CI 46637398187, QA 46637398440 grün)
Lokaler begrenzter Gradle-Wrapper, strikter Configuration Cache, Compose-Previews mit automatischer Layoutprüfung, Warnungsabbau, SBOM/Grype/gitleaks, `qa.yml`. Details: DECISIONS.md (2026-12-01).
**Abnahme:** CI und QA grün; Release-Dispatch 46637393431: R8/AAB/Signatur unter strengem Configuration Cache erfolgreich, Abbruch erwartungsgemäß am versionCode-Gate (kein Versionssprung).

### ☐ 18 – Folgepakete aus Paket 17
- Textfelder auf `TextFieldState`/`BasicSecureTextField` migrieren (26 Aufrufer, 8 Deprecation-Warnungen; UI-Tests + D-Pad/IME auf Gerät).
- ~~R8-Keep-Regeln straffen~~ geprüft (qa.yml-Lauf 46637398440): Optimierung 98,13 %, Shrinking 98,35 %, App-Regeln < 0,8 % Wirkung, subsumierte Regeln nur in Bibliotheken → kein Handlungsbedarf.
- GlassChip-Touchziel auf 48 dp (`minimumInteractiveComponentSize`) – Designentscheidung des Nutzers.
- Optional: französische Übersetzung (Previews prüfen FR bereits, derzeit Fallback EN).

## Externe Grenzen
Nicht in CI prüfbar (Gerätetest durch Nutzer): Hardware-Decoder, HDR/Dolby Vision, Audio-Passthrough, Bildwiederholraten, reale Provider, reale TV-Geräte, Akkuverbrauch. Kostenpflichtige Dienste oder neue Signaturschlüssel nur nach Rückfrage.
