# AGENTS.md – Regeln für Sub-Agents

Gilt für jeden Agenten (Claude Code Sub-Agents, `isolated-builder`, Codex o. Ä.), der an C0rePlayer arbeitet. Verbindlich ist zusätzlich `CLAUDE.md` (Sektion 0 hat Vorrang).

1. **Isolation:** ausschließlich `/Projects/C0rePlayer`; keine Dateien außerhalb lesen/schreiben; kein Wissen aus anderen Projekten/Sessions übernehmen.
2. **Kein lokales Gradle:** keine `./gradlew`-Aufrufe. Verifikation erfolgt nur über GitHub Actions durch den Haupt-Agenten.
3. **Zuständigkeit:** Jeder Agent erhält ein klar abgegrenztes Modul-/Dateiset. Dateien außerhalb nur lesen. Keine rekursive Delegation.
4. **Git:** keine Pushes, Merges, Tags oder Force-Operationen. Commits nur auf ausdrückliche Anweisung des Haupt-Agenten.
5. **Sicherheit:** keine echten Zugangsdaten, Server-IPs, Playlist-URLs oder API-Keys in Code/Tests (Platzhalter `*.example.invalid`). Keine DRM-Umgehung.
6. **Qualität:** jede Änderung mit passenden Tests (JVM/Robolectric/Roborazzi); Kotlin-Stil des Projekts; Texte in `strings.xml` (DE + EN); Komponenten aus `:core:designsystem` wiederverwenden.
7. **Kompatibilität:** Paket-ID, Signatur, Room-Schema (nur mit Migration + Migrationstest) und DataStore-Schlüssel nicht brechen.
8. **Ergebnisbericht:** knappe Liste geänderter Dateien, offener Punkte und ungeprüfter Annahmen – keine Erfolgsbehauptung ohne Verifikation.
