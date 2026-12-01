# Play Console: Data safety (Antworten fürs Formular)

Grundlage: C0rePlayer sammelt keine Daten auf eigenen Servern, enthält keine Werbe-/Analyse-SDKs. Privacy-Policy-URL: `https://klatschanstalt.github.io/C0rePlayer/privacy`.

| Frage | Antwort | Begründung |
|---|---|---|
| Erhebt oder teilt die App Nutzerdaten? | **Nein** (nichts verlässt das Gerät Richtung Entwickler/Dritte) | Alle Daten lokal; Verbindungen gehen vom Gerät direkt zu vom Nutzer gewählten Servern (Nutzeraktion, kein „Teilen“ im Sinne des Formulars). |
| Alle Daten bei der Übertragung verschlüsselt? | Ja, soweit der Server HTTPS bietet; Nutzer-Quellen können HTTP sein (BYOC) | Im Formular „Ja“ nur wählen, wenn keine Übertragung erhoben wird; sonst Hinweis in der Beschreibung. |
| Möglichkeit, Löschung zu beantragen? | Nicht zutreffend (keine serverseitigen Daten); lokale Daten per App/Deinstallation löschbar | |
| Standort, Kontakte, Fotos, Gesundheit, Finanzen | Nicht erhoben | |
| Persönliche Infos / Gerätekennungen / Werbe-ID | Nicht erhoben | Keine Werbe-ID, kein Analytics. |
| App-Aktivität (Verlauf) | Nicht erhoben (nur lokal gespeichert, nicht übertragen) | |
| Absturzprotokolle/Diagnose | Nicht erhoben | Nur manuelles Teilen durch Nutzer. |
| Optionale Dienste Trakt / OpenSubtitles | Nutzergesteuerte Direktverbindung mit eigenem Schlüssel; Entwickler erhält nichts | In Beschreibung und Policy erwähnt. Falls die Prüfung Rückfragen hat: Eingaben „App-Aktivität/Suchverlauf“ an Drittanbieter nur auf Nutzerveranlassung. |
| Google Cast (play) | Geräte-Discovery im lokalen Netz durch Google-Cast-SDK | Policy erwähnt; Google Play-Dienste Bestimmungen gelten. |
| Sicherheitspraktiken | Zugangsdaten verschlüsselt (Android Keystore); Daten-Backup nur passwortverschlüsselt vom Nutzer | |
| Familienrichtlinie | Nicht an Kinder gerichtet | Siehe listing-checklist.md. |

Vor jeder Einreichung gegen den tatsächlichen Stand (Manifest, Abhängigkeiten) abgleichen.
