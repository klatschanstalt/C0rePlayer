# Architecture

How C0rePlayer is structured and how its main flows work. User-facing information lives in the README ([Deutsch](../README.md) · [English](../README.en.md)); contribution rules in [CONTRIBUTING.md](../CONTRIBUTING.md).

## Modules

```
app-mobile ──► feature:* ──► core:data ──► core:database, core:datastore, core:network, core:parsers
    │              │                         │
    │              └──► core:player ◄────────┘ (PlaybackTracker, ContentResolver via core:model)
    └──► core:common, core:model (used by everything)

app-desktop ──► core:parsers, core:network, core:foundation, core:model   (pure Kotlin/JVM, shared with Android)
            └──► core:data-jvm ──► core:database-jvm, core:datastore-jvm   (desktop twins compiled from the Android modules' sources)
```

| Module | Responsibility |
|---|---|
| `app-mobile` | Application (Hilt, WorkManager, crash reporter), `MainActivity`, glass shell (`C0reShell` with `GlassNavBar` on phones, `GlassNavRail` on tablets/TV), PiP, deep links, app shortcuts, favourites widget |
| `app-desktop` | Windows and Linux app: Compose Desktop shell with Live TV, TV guide grid, movies, series, search, downloads/recordings, multi-view, mini player window, Google Cast (own CASTV2 client + mDNS), profiles/parental PIN/backup and source management on top of the desktop twins; manual composition root (`AppGraph`), background sync while running (`DesktopSync`); libmpv playback via JNA (GPU window or software render API) with resume; MSI built with an own WiX definition (`app-desktop/installer`, `scripts/build-msi.ps1`, no custom-action DLLs, per-user, MajorUpgrade) and portable ZIP, headless `--self-test`, `--e2e-test` (playback, download, recording, multi-view on Windows) and screen-render tests |
| `core:model` | Domain models and interfaces (`ContentResolver`, `PlaybackTracker`, `WidgetUpdater`); pure Kotlin/JVM |
| `core:foundation` | Pure Kotlin/JVM core shared with the desktop app: `AppResult`/`AppError`, dispatcher qualifiers, text normalisation, URL/time helpers, crash-report formatting and redaction, local-network policy |
| `core:common` | Android layer on top of `core:foundation`: Hilt dispatcher/clock modules, `UiText`, crash report store and handler, shared strings |
| `core:data` | Source sync (M3U, Xtream Codes, Plex, Jellyfin, Emby, Stremio, XMLTV), WorkManager scheduling, connection test, stream resolution, backup, profiles, Trakt |
| `core:database` | Room (migrations in `C0reDatabase.ALL_MIGRATIONS`, migration tests), FTS5 full-text search with FTS4 fallback, batch writer (1,000 rows per transaction) |
| `core:datastore` | AES-256-GCM encrypted DataStore (key in Android Keystore), parental-control PIN (PBKDF2) |
| `core:data-jvm`, `core:database-jvm`, `core:datastore-jvm` | Desktop twins: compile source sync, profiles, backup, entities, DAOs, repositories and preference/PIN logic directly from `core:data`/`core:database`/`core:datastore` (single source of truth; Android string resources become a generated `R` via `c0re.jvm.androidstrings`) and add desktop counterparts – Room with bundled SQLite (FTS5), a DPAPI-protected key on Windows, a monotonic boot clock. `DatabaseParityTest` keeps schema version, entities and DAOs identical |
| `core:network` | Pure Kotlin/JVM (Hilt via `hilt-core`): OkHttp/Retrofit clients, `UrlRedactor`, tolerant JSON decoding, `ApiHttpClient` (180 s call timeout, HTTPS→HTTP redirect protection; streams use the base client), `cast/HeaderRelay` (local LAN-bound relay for Cast streams that need User-Agent/Referrer: per-session token, host allowlist, GET/HEAD/Range, HLS rewriting; DASH only via `BaseURL`/relative paths) |
| `core:parsers` | Pure Kotlin/JVM: streaming M3U parser, XMLTV via `XmlPullParser` (no DOM; platform parser on Android, kxml2 on desktop), sports classifier, `CatchupUrlBuilder` |
| `core:player` | Media3 engine (`C0rePlayerManager`, `PlayerFactory`), smart reconnect, audio delay, multi-view, downloads, recording, `MediaSessionService`, vendor-neutral `CastController` |
| `core:cast` | Google Cast implementation of `CastController` via Media3 `RemoteCastPlayer` |
| `core:designsystem` | "C0re Liquid Glass": tokens, glass components, theme, focus/motion, multipreview annotations |
| `feature:*` | `home`, `livetv` (EPG grid, category editor), `vod`, `search`, `player-ui`, `settings` |
| `baselineprofile` | Baseline profile generator and startup benchmark (only with `-Pc0re.perf=true`) |

## Android build
One variant, application ID `com.c0replayer.mobile`: Google Cast (`:core:cast`, Hilt binding `CastManager` → `CastController` in `app-mobile/src/main`; the Cast button stays inactive without Google services) and the prebuilt FFmpeg audio AAR from `app-mobile/libs` (SHA-256 verified). Distribution is only via GitHub Releases and the built-in updater.

Common tasks: `:app-mobile:assembleDebug`, `testDebugUnitTest`, `:app-mobile:lintDebug`. Release assets: `C0rePlayer-android.apk`, `C0rePlayer-android-foss.apk` (byte-identical transition copy for installations of the former foss variant, up to 2.19.x) and `SHA256SUMS`.

## Core flows
- **Sync:** `SyncScheduler` → `SourceSyncWorker` → `SourceSyncRepository` → parser/client → `BatchWriter` (sync token) → `removeStale`.
- **Playback:** route → `PlayerViewModel.resolveAndPlay` → `ContentResolver` (stream URL, headers) → `C0rePlayerManager.play` → ExoPlayer; progress and Trakt scrobbling via `PlaybackTracker`.
- **Favourites widget (Glance):** the widget loads its data itself from the database (`FavoritesLoader`), so it renders after process death, reboot and app updates. The data layer reports changes through `WidgetUpdater` (favourites, hidden/locked categories, profile switch) and the sync worker refreshes it after every sync, so updates do not depend on a running UI.
- **Crash reports:** `CrashReporter` (uncaught handler) + `CrashReportStore` → dialog on next start, redacted, shared only by the user.

## Build and delivery
Convention plugins in `build-logic` (`c0re.android.*`, plus `c0re.jvm.library`/`c0re.jvm.hilt` for pure JVM modules); `gradle/libs.versions.toml` is the single source of library versions. Workflows in `.github/workflows`:

| Workflow | Purpose |
|---|---|
| `ci.yml` | Push/PR: public-tree and secret checks; a `changes` job runs only the affected parts on pull requests (Android: unit/Robolectric/Roborazzi tests, debug APKs, licence checks, lint as a parallel job; desktop: Windows MSI/ZIP with install, self- and E2E tests, Linux .deb/Arch packages with self- and E2E tests under Xvfb). Slow deep checks (updater E2E, codec matrix, installs in Debian/Ubuntu/Arch containers) run on `main`, on manual dispatch, for packaging/updater changes or with the PR label `full-ci` |
| `qa.yml` | Manual: R8 configuration analysis, SBOM, emulator smoke tests, phone/TV journeys with Perfetto triage |
| `release.yml` | Tag `v*`: signed APK, validation, 16 KB page check, `SHA256SUMS`, emulator release gate, build provenance, GitHub release |
| `release-gate.yml` | Reusable: emulator smoke and upgrade test of the release candidate |
| `release-retention.yml` | Reusable (after `publish`) and manual dry run: verifies the new release (assets, checksums, signature, latest links), then keeps only the two newest product releases; tags, pre-releases and drafts stay |
| `perf.yml` | Manual: macrobenchmark (cold start, APK size, method count) |
| `ffmpeg-extension.yml` | Manual: builds the FFmpeg audio extension as immutable pre-releases |
| `readme-assets.yml`, `readme-preview.yml` | README images and README preview rendering |

Release checks (tag vs. version, certificate pinning, assets) are described in [SECURITY.md](../SECURITY.md).

## Further building blocks
- **Adaptive UI:** phone, tablet, foldable and TV layouts with D-pad focus on top of `core:designsystem`.
- **Profiles & parental control:** kids profiles hide PIN-locked categories in Live TV, VOD, Home, Search and the player.
- **Backup & transfer:** encrypted backup format `C0RB` (PBKDF2 + AES-256-GCM, via the system file picker; contains sources with credentials, favorites, category customizations, profiles, settings, parental-PIN hash, OpenSubtitles/Trakt access and watch progress keyed by source + remote ID, re-mapped to new IDs after the post-import sync; no content, catch-up progress or downloads); QR transfer of a source.
- **Entry points:** deep links `c0replayer://`, app shortcuts, Glance favourites widget.
- **Desktop HLS downloads:** `HlsDownloader`/`HlsParser` (pure JVM + OkHttp): VOD only, best variant, TS appended to `.ts` or fMP4 (`EXT-X-MAP`) to `.mp4`, separate audio rendition as `<name>.audio.*` loaded by mpv via `audio-files`, AES-128 decryption, sidecar `<name>.hls` for resume; live and SAMPLE-AES/DRM rejected.
- **Recording:** `RecordingService` + `StreamRecorder` (unprotected TS/HLS only).
- **Network security:** `network_security_config.xml` allows cleartext (many IPTV sources are HTTP-only) but trusts system CAs only; see [SECURITY.md](../SECURITY.md).

## Local tooling
- `scripts/gradle-local.sh`: resource-limited Gradle wrapper for small machines (no daemon, two workers).
- `scripts/measure.sh`: runs a command and logs its duration and peak system RAM (e.g. to size local builds).
- `scripts/render-previews.sh` + `scripts/preview_lint.py`: renders Compose previews without a device and checks overlap/contrast.
- `scripts/security-scan.sh`: SBOM (CycloneDX/SPDX), CVE scan, secret scan.
- `scripts/build-deb.sh`, `scripts/build-arch-pkg.sh` (+ `packaging/linux`, `packaging/arch`): Linux packages (.deb for Debian/Ubuntu, .pkg.tar.zst for Arch; system libmpv); `scripts/test-linux-packages.sh` installs them in Debian 12, Ubuntu 22.04/24.04 and Arch containers and runs the self-test.
- `scripts/fetch-libmpv-windows.sh`: downloads the pinned libmpv Windows build for `app-desktop` and verifies its SHA-256.
- `scripts/make-desktop-icon.py`, `scripts/make-brand-assets.py`: app icons (Windows `.ico`, window icon in `app-desktop/src/main/resources`, Linux hicolor PNGs) and the composite brand images in `docs/brand` (devices, desktop, social preview) from `docs/brand/source`; desktop screenshots come from `BrandScreenshotTest` (`-Pc0re.brandShots=true`, neutral demo data).
- `scripts/check-docs.py`: CI check that public docs are current (relative links/images exist, every release file is explained in both READMEs, CHANGELOG entry for the current version, matching DE/EN outline).
- `scripts/check-public-tree.sh`: blocks internal or sensitive files from being committed (CI and `.githooks/pre-commit`).
- `scripts/device-journeys.sh` + `scripts/trace_summary.py`: phone/TV journeys on an emulator and Perfetto summaries.
