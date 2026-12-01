# Hinweise für Play-Reviewer (App-Zugriff / Release-Notes für Prüfung)

## Zu Review-Hinweis
C0rePlayer ist ein reiner Medienplayer nach dem Prinzip BYOC (Bring Your Own Content). Die App enthält keine Sender, Streams, Logos, Playlists oder Demo-URLs und startet leer. Sie umgeht kein DRM/keinen Kopierschutz. Inhalte stammen ausschließlich aus vom Nutzer eingetragenen, rechtmäßig genutzten Quellen. Keine Werbung, keine Käufe, kein Konto, kein Tracking.

## Testquelle für die Prüfung
Wir stellen keine fest einkodierte URL bereit. Verwenden Sie eine rechtmäßig nutzbare öffentliche Test-Quelle Ihrer Wahl:
1. Öffentlich lizenzierte Testvideos (z. B. frei lizenzierte Open-Movie-Projekte oder Herstellerdemos mit offener Nutzungserlaubnis) als HLS/MP4-URL: `<TEST_STREAM_URL>`.
2. Alternativ eine M3U-Datei mit nur solchen Einträgen: `<TEST_M3U_URL>`.
3. Oder einen eigenen Jellyfin-/Plex-Testserver mit eigenen Inhalten: `<SERVER_URL>`, Benutzer `<USER>` (Zugangsdaten nur in der Play Console „App-Zugriff“ hinterlegen, nie im Repo).

## Schritte
1. App starten → Einstellungen → Quellen → „M3U hinzufügen“ → Platzhalter-URL oben eintragen → Speichern; Synchronisierung abwarten.
2. Live-TV bzw. Filme öffnen, Eintrag antippen → Wiedergabe, Gesten, Untertitel-/Tonspurmenü, Bild-in-Bild.
3. Cast-Symbol (nur Variante play) zeigt Geräte im selben WLAN.
4. Foreground-Services: Wiedergabe starten und App verlassen (Medien-Benachrichtigung = mediaPlayback); Download eines VOD-Titels oder Quellen-Sync (= dataSync).

## Hinweis
Platzhalter `<...>` vor Einreichung lokal ersetzen; echte URLs/Zugangsdaten gehören nicht in dieses Repository.
