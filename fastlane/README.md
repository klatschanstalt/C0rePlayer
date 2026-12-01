# Fastlane-Metadaten

Struktur `fastlane/metadata/android/<locale>/` (Locales `de-DE`, `en-US`). F-Droid und Google Play lesen dieselbe Struktur.

- `title.txt` (max. 30 Zeichen), `short_description.txt` (max. 80), `full_description.txt` (max. 4000)
- `changelogs/<versionCode>.txt` (max. 500 Zeichen), Dateiname = `versionCode` (2.5.0 = 11 ... 2.0.0 = 3; 1.x nicht abgebildet)
- `images/` (nicht eingecheckt, bis erzeugt): `icon.png` (512x512), `featureGraphic.png` (1024x500), `phoneScreenshots`, `sevenInchScreenshots`, `tenInchScreenshots`, `tvScreenshots`

Inhalt: keine Sender, Playlists oder Marken; nur Hinweis auf eigene legale Quellen (BYOC).

## Grenzen
- Play: je Screenshot-Typ 2 bis 8 Bilder, Feature-Grafik Pflicht, Icon 512x512 PNG.
- F-Droid nutzt dieselben Texte/Bilder; Changelog je `versionCode` wird beim Build angezeigt.

## Aktualisieren
1. Changelog: `python3 scripts/fastlane/changelog.py <versionName> <versionCode>` (liest `CHANGELOG.md`, schreibt beide Locales; en-US danach von Hand übersetzen, da das Skript den deutschen Text kopiert).
2. Bilder: CI laufen lassen (Artefakt `design-screenshots`), dann Workflow `Fastlane-Bilder` mit der Lauf-ID starten. Artefakt `fastlane-images` entpacken und nach `fastlane/metadata/android/<locale>/images/` übernehmen und committen (der Workflow committet nicht).
3. Texte bei Funktionsänderungen von Hand pflegen; Längen prüfen.
4. Tests der Skripte: `python3 -m unittest discover -s scripts/fastlane`.
