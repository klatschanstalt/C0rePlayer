# AGENTS.md – Regeln für Sub-Agents

Gilt für jeden Agenten (Claude Code Sub-Agents, `isolated-builder`, Codex o. Ä.), der an C0rePlayer arbeitet. Verbindlich ist zusätzlich `CLAUDE.md` (Sektion 0 hat Vorrang).

1. **Isolation:** ausschließlich `/Projects/C0rePlayer`; keine Dateien außerhalb lesen/schreiben; kein Wissen aus anderen Projekten/Sessions übernehmen.
2. **Kein lokales Gradle:** keine `./gradlew`- oder `scripts/gradle-local.sh`-Aufrufe. Verifikation (lokal begrenzt per `scripts/gradle-local.sh` bzw. GitHub Actions) macht ausschließlich der Haupt-Agent.
3. **Zuständigkeit:** Jeder Agent erhält ein klar abgegrenztes Modul-/Dateiset. Dateien außerhalb nur lesen. Keine rekursive Delegation.
4. **Git:** keine Pushes, Merges, Tags oder Force-Operationen. Commits nur auf ausdrückliche Anweisung des Haupt-Agenten.
5. **Sicherheit:** keine echten Zugangsdaten, Server-IPs, Playlist-URLs oder API-Keys in Code/Tests (Platzhalter `*.example.invalid`). Keine DRM-Umgehung.
6. **Qualität:** jede Änderung mit passenden Tests (JVM/Robolectric/Roborazzi); Kotlin-Stil des Projekts; Texte in `strings.xml` (DE + EN); Komponenten aus `:core:designsystem` wiederverwenden.
7. **Kompatibilität:** Paket-ID, Signatur, Room-Schema (nur mit Migration + Migrationstest) und DataStore-Schlüssel nicht brechen.
8. **Ergebnisbericht:** knappe Liste geänderter Dateien, offener Punkte und ungeprüfter Annahmen – keine Erfolgsbehauptung ohne Verifikation.

## Orchestrierung (Token-Effizienz, gilt ab Paket 8)
Der Haupt-Agent plant, verteilt, prüft Diffs stichprobenartig, committet und wertet die CI aus – selbst schreibt er nur Kleinkram (Doku, Ein-Zeilen-Fixes).

| Aufgabe | Agent (`.claude/agents/`) | Modell |
|---|---|---|
| Kontext sammeln (Signaturen, Aufrufer, Fundstellen) | `code-scout` (nur lesend) | Haiku |
| Teilpaket implementieren inkl. Tests/Strings | `isolated-builder` | Sonnet |
| Fehlgeschlagene CI analysieren und beheben | `ci-fixer` | Sonnet |

Ablauf je Paket:
1. `code-scout` sammelt die nötigen Signaturen (eine gebündelte Anfrage statt vieler Einzel-Reads).
2. Haupt-Agent legt **API-Vertrag** und **disjunkte Dateisets** fest; Teilpakete laufen parallel als `isolated-builder` im Hintergrund.
3. Haupt-Agent prüft `git diff --stat` und kritische Stellen, committet, pusht, startet die CI (`gh workflow run ci.yml --ref <branch>`) und beobachtet sie im Hintergrund.
4. CI rot → `ci-fixer` mit Run-ID; CI grün → Doku (MASTERPLAN, STATUS, DECISIONS) und PR (gestapelt auf den Vorgänger).
Agenten-Berichte bleiben kurz (Dateiliste, API, Risiken); keine Code-Dumps in den Haupt-Kontext.
