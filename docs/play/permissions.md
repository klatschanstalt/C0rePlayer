# Berechtigungen und Begründungen (Play Console / Reviewer)

| Berechtigung | Zweck |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Abruf der vom Nutzer eingetragenen Quellen (M3U/Xtream/Plex/Jellyfin/Emby/Stremio), Streaming, Netzwerkstatus für Reconnect/Sync. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Wiedergabedienst (Media3 MediaSession): Audio/Video läuft bei ausgeschaltetem Bildschirm oder im Hintergrund weiter, mit Medien-Benachrichtigung und Steuerung. |
| `FOREGROUND_SERVICE_DATA_SYNC` | Vom Nutzer gestartete oder geplante Langläufer: Quellen-/EPG-Synchronisierung großer Playlists, Offline-Downloads und lokale Aufnahme ungeschützter Streams; sichtbare Benachrichtigung mit Abbruch. |
| `POST_NOTIFICATIONS` (Android 13+) | Wiedergabesteuerung, Download-/Sync-Fortschritt und vom Nutzer gesetzte Sendungs-Erinnerungen. Wird erst bei Bedarf angefragt; App funktioniert auch ohne. |
| `ACCESS_LOCAL_NETWORK` (Android 16+) | Zugriff auf Server im Heimnetz (Plex/Jellyfin/Emby/lokale Streams) und Cast-Geräte-Suche. |
| `CHANGE_WIFI_MULTICAST_STATE` | Multicast (mDNS/SSDP) zur Auffindung von Cast-Geräten und lokalen Servern im Heimnetz. |
| `RECEIVE_BOOT_COMPLETED` | Planung von Hintergrund-Sync und Sendungs-Erinnerungen nach Neustart erneut anlegen. |
| `WAKE_LOCK` | Verhindert Einschlafen der CPU bei laufender Wiedergabe, Downloads und Synchronisierung (Media3/WorkManager). |

Hinweise
- Keine Berechtigung für Standort, Kontakte, Kamera, Mikrofon, Speicher-Vollzugriff.
- Foreground-Service-Deklaration in der Play Console: Typen `mediaPlayback` und `dataSync` mit kurzer Beschreibung und Demonstrations-Video/Anleitung (siehe review-notes.md).
- Vor Einreichung gegen das gemergte Manifest abgleichen (`app-mobile/src/main/AndroidManifest.xml`, Merge-Manifest der Variante play).
