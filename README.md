# C0rePlayer (Android Smartphones & Tablets)

Moderner, kostenloser Open-Source IPTV- und Medienserver-Player für Android Smartphones und Tablets (M3U/M3U8, Xtream Codes, Plex, Jellyfin, Emby, Stremio).

* **100 % Kostenlos & Open Source:** Keine Werbung, keine Paywalls, keine versteckten Gebühren.
* **Striktes BYOC (Bring Your Own Content):** C0rePlayer enthält keinerlei vorinstallierte Sender, Playlists oder Medieninhalte.

---

## Server-Setup & Autonomer Build mit Claude Code

### 1. Paket entpacken & isoliertes Setup starten
```bash
mkdir -p /Projects
unzip -q /tmp/C0rePlayer-Isolated-Pack.zip -d /Projects/
cd /Projects/C0rePlayer
chmod +x setup-debian13.sh
./setup-debian13.sh
```

### 2. Frische Claude-Code-Session starten
```bash
cd /Projects/C0rePlayer
claude
```

### 3. Einmaligen autonomen Start-Prompt übergeben
> **Lies `CLAUDE.md` vollständig und befolge ab sofort alle Regeln aus Sektion 0 (strikte Isolation auf `/Projects/C0rePlayer`, kein Zugriff auf übergeordnete Verzeichnisse oder fremde Sessions, Sub-Agents und Skills dürfen genutzt werden, müssen aber dieselben Richtlinien einhalten). Plane und implementiere nun vollständig autonom alle 5 Sprints für C0rePlayer (Android Smartphones & Tablets, 100 % kostenlos ohne Paywall). Nutze für unabhängige Module gerne parallele Sub-Agents, verifiziere nach jedem Sprint den Build und die Unit-Tests mit `GRADLE_USER_HOME=/Projects/C0rePlayer/.gradle-local ./gradlew testDebugUnitTest :app-mobile:assembleDebug --no-daemon`, behebe Fehler selbstständig und erstelle nach jedem Sprint einen sauberen lokalen Git-Commit. Starte jetzt mit Sprint 1 und arbeite bis zum Abschluss von Sprint 5 durch.**

---

## Funktionen

| Bereich | Umfang |
|---|---|
| Quellen | M3U/M3U8 (URL oder lokale Datei, gzip), Xtream Codes, Plex, Jellyfin, Emby, Stremio-Addons |
| Live-TV | Senderliste mit Kategorien & Favoriten, 2D-TV-Guide mit Viewport-Culling, Catch-up (Xtream, Flussonic, Shift, Vorlagen), Erinnerungen |
| VOD | Filme & Serien quellenübergreifend, Staffel-/Episoden-Matrix, Weiterschauen, Offline-Downloads |
| Suche | SQLite-FTS5-Volltextsuche (automatischer FTS4-Fallback) über Sender, Sendungen, Filme und Serien |
| Player | Media3/ExoPlayer, Smart Reconnect, Audio-Delay ±2000 ms, Tonspur/Untertitel inkl. OpenSubtitles (eigener Key), 2x2 Multi-View mit Decoder-Schutz, Bild-in-Bild, Google Cast |
| Datenschutz | Zugangsdaten und Präferenzen AES-256-GCM-verschlüsselt (Android Keystore), PIN-Kindersicherung (PBKDF2) |

Alle Funktionen sind kostenlos. Für OpenSubtitles und Trakt trägt jeder Nutzer bei Bedarf seine **eigenen** kostenlosen API-Zugangsdaten in den Einstellungen ein. Die App enthält keine fest eingebauten Keys.

## Build

```bash
GRADLE_USER_HOME=$PWD/.gradle-local ./gradlew testDebugUnitTest :app-mobile:assembleDebug --no-daemon
```

Voraussetzungen: JDK 17+, Android SDK (Plattform 35), `local.properties` mit `sdk.dir`.
