# PROJECT STATUS REPORT

Aktueller, **verifizierter** Projektstand (Single Source of Truth). Historie: `CHANGELOG.md` (Releases), `DECISIONS.md` (Entscheidungen), Git. Stand: 2026-12-01.

## Version
- Veröffentlicht: **v2.7.1** (`versionCode 14`), GitHub-Release; `release.yml` 46740983412 grün (Build, Emulator-Gate, Publish).
- Artefakte geprüft: SHA256SUMS für APK play/foss und AAB, AAB valide (bundletool), APK `versionCode 14`/`versionName 2.7.1`/targetSdk 37 (`aapt2`), Signatur v2 mit Zertifikat `6392…d374` (= `release/signing-cert.sha256` = F-Droid `AllowedAPKSigningKeys`).
- `main` enthält zusätzlich (noch unveröffentlicht): Listen-`contentPadding` (Edge-to-Edge), Multicast-/UDP-Tests, Geräte-Journeys inkl. Tastatur im Glas-Dialog.

## Toolchain
Gradle 9.9.3 · AGP 9.5.3 · Kotlin 2.4.21 · KSP 2.3.14 · Compose BOM 2026.11.01 (Material3 1.5.0) · Media3 1.11.1 · Room 2.8.5 · Hilt 2.60.1 · OkHttp 5.5.1 · compileSdk 37.2 · targetSdk 37 · minSdk 29. Configuration Cache strikt (`problems=fail`), über alle Varianten verifiziert (Speichern + Wiederverwenden).
Lokal (VPS): nur `scripts/gradle-local.sh` (kein Daemon, 2 Worker, isolierter `GRADLE_USER_HOME=.gradle-local`, gemeinsamer Cache read-only); Release/R8/Benchmark lokal gesperrt. JDK 21, SDK `/opt/android-sdk` (NDK r28c/r30, CMake 4.1.2), Android CLI 1.1.16919734 (`cmdline-tools/latest/bin/android`), bundletool 1.18.3, Syft 1.57.2, Grype 0.122.1, Trivy 0.76.2, gitleaks, ShellCheck, Playwright. Der VPS hat kein KVM und kein Gerät: Emulatoren laufen nur in der CI.

## Qualität (CI auf `main` grün)
- **Unit-/Robolectric-Tests:** 723, 0 Fehler, 0 übersprungen (ci.yml-Testübersicht). Enthält Compose-UI-, Roborazzi- (127 Screenshots Phone/Tablet/TV × Hell/Dunkel), Migrations-, Kontrast-/Touch-Ziel- und Socket-Tests (`UdpStreamDataSourceTest`: Unicast, RTP, Multicast-Gruppenbeitritt). Keine instrumentierten Tests (`androidTest`).
- **Warnungen:** Kotlin 0; Lint 3 begründete Hinweise (Klartext-Netzwerkkonfiguration für IPTV, TV-Banner-Vektor, Baseline-Info); ShellCheck ohne Befund.
- **Compose-Previews:** 32 Funktionen → 151 PNG + Komponentenbaum per Android CLI ohne Emulator (`scripts/render-previews.sh`), automatische Prüfung auf Überlappung/Abschneiden/Kontrast. FR ohne Übersetzung (Fallback EN, Nutzerentscheidung).
- **Emulator (qa.yml, API 34):**
  - Start-Smoke play/foss (Benchmark-APK): kein Absturz/ANR.
  - Telefon-Journey: Onboarding per Touch, Deep Link, Bildschirmtastatur (Eingabe, Ausblenden; Glas-Dialog bleibt über der Tastatur), Querformat.
  - TV-Journey: Leanback-Eintrag, Bedienung nur per D-Pad, Startfokus, Fokuswechsel, Zurück.
  - Perfetto-Triage (`scripts/trace_summary.py`): `bindApplication` 47 ms, `onCreate` ≈ 106 ms, Composition 30–77 ms; der lange erste Frame (≈ 2 s) entsteht im Software-GL des GPU-losen Emulators, kein blockierender App-Code. Belastbare Start-/Ruckelwerte nur auf echter Hardware.
- **R8:** Optimierung 98 %, Shrinking 98 %, Obfuskierung bewusst aus. Reproduzierbarkeit: foss-APK bit-identisch (`reproducible.yml`).

## Sicherheit
- SBOM CycloneDX 1.6 + SPDX 2.3 aus den aufgelösten Gradle-Graphen inkl. transitiver Abhängigkeiten und nativer `.so` (foss 264 / play 288 Bibliotheken); Syft am fertigen APK findet keine Pakete (R8 entfernt Maven-Metadaten), daher ist die Gradle-SBOM maßgeblich. Grype 0 bekannte CVEs (Guava ≥ 33.8.0 per Constraint), Trivy-Gegenprüfung identisch, gitleaks 0 Funde. Keine CVE-Prüfung nativer Bibliotheken. Ablauf: `scripts/security-scan.sh`, Berichte in `.qa/security/` (nicht versioniert).
- Manifest/IPC: Backup aus, `dataExtractionRules`/`networkSecurityConfig` gesetzt; exportiert nur Launcher, Widget-Receiver und Playback-Service (Controller-Prüfung); PendingIntents IMMUTABLE/explizit; Erinnerungs-Intents laufen wie Deep Links durch `DeepLinkGate` (PIN/Profil). foss frei von GMS/Firebase/Cast.
- JNI: kein eigener Code; vorgebaute FFmpeg-JNI per SHA-256 gepinnt, mit RELRO/BIND_NOW/Stack-Protector.
- Play-Richtlinien (play-policy-insights): konform. F-Droid: `fdroid lint` 2.4.6 ohne Befund, Rezept kanonisch inkl. 2.7.1/14.

## Distribution
AAB mit ABI-/Dichte-Splits, native Libs unkomprimiert, 16-KB-Ausrichtung; Play-Download je Gerät ≈ 5,9 MB (Universal-APK ≈ 18 MB, foss ≈ 10 MB). Fastlane-Metadaten DE/EN. Nicht erfolgt (Nutzer): Play-Upload, F-Droid-Antrag, GitHub Pages für die Datenschutzerklärung.

## Gerätetests
Bisher nur durch den Nutzer: Xiaomi 25028RN03Y, Android 15 (v1.0.1) – Installation, Quellen-Import, Wiedergabe Film/Serie/Live ok.
Ausstehend (nur mit echter Hardware/Netz): Cast, Multicast im echten IPTV-Netz (IGMP/`MulticastLock`), Start-/Ruckelwerte auf GPU-Hardware, Android-TV-Hardware, Foldables, HDR10/Dolby Vision, Audio-Passthrough, Display-Moduswechsel, Widget/QR-Scanner/Shortcuts, Backup-Roundtrip, Aufnahme bei Anbietern mit Verbindungslimit, echte Glas-Unschärfe.

## Bekannte Grenzen
- Widget aktualisiert nur bei laufender App.
- Backup ohne Kindersicherungs-PIN, OpenSubtitles-/Trakt-Zugänge und Wiedergabefortschritt.
- Kein SSM-Multicast; DASH/RTSP nicht aufnehmbar.
- Kein Datenschutz-Link in den Einstellungen (Datenschutzerklärung: `docs/privacy-policy.md`).
- `.claude/skills/` (16 Android-Skills) ist nicht versioniert.
