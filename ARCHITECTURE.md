# ARCHITECTURE – C0rePlayer

Stand: v1.0.1. Wird mit jedem Arbeitspaket aus `MASTERPLAN.md` aktualisiert.

## Module

```
app-mobile ──► feature:* ──► core:data ──► core:database, core:datastore, core:network, core:parsers
    │              │                         │
    │              └──► core:player ◄────────┘ (PlaybackTracker, ContentResolver über core:model)
    └──► core:common, core:model (von allen genutzt)
```

| Modul | Verantwortung |
|---|---|
| `app-mobile` | Application (Hilt, WorkManager, CrashReporter), `MainActivity`, `NavigationSuiteScaffold`, PiP, Deep-Link aus Erinnerungen |
| `core:model` | Domain-Modelle und Schnittstellen (`ContentResolver`, `PlaybackTracker`) |
| `core:common` | Dispatcher, `AppResult`/`AppError`, Text-Normalisierung, Absturzberichte + Schwärzung |
| `core:data` | Quellen-Sync (M3U, Xtream, Plex, Jellyfin, Emby, Stremio, XMLTV), WorkManager-Scheduling, Verbindungstest, Stream-Auflösung, Trakt |
| `core:database` | Room v2, FTS5 (FTS4-Fallback), Batch-Writer (1.000er-Transaktionen) |
| `core:datastore` | AES-256-GCM-verschlüsselter DataStore (Keystore), PIN (PBKDF2) |
| `core:network` | OkHttp/Retrofit-Clients, `UrlRedactor`, tolerante JSON-Dekodierung |
| `core:parsers` | Streaming-M3U, XMLTV (XmlPullParser), Sport-Klassifikator, `CatchupUrlBuilder` |
| `core:player` | Media3-Engine (`C0rePlayerManager`, `PlayerFactory`), Reconnect, Audio-Delay, Multi-View, Downloads, Cast, `MediaSessionService` |
| `feature:*` | home, livetv (EPG-Grid, Kategorien-Editor), vod, search, player-ui, settings |

## Kernabläufe
- **Sync:** `SyncScheduler` → `SourceSyncWorker` → `SourceSyncRepository` → Parser/Client → `BatchWriter` (syncToken) → `removeStale`.
- **Wiedergabe:** Route → `PlayerViewModel.resolveAndPlay` → `ContentResolver` (Stream-URL, Header) → `C0rePlayerManager.play` → ExoPlayer; Fortschritt/Trakt über `PlaybackTracker`.
- **Absturzberichte:** `CrashReporter` (Uncaught-Handler) + `CrashReportStore` → Dialog beim nächsten Start (geschwärzt).

## Build & Auslieferung
Convention-Plugins in `build-logic`; Versionskatalog `gradle/libs.versions.toml`. CI (`ci.yml`) für Push/PR; Release (`release.yml`) bei Tag `v*`: Tests, Signierung aus Secrets, Zertifikatsvergleich mit letztem Release, GitHub-Release.

## Geplante Zielarchitektur (siehe MASTERPLAN)
Neues `core:designsystem` (Tokens, Glass-Komponenten, gemeinsame UI-Bausteine); Paging3 in DAOs/Features; TV-Unterstützung in `app-mobile` über adaptive Layouts und Fokus-Handling.
