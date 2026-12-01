# DECISIONS – Technische Entscheidungen

Format: Datum · Entscheidung · Begründung · Konsequenz. Nur wesentliche Entscheidungen. Log: Einträge werden nicht gelöscht; überholte sind als „Überholt“ markiert. Aktuelle Werte stehen in `PROJECT_STATUS_REPORT.md`, `gradle/libs.versions.toml` und `SECURITY.md`.

## 2026-11-29 · Verifikation nur über CI
**Überholt** durch den Eintrag 2026-12-01 „Lokale QA-Umgebung“ (lokales Gradle nur über `scripts/gradle-local.sh`; Release/R8/Benchmark bleiben lokal verboten).
Lokale Gradle-Builds haben den Produktivserver zum Absturz gebracht. Alle Builds/Tests laufen in GitHub Actions (öffentliches Repo, kostenlos). Konsequenz: jede Änderung als Branch + PR; längere Feedback-Zyklen.

## 2026-11-29 · Android TV in derselben APK
Eine App für Phone/Tablet/Foldable/TV statt eigenem `:app-tv`-Modul. Begründung: eine Codebasis, gleiche Paket-ID/Signatur, Compose-Screens werden adaptiv. Konsequenz: D-Pad-Fokus und 10-Fuß-Layouts in allen Screens; CLAUDE.md §1 angepasst.

## 2026-11-29 · Regex nur ICU-kompatibel
Android kompiliert Regex mit ICU (strenger als java.util.regex, z. B. unmaskierte `}`). `IcuRegexCompatibilityTest` prüft alle Regex-Literale statisch. Anlass: Absturz jeder Wiedergabe in v1.0.0.

## 2026-11-29 · Lesbare Stacktraces im Release
`-dontobfuscate` + `SourceFile,LineNumberTable` bleiben, solange Diagnose ohne Mapping-Upload erfolgt (In-App-Absturzbericht). Shrinking/Optimierung bleiben aktiv.

## 2026-11-29 · minSdk 29 bleibt
Keine technische Notwendigkeit für eine Anhebung. Effekte ab API 31 (RenderEffect-Blur) erhalten Fallbacks.

## 2026-11-29 · Toolchain Ende 2026 (Paket 2)
Alle Bibliotheken auf der jeweils neuesten stabilen Version laut Maven-Metadaten (Stand 2026-11-29); die aktuellen Versionen stehen nur in `gradle/libs.versions.toml` (Gradle: `gradle-wrapper.properties`).
- **Eingebautes Kotlin (AGP 9):** `org.jetbrains.kotlin.android` wird nicht mehr angewendet; KGP liegt nur über `apply false` im Root auf dem Classpath.
- **build-logic kompiliert gegen eine eigene Kotlin-Version** (`kotlinBuildLogic` in `gradle/libs.versions.toml`): Gradles eingebettetes Kotlin kann keine 2.4-Metadaten lesen; die genutzte API (`compilerOptions`, `JvmTarget`) ist identisch.
- **compileSdk 37.2, targetSdk 36:** AndroidX 2026 (Compose 1.13, core 1.19) verlangt compileSdk ≥ 37.1. targetSdk 36 war als Zwischenschritt gedacht. **Überholt** durch den Eintrag 2026-12-01 „Android 17 (targetSdk 37)“.
- **hiltViewModel** aus `hilt-lifecycle-viewmodel-compose` (Nachfolger von `hilt-navigation-compose`).
- **Lint** über alle Module mit Baseline (`app-mobile/lint-baseline.xml`); neue Funde brechen die CI.
- **OSV-Abhängigkeitsscan** nach Paket 12 verschoben: braucht Gradle-Dependency-Locking.

## 2026-11-29 · Designsystem „C0re Glass“ (Paket 3)
Eigenes Modul `:core:designsystem`; Material-3-Bedienlogik bleibt, Optik eigenständig (von „Liquid Glass“ inspiriert, keine iOS-Kopie).
- **Haze 2.1.0 (Apache-2.0)** für Hintergrundunschärfe. Seit Haze 2.0 liegt Blur im Artefakt `haze-blur` (`Modifier.hazeBlur`, `HazeBlurStyle`, `HazeColorEffect`); `hazeEffect`/`HazeStyle`/`HazeTint` existieren nicht mehr. Die Nutzung ist in `glass/HazeGlass.kt` gekapselt; öffentliche API: `rememberGlassState()`, `Modifier.glassSource()`, `Modifier.glassEffect()`, `GlassSurface`, `GlassCard`.
- **Fallback ohne Blur** (deterministisch, gut lesbar): API < 31, `ActivityManager.isLowRamDevice`, „Animationen entfernen“ (`ANIMATOR_DURATION_SCALE == 0`) oder Nutzeroption (`C0reTheme(glassEnabled = false)`) → `surfaceContainer` mit 94 % Deckkraft, gleiche 1-dp-Lichtkante. Glas-Tönung mit Blur: Dark Weiß 8–12 %, Light Weiß 60–72 %.
- **Farben (Indigo/Coral/Cyan **überholt** durch den Eintrag 2026-12-01 „Redesign C0re Liquid Glass“ – nur Blau/Schwarz/Weiß/Grau):** Core Indigo `#6D5EF5`, Cyan `#19C3E6`, Coral `#FF7A59`, Live `#FF4D5E` (Badge-Fläche `#D3203A` für AA mit Weiß). Light: Hintergrund `#F6F7FB`, primary `#5546E0`. Dark: Hintergrund `#0B0D14`, primary `#BDB4FF` (entsättigt, nicht invertiert), tonale surfaceContainer-Stufen. OLED: Dark mit `#000000` für background/surface. Alle Text/Hintergrund-Paare ≥ 4.5:1, geprüft in `ColorContrastTest`. Dynamic Color bleibt optional (Nutzerpräferenz).
- **Systemschrift** (`FontFamily.Default`) mit eigener Type-Scale statt eingebetteter Fonts: keine APK-Vergrößerung, volle Schrift-/Sprachabdeckung (inkl. CJK/Arabisch), Nutzer-Schriftgrößen bleiben wirksam.
- **Kontinuierliche Ecken** (`SmoothCornerShape`, kubische Béziers, erbt `CornerBasedShape`) als Standard aller M3-Shapes.
- **Branding als Vektoren** in `:core:designsystem/res/drawable` (`c0re_logo_*`, `c0re_splash_icon`, `c0re_banner`, `ic_stat_c0re`), damit Roborazzi sie rendern kann; `:app-mobile` referenziert sie (Adaptive Icon inkl. Themed Icon, Splash über `core-splashscreen`, TV-Banner).
- **Screenshot-Tests** mit Roborazzi (Robolectric, `GraphicsMode.NATIVE`, SDK 35); Bilder entstehen nur in CI per `recordRoborazziDebug` (Artefakt „design-screenshots“), `testDebugUnitTest` rendert nur.

## 2026-11-29 · FFmpeg-Audio-Decoder (Paket 7b)
- **Kein Jellyfin-Artefakt** (`org.jellyfin.media3:media3-ffmpeg-decoder`): GPL-3.0 (würde die MIT-App unter GPL stellen) und gegen Media3 1.9 statt 1.11 gebaut.
- **Eigener Build** über `.github/workflows/ffmpeg-extension.yml`: offizielle Media3-Erweiterung `decoder_ffmpeg` im Tag der Media3-Version, FFmpeg `release/6.0`, `configure` meldet „License: LGPL version 2.1 or later“ (Workflow bricht bei `--enable-gpl/--enable-nonfree` ab). Nur Audio-Decoder: ac3, eac3, dca (DTS), mlp, truehd, mp2, mp3, aac, vorbis, opus, flac, alac, pcm_mulaw, pcm_alaw. FFmpeg liegt statisch nur in `libffmpegJNI.so`, die die App dynamisch lädt; Bauskripte und Quellen sind öffentlich (LGPL-Pflichten erfüllt).
- **Auslieferung:** AAR als Pre-Release `ffmpeg-media3-<version>` (nicht „latest“); CI/Release laden es und prüfen die im Repo festgeschriebene SHA-256 (`app-mobile/libs/media3-decoder-ffmpeg.sha256`). Lokale Builds ohne AAR funktionieren (dann ohne Software-Audio-Decoder).
- **Aktivierung:** `DefaultRenderersFactory` mit `EXTENSION_RENDERER_MODE_ON` – Hardware-Decoder haben Vorrang, FFmpeg springt nur ein, wenn das Gerät ein Format nicht dekodiert.
- **Hinweis:** Keine Zusage universeller Formatunterstützung; Patentlage einzelner Codecs ist länderabhängig. Bei Media3-Updates muss der Workflow mit der neuen Version laufen und die Prüfsumme aktualisiert werden.

## 2026-11-30 · Stream-Robustheit (Paket 7: MIME, Reconnect, Failover, UDP/RTP)
- **MIME-Erkennung** (`StreamMimeResolver`): expliziter Typ → Schema (`rtsp`, `udp`/`rtp` → MPEG-TS) → Query (`extension=`, `output=`, `format=`, `type=`) → Endung → Xtream-Muster (`/live/u/p/id`, `/timeshift/…`, Live-Kurzform `/u/p/id` → MPEG-TS). Nur wenn nichts greift: `StreamTypeProbe` (GET, 2,5 s Timeout, `Content-Type`, sonst die ersten 64 Byte; Verbindung wird sofort geschlossen). Kein Abruf für offline gespeicherte Inhalte. Der erkannte Typ steht danach in `PlaybackRequest.mimeType` (auch Cast nutzt ihn).
- **Fehlerbehandlung** (`RecoveryPolicy`, reine Funktion): Netzwerkfehler → Live am Live-Rand, VOD/Catch-up an der letzten Position neu vorbereiten (Backoff wie bisher, max. `maxReconnectAttempts`). Defekter Container nur bei Live wiederholen. Dauerhafte Fehler (401/403/404/410, Decoder, Format) oder aufgebrauchte Versuche → bei Live Failover, sonst Fehlermeldung.
- **Stream-Failover:** Alternativen sind Sender mit gleicher nicht leerer `epgChannelId` (`tvg-id`), andere URL, höchstens 5; fremde Quellen zuerst (fällt ein Anbieter aus, hilft meist nur ein anderer). Sie werden erst beim Wechsel über `ContentResolver.resolvePlayback` aufgelöst (keine Stremio-Abrufe auf Vorrat). Titel, EPG und Fortschrittsschlüssel bleiben die des gewählten Senders. „Erneut versuchen“ setzt die Alternativen zurück. Keine Schemaänderung (Index auf `epgChannelId` existiert).
- **UDP/RTP:** eigene `UdpStreamDataSource` statt Media3-`UdpDataSource`, weil diese kein `rtp://` kennt und RTP-Header nicht entfernt. RTP wird pro Paket erkannt (RFC 3550: CSRC, Erweiterung, Padding), sodass auch `udp://` mit RTP-Inhalt läuft. Multicast über `MulticastSocket.joinGroup`; WLAN-`MulticastLock` (`CHANGE_WIFI_MULTICAST_STATE`, normale Berechtigung) nur während UDP/RTP-Wiedergabe. Kein Source-Specific-Multicast (IGMPv3) – Gerätetest mit echtem Multicast-Netz ausstehend.

## 2026-11-30 · Statistik, HDR/DV, Bildwiederholrate, Nachtmodus (Paket 7)
- **Statistik-Overlay** nur im Expertenmodus (Info-Button im Player). `StatsCollector` (AnalyticsListener) erfasst Formate, Decoder, verworfene Frames und Bandbreitenschätzung; aktualisiert im vorhandenen 500-ms-Takt und nur, solange das Overlay offen ist. Werte sprachneutral (Dezimalpunkt), Beschriftungen lokalisiert.
- **HDR/DV-Erkennung:** Video aus MIME/Codec-String (`dvhe`, `dvh1`, `dvav`, `dva1`, `dav1`) und Transferfunktion (ST 2084 → HDR10, HLG). Display über `Display.Mode.getSupportedHdrTypes()` (API 34+) bzw. `HdrCapabilities`; Dolby-Vision-Decoder über `MediaCodecList` (einmalig, IO-Thread, gecacht). Nur Anzeige – keine Tonemapping-Eingriffe.
- **Bildwiederholrate** (`PlayerSettings.frameRateMode`, Experte): `OFF` / `SEAMLESS` (Standard, Media3 `VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS`) / `ALWAYS` (zusätzlich `WindowManager.LayoutParams.preferredDisplayModeId`, gleiche Auflösung, exaktes Vielfaches bevorzugt, 23,976 → 24 Hz nur als Ausweichlösung; beim Verlassen des Players zurückgesetzt). Media3 kennt keine Strategie „immer“, deshalb der Fensterweg.
- **Nachtmodus** (`PlayerSettings.nightMode`): eigener `DynamicRangeCompressor` (AudioProcessor) statt `DynamicsProcessing`/`LoudnessEnhancer` – geräteunabhängig, ohne Audio-Session-Effekte und JVM-testbar. Gekoppelter Spitzenpegel-Kompressor: Schwelle −30 dBFS, 3:1, +9 dB Aufholverstärkung, Begrenzer −1 dBFS, Attack 5 ms, Release 250 ms. Nur PCM; Passthrough bleibt unberührt. Umschaltbar in Einstellungen und live im Audio-Sheet des Players.

## 2026-11-30 · Aufnahme ungeschützter Live-Streams (Paket 7)
- **Umfang:** Live-Sender aus dem Player aufnehmen (Button nur bei Live, nicht beim Casten). Ende = Sendungsende laut EPG + 5 min Nachlauf, ohne EPG höchstens 3 h; jederzeit stoppbar (Player, Downloads-Liste, Benachrichtigung). Mehrere Aufnahmen parallel möglich.
- **Technik:** `RecordingService` (Vordergrunddienst `dataSync`, bereits deklarierte Berechtigung) + `StreamRecorder`. MPEG-TS (HTTP, UDP, RTP) wird byte-genau kopiert, bei Abbruch bis zu 6× mit Backoff neu verbunden. HLS: höchste Variante, Start am Live-Rand (letzte 2 Segmente), Segmente in Sequenz-Reihenfolge anhängen, bei fMP4 zuerst das Init-Segment (Container dann MP4, sonst TS). DASH/RTSP werden nicht aufgenommen.
- **Keine DRM-Umgehung:** HLS mit `#EXT-X-KEY`/`#EXT-X-SESSION-KEY` (AES-128, SAMPLE-AES, Schlüsselsysteme) wird nicht aufgenommen, die Aufnahme endet mit Status „geschützt“ und die Teildatei wird gelöscht.
- **Ablage ohne Datenbank:** app-eigener Ordner `Movies/recordings` (keine Speicherberechtigung, wird bei Deinstallation entfernt), je Aufnahme Mediendatei + JSON-Metadaten. Kein Room-Schemawechsel; unterbrochene Aufnahmen (App beendet) werden beim nächsten Öffnen der Liste abgeschlossen und bleiben abspielbar.
- **Wiedergabe:** über die bestehende Player-Route mit `progressKey = "recording:<id>"` (keine neue Navigationsroute).
- **Bekannte Grenze:** Die Aufnahme öffnet eine eigene Verbindung zum Anbieter. Anbieter mit Limit von 1 Verbindung können parallel Ansehen und Aufnehmen verhindern. Android 15 begrenzt `dataSync`-Dienste auf 6 h je Tag. Gerätetest ausstehend.

## 2026-11-30 · Premium-Player (Paket 8)
- **Qualitätslabel:** Formatierung mit `Locale.ROOT` (sprachneutrale Zahlen, z. B. „1080p“, Dezimalpunkt).
- **Hintergrundwiedergabe:** standardmäßig aus; nur per ausdrücklicher Einstellung aktivierbar.
- **PiP-Receiver:** für RemoteActions mit `RECEIVER_NOT_EXPORTED` registriert, damit keine fremden Apps Aktionen auslösen können.
- **Zoom:** per Compose-`graphicsLayer` (Skalierung/Verschiebung) statt Eingriff in die Surface; Verhalten auf `SurfaceView` am Gerät noch zu prüfen.

## 2026-11-30 · Quellen & Datenpflege (Paket 9)
- Encoding: BOM hat Vorrang, sonst UTF-8-Prüfung der ersten 64 KiB, Fallback Windows-1252 (Obermenge von Latin-1); Streaming bleibt erhalten.
- `.xz` über `org.tukaani:xz` (Erkennung per Magic-Bytes wie gzip).
- Backup: eigenes Format (Magic `C0RB`, Version, Iterationen, Salt, IV; Header als AAD), PBKDF2-HmacSHA256 210 000 Iterationen, AES-256-GCM. PIN-Hash und Dienst-Zugänge bewusst nicht im Backup; Sender/Kategorien werden nach Import per Neu-Sync erzeugt.
- Profile: Standardprofil id=1 per Migration; Kinderprofil blendet PIN-gesperrte Kategorien unabhängig vom Tresor-Status aus, Verlassen nur mit PIN.

## 2026-11-30 · Zusatzfunktionen (Paket 10)
**Deep Links (`c0replayer://channel/{id}`, `vod/{id}`, `search?q=`, `livetv`)**
- Nutzen: hoch (Automatisierung, Shortcuts/Widget, Erinnerungen, Android-TV-Launcher). Aufwand: gering (reiner Parser `DeepLinks`, `DeepLinkGate`).
- Datenschutz/Sicherheit: Der Intent-Filter ist von außen erreichbar, daher gilt: nur numerische IDs > 0, Längenlimit, unbekannte Links werden still ignoriert. Sender-Links laufen durch `DeepLinkPolicy` (Kinderprofil blockiert gesperrte Kategorien, PIN-Kategorien bleiben bis zur Entsperrung zu). VOD-Detail prüft die Sperre selbst. Es gibt keine Aktionen mit Seiteneffekt (kein Löschen/Ändern).

**App-Shortcuts (statisch: Live-TV, Suche; dynamisch: zuletzt gesehene Kanäle, max. 3)**
- Nutzen: mittel (Schnellzugriff per Langdruck/Pinning). Aufwand: gering (`shortcuts.xml`, `LauncherIntegration`, `ShortcutPlanner`).
- Datenschutz: Daten bleiben lokal; Launcher-Apps können Shortcut-Labels (Sendernamen) lesen. Daher keine Sender gesperrter Kategorien, nichts für Kinderprofil-Sperren, keine Logos/URLs im Shortcut. Dynamische Shortcuts sind profilabhängig (zuletzt gesehen des aktiven Profils).

**Favoriten-Widget (Glance, bis zu 6 Favoriten, Tippen = Deep Link)**
- Nutzen: mittel (Ein-Tipp-Start vom Homescreen). Aufwand: mittel (Glance-Abhängigkeit, Receiver, Hilt-EntryPoint). Aktualisierung nur bei geöffneter App (kein periodischer Update-Job, `updatePeriodMillis=0`).
- Datenschutz: Das Widget ist auf dem Sperrbildschirm/Homescreen sichtbar und zeigt Sendernamen. Es blendet Kinderprofil-gesperrte, PIN-gesperrte und ausgeblendete Sender aus. Favoriten sind in der DB global (nicht pro Profil); die Profilwirkung beschränkt sich auf Kindersicherung. Keine Netzwerkzugriffe, keine Logos (BYOC, kein Nachladen).

### Lokale Empfehlungen („Für dich“)
- Nutzen: mittel. Zeigt ungesehene Titel passend zu Genres/Kategorien des aktiven Profils; hilft bei großen BYOC-Katalogen.
- Aufwand: gering. Reine Funktion `Recommender` (core:data), Kandidaten aus `recentlyAdded` plus Top-3-Kategorien, Carousel erst ab 3 Treffern.
- Datenschutz: unkritisch. Alles on-device, keine Netzwerkaufrufe, kein Profiling außerhalb des Geräts. Kinderprofil: gesperrte Kategorien werden ausgefiltert.
- Grenzen: Qualität hängt von Genre-Metadaten der Quelle ab (M3U oft ohne Genre, dann nur Kategorie-Gewichtung). Basis ist "Weiterschauen" (max. 20, fertig gesehene fehlen).

### QR-Übertragung einer Quelle
- Nutzen: hoch auf TV/Tablet (kein Tippen langer URLs), ohne Google-Dienste (ZXing).
- Aufwand: mittel. Payload-Format + Krypto (BackupCrypto: PBKDF2 210k + AES-GCM), Dialoge, Scanner mit Kamera-Permission.
- Datenschutz: Ohne Zugangsdaten werden Benutzername und URL-Query/Userinfo entfernt. Mit Zugangsdaten nur nach ausdrücklichem Schalter, verschlüsselt mit 12-stelligem Einmal-Code (Crockford-Base32, 60 Bit) + PBKDF2 210k; Code wird getrennt vom QR angezeigt.
- Restrisiken: Secrets im URL-Pfad (z. B. /user/pass/) werden im Klartext-Modus nicht erkannt; Dialog mit FLAG_SECURE gegen Screenshots geschützt.
- Kinderprofil: Player verweigert gesperrte Sender auch beim Zappen/Deep Link.

## 2026-11-30 · Performance (Paket 11)
- Macrobenchmark-Modul `:baselineprofile` wird nur mit `-Pc0re.perf=true` eingebunden, damit die normale CI kein Gerät braucht; Messung über `perf.yml` (workflow_dispatch, Emulator mit `continue-on-error`).
- `benchmark`-BuildType = `initWith(release)`, debug-signiert – misst R8-Build ohne Release-Secrets.
- Baseline-Profil vorerst handgeschrieben; Messung zeigt keinen signifikanten Gewinn → generiertes Profil als Folgeaufgabe.
- Compose-Stabilität: `core.model.*` als stabil deklariert (reine, unveränderliche Datenklassen).

## 2026-11-30 · Sicherheits-Audit (Paket 12)
- **Klartext-HTTP bleibt erlaubt:** Viele IPTV-Anbieter und LAN-Medienserver bieten kein HTTPS; ein Zwang bräche die Kernfunktion. Ausgleich: nur System-CAs (User-CAs nur Debug), Warnhinweis bei `http://`-Quellen, Abbruch von HTTPS→HTTP-Redirects bei API-Aufrufen.
- **API-`callTimeout` 180 s nur für API-Clients (`ApiHttpClient`):** große Xtream-/XMLTV-Antworten dauern lange, hängende Aufrufe sollen dennoch enden. Streams nutzen den Basis-Client ohne Gesamt-Timeout (Live-Streams laufen unbegrenzt).
- **Entpack-Limits:** gzip/xz-Ausgabe max. 2 GiB, XZ-Decoder max. 256 MiB Speicher; schützt vor Dekompressionsbomben, ohne reale Listen/EPG zu begrenzen.
- **Action-Pinning + Dependabot:** Drittanbieter-Actions auf Commit-SHAs gepinnt, Dependabot (wöchentlich) für Actions und Gradle; Workflow-Rechte minimal: Standard `contents: read`, Schreibrechte nur in Jobs/Workflows, die schreiben müssen (Einzelheiten und aktuelle Liste: `SECURITY.md`); später vollständig auf SHA gepinnt (Eintrag 2026-12-01).


## 2026-12-01 · Redesign „C0re Liquid Glass“ (v2.1.0)
- Farbregel: nur Blau/Schwarz/Weiß/Grau; durch Test erzwungen (Farbton 190°–235° bei Sättigung > 0,15) plus WCAG-AA-Kontrasttests für Light/Dark/OLED.
- Fehler/Live/Aufnahme ohne Rot: Azure bzw. neutral, Bedeutung über Icon + Text (Barrierefreiheit unabhängig von Farbe).
- Blur nur über Haze (API 31+, GlassCapability, nicht bei Low-RAM/reduzierter Bewegung); über der Videofläche kein Blur.
- Alte Markenfarben (Indigo/Coral/LiveRed) als @Deprecated-Aliase auf Blautöne behalten, um Kompatibilität zu wahren.
- Bildrate: höchster Display-Modus gleicher Auflösung außerhalb von Player/MultiView; der Player behält seine eigene Bildratenanpassung.

## 2026-12-01 · Navigation, Miniplayer, Vorlage (v2.2.0)
- Strukturvorlage des Nutzers übernommen, eigene Gestaltung/Identität beibehalten; VPN/DVR bewusst nicht (CLAUDE.md).
- Player stoppt beim Verlassen nicht mehr, sondern wechselt in den Miniplayer; Stopp nur über Schließen.
- PiP-Eligibility: Puffern zählt als aktiv; onUserLeaveHint als Fallback ab allen API-Stufen.
- Löschen von Playlists nur in den Einstellungen (nicht im Startseiten-Sheet), um Fehlbedienung zu vermeiden.

## 2026-12-01 · Android 17 (targetSdk 37)
- `targetSdk` 36 → 37 (`AndroidSdk.TARGET`, Baseline-Profile-Modul). `minSdk` bleibt 29.
- **Lokales Netz:** Manifest `ACCESS_LOCAL_NETWORK`; reine Logik in `core:common` (`LocalNetworkAddress`, `LocalNetworkPolicy`, Schnittstelle `LocalNetworkGate`), Activity-gebundener `LocalNetworkPermissionController` in `:app-mobile` (Erklaer-/Hinweisdialog, auf API < 37 immer gewaehrt). Abfrage vor Test/Speichern/Sync lokaler Quellen und vor dem Start lokaler/Multicast-Streams; Timeout/EPERM bei lokalem Ziel wird als „Zugriff auf lokales Netzwerk nicht erlaubt“ gemeldet. Statuszeile in Einstellungen > Quellen. Multicast weiter mit `MulticastLock`.
- **Background-Audio:** Wiedergabe startet nur aus der sichtbaren Activity; Erinnerungen zeigen nur Benachrichtigungen.
- **Geprueft ohne Aenderung:** Widget (keine Bitmaps), Reflection/Native (keine Schreibzugriffe auf static final, kein `System.load`), Orientierung/Resizability (keine Sperren), Teilen (nur `EXTRA_TEXT`, keine URIs), Suchfeld (fordert Fokus aktiv an), Certificate Transparency (nur System-CAs).

## 2026-12-01 · Härtung nach Repository-Audit (v2.4.0)
- Platzhalter-Schema `c0re://source/{id}/…` statt URLs mit Zugangsdaten; Auflösung zentral im StreamUrlResolver; IDs bleiben stabil (StableId hängt nicht an der URL).
- Vollständige Quellen-URLs nur im verschlüsselten SecureStorage, Room hält bereinigte Anzeige-URLs; Backup enthält Voll-URLs nur im passwortverschlüsselten Payload.
- Redirect-Regeln als Application-Interceptor im Basis-Client (gilt für alle OkHttp-Nutzer inkl. Media3/Coil).
- Sync-Aktivierung transaktional; leere Antworten behalten den Bestand (lieber veraltete als verlorene Bibliothek).
- Restore: verschlüsselter Snapshot + Marker, Rollback in NonCancellable, Recovery beim Start.
- Offen aus dem Audit: CP-06 (FFmpeg-Pinning) → Paket 13, CP-07/CP-08 (Release-Gate, Tag-/Signaturprüfung) → Paket 14, CP-09 Gerätetests durch den Nutzer.

## 2026-12-01 · Build-Varianten play/foss, Cast entkoppelt, FFmpeg-Pinning (Paket 13, CP-06)
- Produkt-Flavors `play`/`foss` (Dimension `distribution`) in `:app-mobile`; gleiche Paket-ID/Signatur, Debug behält `.debug`-Suffix. Update-Kompatibilität bleibt erhalten, `C0rePlayer-android.apk` ist weiter die play-Variante.
- Cast: Schnittstelle `CastController` in `:core:player`, Google-Implementierung in `:core:cast`; Bindung über flavor-spezifische Hilt-Module. Der Geräte-Dialog nutzt nur die Schnittstelle (`CastRoute`, Discovery), `core:player` und `feature:player-ui` kennen kein GMS. `foss` bindet `NoOpCastController`; CI bricht ab, wenn GMS/Firebase/Play-Dienste/media3-cast im foss-Klassenpfad auftauchen.
- FFmpeg: `play` nutzt die geprüfte vorgebaute AAR; `foss` baut aus Quellcode (`-Pc0re.ffmpegAar`). Fehlt sie, laufen Wiedergabe und Hardware-Decoder unverändert, nur Software-Audio-Decoder fehlen.
- CP-06: Build auf Media3-Tag + festen FFmpeg-Commit (573f2b81…, release/6.0) + NDK-Eingabe (Standard r26b; r28+ später evaluieren) gepinnt. Releases `ffmpeg-media3-<media3>-<sha7>-<ndk>` sind unveränderlich (kein Löschen/Überschreiben, Abbruch bei vorhandenem Tag). Beigelegt: BUILD-INFO (Commit, Decoder, configure-Flags, NDK), LGPL-/Apache-Texte, NOTICE. Die App lädt über `app-mobile/libs/media3-decoder-ffmpeg.tag`; bis ein neuer Build existiert bleibt `ffmpeg-media3-1.11.1`. Nach einem neuen Build Tag-Datei und SHA-256 gemeinsam aktualisieren.

## 2026-12-01 · Google Play, Release-Gate, Release-Validierung (Paket 14, CP-07/CP-08)
- Release-Workflow in drei Jobs: `build-release` (read-only: Build, AAB, Validierung, 16-KB-Prüfung, SHA256SUMS), `release-gate` (wiederverwendbarer Workflow mit Emulator-Smoke und Upgrade-Test, 1x Retry), `publish` (einzige Stelle mit Schreibrechten, Provenance, Upload).
- AAB: `bundlePlayRelease`, ABI-/Dichte-Split an, Sprach-Split aus (In-App-Sprachwahl). Asset `C0rePlayer-play.aab`; die APK `C0rePlayer-android.apk` bleibt die GitHub-Verteilung.
- Zertifikats-Referenz: **Überholt** – `release/signing-cert.sha256` enthält den Fingerabdruck (Quelle: `SECURITY.md`); `release.yml` prüft bei jedem Release dagegen. Vorgänger-Vergleich nur ergänzend. Vorgänger gezielt per `gh release list` (nur `vX.Y.Z`, keine Pre-Releases/ffmpeg-Tags).
- 16 KB: arm64-v8a/x86_64 Pflicht, armeabi-v7a/x86 nur Warnung (FFmpeg-JNI dort 4 KB).
- bundletool 1.17.2 mit festem SHA-256; SBOM als Gradle-Abhängigkeitsauflösung (kein neues Plugin).
- Datenschutz-Link in der App: nicht ergänzt; **weiterhin offen** (im Code keine Datenschutz-URL vorhanden, siehe `MASTERPLAN.md`). Vorgesehene URL: `https://klatschanstalt.github.io/C0rePlayer/privacy` (setzt GitHub Pages voraus).

## 2026-12-01 · Lokale QA-Umgebung, Compose-Previews, SBOM (PR #49)
- **Lokales Gradle (Freigabe des Nutzers):** nur über `scripts/gradle-local.sh` – kein Daemon, `--max-workers=2`, Heap 2,5 GB, Kotlin in-process, `flock` (ein Build), `nice`. Release/Bundle/Minify/Benchmark gesperrt (Dry-Run erlaubt). Gemessen: voller CI-Umfang ab `clean` 6–8 min, Spitze 5,4–6,1 GB System-RAM (Robolectric-Forks + Lint) bei 7,7 GB – daher keine weiteren Worker.
- **Cache-Isolation:** verbindlicher `GRADLE_USER_HOME=.gradle-local` bleibt; der gemeinsame Cache `~/.cache/c0re-gradle` wird nur über `GRADLE_RO_DEP_CACHE` **gelesen** (Gradle schreibt dort nie). Ergebnis: keine doppelten Abhängigkeits-Downloads (764 MB `modules-2` geteilt), isolierte Transforms/Build-Cache, keine Schreibkonflikte mit anderen Projekten. Nicht geteilt: Transform-Cache (`caches/9.9.3`, ~3 GB im gemeinsamen Cache) – bewusst, da nicht read-only-fähig.
- **Configuration Cache strikt:** `problems=fail` nach Ausführung aller CI-Taskgraphen (Tests, Debug-APKs, Lint, Roborazzi, `dependencies`, SBOM-Export) und Dry-Run der Release-/Bundle-/Benchmark-Graphen. `resolveFossPoms` bleibt als `notCompatibleWithConfigurationCache` markiert (Gradle verzichtet dort regulär auf den Cache).
- **Compose-Previews:** nur im Source-Set `debug` (keine Release-Inhalte, keine neuen Abhängigkeiten – `ui-tooling(-preview)` waren vorhanden). Multipreview-Annotationen und `C0rePreviewTheme` (Glas-Fallback, reduzierte Bewegung für deterministische Standbilder) in `:core:designsystem`. TV-Gerät 960×540 dp @ xhdpi statt `Devices.TV_1080p` (1920×1080 dp). FR ohne Übersetzung → Fallback Englisch (bewusst geprüft).
- **Android-CLI-Syntax (1.1.16919734):** Build-Referenz `<projektpfad>[@<variante>]`, ohne `@` Variante `debug` (bytecode-belegt: `GradleProjectAndVariant.parse`). Für Flavors daher `:app-mobile@fossDebug`; `:app-mobile:fossDebug` wird als Projektpfad gelesen, `target=` existiert nicht, `--compose-preview-manifest-file` setzt die CLI selbst.
- **Preview-Prüfung (`preview_lint.py`):** Fehler = Textüberlappung/horizontal abgeschnitten (strikt), Hinweise = Touch-Ziel < 40 dp, Kontrast (Heuristik). Ausnahmen: scroll-/clip-Container (beabsichtigter Überstand), `EpgGrid` (Layer-Offset statt Layout).
- **Fokus-Fix:** `clip(shape)` vor `clickable` bei fokussierbaren Karten/Zellen; Textblöcke mit Abstand zu Ecken. Kontrast ausgewählter Nav-/Tab-Elemente über `selectedOnIndicator()` (Mischung `primary`→`onPrimaryContainer`, hell 40 %, dunkel 20 %).
- **Warnungen:** Media3/Material3/Compose-Test-Ersatz-APIs per Bytecode der eingesetzten Versionen verifiziert (Delegation identisch). Cast: `RemoteCastPlayer` + eigener Transfer bleibt (kein Umbau auf `CastPlayer` mit lokalem Player). Textfelder: `GlassTextField` intern state-basiert (`TextFieldState`, `BasicSecureTextField` bei `secure = true`), nach außen weiter `value`/`onValueChange` (Synchronisierung per `LaunchedEffect`/`snapshotFlow`), damit 26 Aufrufer samt Eingabefiltern unverändert bleiben; `keyboardActions` → `onImeAction`. Lint belassen: `InsecureBaseConfiguration` (SEC-Entscheidung Klartext), TV-Banner-Vektor (Pflichtgröße). Mehrfachzahl-Texte als Schablone mit plurals-Bausteinen. Touch-Ziele prüft nicht der Preview-Lint (CLI-Baum liefert innere Bounds), sondern `TouchTargetTest`. GlassChip: sichtbar 36 dp, Touch-Fläche 48 dp per `minimumInteractiveComponentSize()` (Nutzerentscheidung). Widget-Layouts: `tools:ignore="Overdraw"` begründet (RemoteViews ohne App-Theme). Französisch: kein `values-fr` (Nutzerentscheidung).
- **Sicherheitswerkzeuge ohne Doppel-Scans:** Grype = CVEs der SBOM; Trivy = optionale Gegenprüfung (andere Advisory-Quelle); Trivy-Config bringt im Repo nichts (keine unterstützten IaC-Dateien) und entfällt; gitleaks = Secrets inkl. Git-Historie; Syft = SPDX-Konvertierung und APK-Inventar (findet im Dex keine Maven-Pakete → Verzeichnis-/APK-Scans sind kein Sicherheitsnachweis). Berichte in `.qa/` (git-ignoriert).

## 2026-12-01 · Dokumentation nach Single Source of Truth
- Jede Datei beschreibt nur den aktuellen, verifizierten Stand ihrer Zuständigkeit: Status → `PROJECT_STATUS_REPORT.md`; Struktur/Abläufe → `ARCHITECTURE.md`; Sicherheitsvorgaben/-maßnahmen → `SECURITY.md`; Entscheidungen (mit Datum) → `DECISIONS.md`; offener Plan → `MASTERPLAN.md`; Einstieg → README; Agentenregeln → `AGENTS.md`.
- Historie steht nur in `CHANGELOG.md`, `DECISIONS.md` und Git. Der alte Paket-Archivplan in `MASTERPLAN.md` entfiel. Bibliotheksversionen stehen nur in `gradle/libs.versions.toml`; die README-Toolchain-Tabelle muss exakt damit übereinstimmen.

## 2026-12-01 · GitHub Actions vollständig auf Commit-SHA gepinnt
Alle Drittanbieter-`uses:`-Verweise in `.github/workflows` sind auf Commit-SHAs gepinnt (Version im Kommentar); Dependabot hält sie aktuell. Nur der lokale Verweis auf `release-gate.yml` ist ungepinnt. Standardrechte `contents: read`, Schreibrechte nur wo nötig (siehe `SECURITY.md`).
