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
