# Sicherheit – C0rePlayer

## Sicherheitslücken melden
Bitte **keine öffentlichen Issues** für Sicherheitslücken. Nutze die private Meldung über GitHub („Security“ → „Report a vulnerability“) im Repository `klatschanstalt/C0rePlayer`. Wir bestätigen den Eingang so schnell wie möglich.

## Unterstützte Versionen
Sicherheitskorrekturen erhält jeweils das neueste Release auf der [Releases-Seite](https://github.com/klatschanstalt/C0rePlayer/releases).

## Sicherheitsmodell (Kurzfassung)
- **Keine Inhalte, kein Tracking:** Die App enthält keine Werbung, keine Analyse-/Telemetrie-SDKs und überträgt keine personenbezogenen Daten an eigene Server. Netzwerkverbindungen entstehen nur zu vom Nutzer eingetragenen Quellen und optional zu Trakt/OpenSubtitles mit eigenen Schlüsseln.
- **Zugangsdaten:** lokal mit AES-256-GCM verschlüsselt; Schlüssel im Android Keystore (nicht exportierbar). Kindersicherungs-PIN als PBKDF2-SHA256-Hash mit Salt.
- **Protokolle/Absturzberichte:** URLs, Xtream-Pfade, Query-Parameter mit Zugangsdaten und Auth-Header werden geschwärzt. Absturzberichte verlassen das Gerät nur, wenn der Nutzer sie selbst teilt.
- **Klartext-HTTP:** viele IPTV-Quellen bieten nur HTTP an; ein HTTPS-Zwang würde die Kernfunktion brechen. Daher `network_security_config.xml` mit `cleartextTrafficPermitted="true"`, aber nur System-CAs als Vertrauensanker (User-CAs nur in Debug-Builds). Beim Anlegen/Bearbeiten einer `http://`-Quelle zeigt die App einen Warnhinweis. HTTPS→HTTP-Redirects werden bei API-Aufrufen abgebrochen (nicht bei Streams).
- **Netzwerk-Limits:** API-Aufrufe haben ein `callTimeout` von 180 s (abgeleiteter Client); Streaming-Datenquellen (Media3) nutzen den Basis-Client ohne Gesamt-Timeout. Entpackte gzip/xz-Playlists/EPG sind auf 2 GiB begrenzt, der XZ-Decoder auf 256 MiB Speicher.
- **CI-Lieferkette:** Standard ist `contents: read`. Schreibrechte haben nur Jobs/Workflows, die schreiben müssen: Job `publish` in `release.yml`, Job `build` in `ffmpeg-extension.yml`, Job `profile-pr` in `perf.yml` sowie `readme-assets.yml` (Workflow-Ebene; committet README-Bilder). Alle `uses:`-Verweise auf Drittanbieter-Actions sind auf Commit-SHAs gepinnt (Kommentar mit Version; der lokale Verweis auf `release-gate.yml` ausgenommen); Dependabot aktualisiert Actions und Gradle wöchentlich.
- **FFmpeg-Erweiterung:** Die SHA-256 der vorgebauten AAR steht in `app-mobile/libs/media3-decoder-ffmpeg.sha256` und wird von `scripts/fetch-ffmpeg-aar.sh` geprüft (CI und Release).
- **Updates:** Releases werden in GitHub Actions gebaut und signiert; der Workflow bricht ab, wenn das Signaturzertifikat vom vorherigen Release abweicht.

- **Android 17 (API 37):** Zugriff auf das lokale Netz (RFC1918, Link-Local, ULA, Multicast, `.local`/`.lan`/`.home.arpa`, Einzelnamen) braucht die Laufzeit-Berechtigung `ACCESS_LOCAL_NETWORK` (Gruppe Nearby Devices). Die App fragt erst nach einem Erklärdialog und nur bei lokalen Zielen; Loopback ist ausgenommen. Certificate Transparency ist ab API 37 Standard; die `network_security_config` vertraut nur System-CAs (User-CAs nur Debug), daher ist keine Anpassung nötig.

## Bekannte offene Punkte
Keine offenen Sicherheitsbefunde; Prüfstand und Grenzen: `PROJECT_STATUS_REPORT.md` (Abschnitt Sicherheit), unten „SBOM und Schwachstellenprüfung“. Funktionale Grenzen: `MASTERPLAN.md`.

## Zugangsdaten und Netzwerk
- Keine Zugangsdaten/Tokens in Room, Download-Index, Bild-Cache-Schlüsseln oder Fortschritt; Auflösung zur Laufzeit aus dem verschlüsselten Speicher.
- Weiterleitungen: HTTPS→HTTP blockiert, sensible Header nur an die ursprüngliche Origin, max. 10 Weiterleitungen – für alle Netzwerkpfade.
- QR-Transfer im Klartext nur für nachweislich tokenfreie Adressen.

## Release-Integrität
- `release.yml` prüft vor der Veröffentlichung: Tag `v<major>.<minor>.<patch>` == versionName, versionCode > Vorgänger-Release, Paket-ID, Signaturzertifikat (SHA-256 gegen `release/signing-cert.sha256`, bei jedem Release), identisches Zertifikat für play-APK, foss-APK, AAB und Universal-APK.
- Assets: `SHA256SUMS`, Build-Provenance (`actions/attest-build-provenance`, SHA-gepinnt), separate R8-Mappings, SBOM-Mindestersatz (aufgelöste Laufzeit-Abhängigkeiten, Text).
- Schreibrechte nur im Job `publish`; Build und Tests laufen ohne Schreibrechte.
- 16-KB-Seiten: `scripts/check-16kb.sh` (CI und Release). Release-Gate: Emulator-Smoke und Upgrade-Test (`release-gate.yml`).
- Datenschutzerklärung und Play-Unterlagen: `docs/`.

## SBOM und Schwachstellenprüfung
- `scripts/security-scan.sh`: SBOM aus den **tatsächlich aufgelösten** Gradle-Runtime-Graphen (foss/play Release, transitiv, SHA-256 je Artefakt) plus native `.so` des Release-APK; CycloneDX 1.6 und SPDX 2.3 (Syft). CVEs per Grype (vorhandene DB, kein Auto-Update), optional Trivy-Gegenprüfung, Secrets per gitleaks (`.gitleaks.toml`, Historie + Arbeitsverzeichnis). Berichte nur lokal in `.qa/security/`.
- In CI: `qa.yml` (R8-Konfigurationsanalyse, SBOM-Artefakt).
- Grenzen: Native Bibliotheken (FFmpeg-JNI, AndroidX-.so) sind nur mit Hash inventarisiert, nicht CVE-geprüft; FFmpeg-Stand siehe `app-mobile/libs/media3-decoder-ffmpeg.tag`. Null Treffer bedeuten nur „keine bekannte CVE in den Datenbanken zum Prüfzeitpunkt“.
- Transitive Untergrenzen per Gradle-Constraint (aktuell Guava ≥ 33.8.0-android wegen GHSA-xxph-c9ww-hj94, behoben ab 33.7.2).
