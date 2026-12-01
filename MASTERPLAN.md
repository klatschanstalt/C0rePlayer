# MASTERPLAN – C0rePlayer

Offener Plan. Verifizierter Ist-Stand, Gerätetest-Lücken und bekannte Grenzen: `PROJECT_STATUS_REPORT.md`. Erledigte Pakete: `CHANGELOG.md` und Git-Historie. Entscheidungen: `DECISIONS.md`. Arbeitsablauf: `CLAUDE.md` §3.

**Ziel:** moderne, 100 % kostenlose IPTV-/Medien-App für Smartphones, Tablets, Foldables und Android TV in **einer** APK (BYOC, ohne Tracking, updatefähig).

## Offene Arbeitspakete
1. **Gerätetests** auf echter Hardware/im echten Netz (Liste: `PROJECT_STATUS_REPORT.md` › Gerätetests). Voraussetzung: Gerät per ADB am Server (z. B. `ssh -R 5037:localhost:5037 …`); Ausführung über `scripts/device-journeys.sh` und Perfetto.
2. **Bekannte Grenzen** abbauen (Liste: `PROJECT_STATUS_REPORT.md` › Bekannte Grenzen), u. a. Datenschutz-Link in den Einstellungen, Widget-Aktualisierung ohne laufende App.
3. **Nächstes Release** mit den unveröffentlichten Änderungen auf `main`.
4. **Distribution** (durch den Nutzer): Play-Upload, F-Droid-Antrag, GitHub Pages für die Datenschutzerklärung.
