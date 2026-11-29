# Sicherheit – C0rePlayer

## Sicherheitslücken melden
Bitte **keine öffentlichen Issues** für Sicherheitslücken. Nutze die private Meldung über GitHub („Security“ → „Report a vulnerability“) im Repository `klatschanstalt/C0rePlayer`. Wir bestätigen den Eingang so schnell wie möglich.

## Unterstützte Versionen
Sicherheitskorrekturen erhält jeweils das neueste Release auf der [Releases-Seite](https://github.com/klatschanstalt/C0rePlayer/releases).

## Sicherheitsmodell (Kurzfassung)
- **Keine Inhalte, kein Tracking:** Die App enthält keine Werbung, keine Analyse-/Telemetrie-SDKs und überträgt keine personenbezogenen Daten an eigene Server. Netzwerkverbindungen entstehen nur zu vom Nutzer eingetragenen Quellen und optional zu Trakt/OpenSubtitles mit eigenen Schlüsseln.
- **Zugangsdaten:** lokal mit AES-256-GCM verschlüsselt; Schlüssel im Android Keystore (nicht exportierbar). Kindersicherungs-PIN als PBKDF2-SHA256-Hash mit Salt.
- **Protokolle/Absturzberichte:** URLs, Xtream-Pfade, Query-Parameter mit Zugangsdaten und Auth-Header werden geschwärzt. Absturzberichte verlassen das Gerät nur, wenn der Nutzer sie selbst teilt.
- **Klartext-HTTP:** viele IPTV-Quellen bieten nur HTTP an; Klartext ist daher erlaubt. Zugangsdaten über HTTP sind für Dritte im Netzwerk lesbar – HTTPS-Quellen werden empfohlen.
- **Updates:** Releases werden in GitHub Actions gebaut und signiert; der Workflow bricht ab, wenn das Signaturzertifikat vom vorherigen Release abweicht.

## Bekannte offene Punkte
Werden im Rahmen von `MASTERPLAN.md` (Pakete 1 und 12) behoben und hier nach Abschluss entfernt.
