<div align="center">

🇬🇧 English · <a href="README.de.md">🇩🇪 Deutsch</a>

<img src="docs/screenshots/design-glass-dark.png" width="720" alt="C0rePlayer">

# C0rePlayer

**Premium IPTV player for Android · Liquid Glass design · Bring Your Own Content**

<p>
    <a href="https://github.com/klatschanstalt/C0rePlayer/releases/latest"><img src="https://img.shields.io/github/v/release/klatschanstalt/C0rePlayer?label=release&labelColor=0A1224&color=1F6BFF&logo=github&logoColor=white" alt="Release"></a>
    <img src="https://img.shields.io/badge/Android-10%E2%80%9317%20(API%2029%E2%80%9337)-1F6BFF?labelColor=0A1224&logo=android&logoColor=white" alt="Android 10-17">
    <a href="https://github.com/klatschanstalt/C0rePlayer/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-MIT-3D8BFF?labelColor=0A1224" alt="License MIT"></a>
    <a href="https://github.com/klatschanstalt/C0rePlayer/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/klatschanstalt/C0rePlayer/ci.yml?branch=main&label=CI&labelColor=0A1224&color=1F6BFF" alt="CI"></a>
    <img src="https://img.shields.io/badge/Kotlin-Compose-3D8BFF?labelColor=0A1224&logo=kotlin&logoColor=white" alt="Kotlin Compose">
    <img src="https://img.shields.io/badge/F--Droid-ready%20%C2%B7%20reproducible-1F6BFF?labelColor=0A1224" alt="F-Droid ready">
    <img src="https://img.shields.io/badge/No%20ads%20%C2%B7%20No%20tracking-FFFFFF?labelColor=0A1224&color=FFFFFF&labelColor=0A1224" alt="No ads, no tracking">
</p>

</div>

[Screenshots](#gallery) · [Highlights](#highlights) · [All features](#features) · [Variants & download](#download) · [Quick start](#quickstart) · [Technology](#tech) · [Privacy](#privacy) · [Contributing](#contribute) · [License](#license) · [FAQ](#faq)

---

**C0rePlayer** is a free, ad-free player for IPTV playlists and media servers on Android phones, tablets, foldables and Android TV. One app adapts to every screen and input method: touch, D-pad, remote and keyboard. It combines a fast Media3 player, a smooth EPG grid, profiles with parental control and a glassy blue/black/white design in light, dark and OLED themes. No account, no ads, no tracking.

> [!IMPORTANT]
> **Bring Your Own Content (BYOC):** C0rePlayer contains **no channels, playlists, movies, series or streams** and provides no content. The app starts empty. Add only your own legal sources (e.g. your own M3U playlist, Xtream account or self-hosted Plex/Jellyfin/Emby server). DRM and copy protection are never bypassed.

---

<a id="gallery"></a>

## 🖼️ Screenshots

### Phone

<div align="center">

<table>
<tr><td align="center"><img src="docs/screenshots/phone-home-dark.png" width="220" alt="Home"><br><sub>Home</sub></td><td align="center"><img src="docs/screenshots/phone-livetv.png" width="220" alt="Live TV"><br><sub>Live TV</sub></td><td align="center"><img src="docs/screenshots/phone-epg.png" width="220" alt="EPG"><br><sub>EPG</sub></td><td align="center"><img src="docs/screenshots/phone-player.png" width="220" alt="Player"><br><sub>Player</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/phone-player-menu.png" width="220" alt="Playback (VOD)"><br><sub>Playback (VOD)</sub></td><td align="center"><img src="docs/screenshots/phone-vod.png" width="220" alt="Movies & series"><br><sub>Movies & series</sub></td><td align="center"><img src="docs/screenshots/phone-vod-detail.png" width="220" alt="Details"><br><sub>Details</sub></td><td align="center"><img src="docs/screenshots/phone-search.png" width="220" alt="Search"><br><sub>Search</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/phone-playlists.png" width="220" alt="My playlists"><br><sub>My playlists</sub></td><td align="center"><img src="docs/screenshots/phone-sync.png" width="220" alt="Sync"><br><sub>Sync</sub></td><td align="center"><img src="docs/screenshots/phone-settings.png" width="220" alt="Settings"><br><sub>Settings</sub></td><td align="center"><img src="docs/screenshots/phone-onboarding.png" width="220" alt="Onboarding"><br><sub>Onboarding</sub></td></tr>
</table>

</div>

### Tablet & Android TV

<div align="center">

<table>
<tr><td align="center"><img src="docs/screenshots/tablet-home.png" width="400" alt="Tablet"><br><sub>Tablet</sub></td><td align="center"><img src="docs/screenshots/tablet-epg.png" width="400" alt="Tablet EPG"><br><sub>Tablet EPG</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/tv-home.png" width="400" alt="Android TV"><br><sub>Android TV</sub></td><td align="center"><img src="docs/screenshots/tv-livetv.png" width="400" alt="Android TV Live"><br><sub>Android TV Live</sub></td></tr>
</table>

</div>

### Light / Dark

<div align="center">

<table>
<tr><td align="center"><img src="docs/screenshots/phone-home-dark.png" width="220" alt="Dark"><br><sub>Dark</sub></td><td align="center"><img src="docs/screenshots/phone-home-light.png" width="220" alt="Light"><br><sub>Light</sub></td><td align="center"><img src="docs/screenshots/phone-appearance.png" width="220" alt="Appearance"><br><sub>Appearance</sub></td><td align="center"><img src="docs/screenshots/design-glass-light.png" width="220" alt="Glass components (light)"><br><sub>Glass components (light)</sub></td></tr>
</table>

</div>

<sub>Screenshots are rendered from the app's own UI tests with placeholder data.</sub>

---

<a id="highlights"></a>

## ✨ Highlights

<table>
<tr><td width="33%"><h4>🎬 Movies & series</h4>Separate browsers, details, seasons, offline downloads</td><td width="33%"><h4>📺 Live TV</h4>Categories, favorites, catch-up, reminders</td><td width="33%"><h4>🗓️ EPG</h4>Smooth 2D grid with viewport culling and now line</td></tr>
<tr><td width="33%"><h4>🔒 Parental control</h4>Profiles, kids profile, PIN</td><td width="33%"><h4>⚡ Fast</h4>Streaming parsers for huge playlists, Baseline Profile</td><td width="33%"><h4>🌗 Liquid Glass</h4>Blue/black/white, light, dark, OLED, 90/120 Hz</td></tr>
<tr><td width="33%"><h4>📡 Many sources</h4>M3U, Xtream, Plex, Jellyfin, Emby, Stremio, XMLTV</td><td width="33%"><h4>🧒 Kids profile</h4>Restricted content, PIN to leave</td><td width="33%"><h4>🪟 Multi-View & PiP</h4>Up to 4 streams, system PiP, in-app mini player</td></tr>
</table>

---

<a id="features"></a>

## 🧩 All features

All features are free, without paywall or subscription. Hardware-dependent features are marked as such.

### Sources & import

| Feature | Details |
|:---|:---|
| M3U / M3U8 | Streaming parser for very large lists, encoding detection, `.xz` support |
| Xtream Codes | Live, movies, series |
| Plex · Jellyfin · Emby · Stremio | Direct integration of your own servers and add-ons |
| XMLTV (EPG) | Streaming parser (no DOM), `.xz`, manual time offset |
| Import report & duplicates | Summary after each import, duplicate detection |
| Active playlist | Optionally restrict content to one source (default: all) |
| QR transfer | Move sources between devices, optionally without credentials |
| Backup | Encrypted backup and restore with rollback point |
| Auto-Sync | Background sync via WorkManager, selectable interval and Wi-Fi filter |

### Home

- Playlist switcher and search bar
- Continue watching
- Favorite tiles
- Compact TV guide with “Show all”
- “For you”: local recommendations
- Profile avatar with quick switching
- Sheets for “My playlists”, playlist details with server info, and sync checklist

### Live TV & EPG

- 2D EPG grid with viewport culling and a live “now” line
- Categories, favorites, category editor (rename, sort, hide, PIN lock)
- Catch-up/timeshift (Xtream, Flussonic, shift) where the source supports it
- Program reminders (notifications)
- Live sport/event carousels derived from the EPG

### Movies & series

- Separate movie and series browsers across all sources
- Detail views, season/episode matrix
- Offline downloads (Media3 DownloadManager)
- Watch progress and “continue watching”, per profile

### Search

Real-time full-text search (SQLite FTS5) across channels, EPG programs, movies and series.

### Player

| Feature | Details |
|:---|:---|
| Media3 / ExoPlayer | Gestures: brightness, volume, seek, double-tap play/pause; audio track and subtitle menu |
| FFmpeg audio (play variant) | Software decoders for AC-3/E-AC-3/DTS/MP2 |
| Quality, speed, sleep timer | Quality selection, playback speed, sleep timer |
| Pinch zoom, smart zapping | Zoom modes, last-channel switching |
| Audio-Delay | -2000 ms to +2000 ms |
| Subtitles | Embedded tracks, styling, search via OpenSubtitles with your own API key |
| Statistics overlay | Technical stream info |
| Multi-View 2×2 | Up to 4 streams with decoder protection (hardware-dependent) |
| PiP | System Picture-in-Picture with actions; in-app floating mini player |
| Background playback | Audio continues via MediaSession service |
| Recording | Local recording of unprotected streams only |
| Cast | Google Cast (play variant, device-dependent) |
| HDR / Dolby Vision | Detection and playback where the device supports it |
| Frame-rate matching | Display refresh rate adaption (device-dependent) |
| Reconnect & failover | Exponential-backoff reconnect without closing the player; stream failover |
| Multicast | UDP/RTP multicast (needs local network permission) |

### Profiles & parental control

- Multiple profiles, kids profile with restricted content
- PIN protection for categories and for leaving the kids profile
- Watch progress and favorites are kept per profile

### Design

- “C0re Glass” Liquid Glass design system in blue/black/white
- Light, dark and OLED themes
- Animations with a reduced-motion option; 90/120 Hz friendly
- Adaptive layouts for phone, tablet, foldable and TV; split-screen; full D-pad focus
- German and English UI

### Android integration

- Android 17 (targetSdk 37) incl. “Local network” permission flow
- Favorites widget, app shortcuts, deep links (`c0replayer://`)
- Trakt sign-in and scrobbling (optional, your own API key)
- Notifications for reminders and downloads

### Security & privacy

- Credentials encrypted with Android Keystore (AES-GCM); no tokens or credentials in stored URLs or the database
- Unified redirect protection (HTTPS→HTTP blocked, sensitive headers stripped, max. 10 redirects)
- `FLAG_SECURE` on sensitive screens, hardened network security configuration
- No ads, no tracking, no account; encrypted backup with rollback on failure

### Performance

- Baseline Profile: cold start median 692 → 651 ms (−5.9 %) in an emulator run
- Streaming parsers for playlists >100,000 lines and XMLTV >100 MB; Room batches of 1,000
- Viewport culling in the EPG grid

---

<a id="download"></a>

## 📥 Variants & download

Both variants share package ID `com.c0replayer.mobile` and the same signature; the feature set is otherwise identical. Downloads: [GitHub Releases](https://github.com/{R}/releases).

| Channel | Package | Cast | FFmpeg | Google services | Status |
|:---|:---|:---|:---|:---|:---|
| GitHub | `C0rePlayer-android.apk` (play) | yes | built in | Cast only | available |
| GitHub | `C0rePlayer-android-foss.apk` (foss) | no | only if built from source | none | available |
| Google Play | `C0rePlayer-play.aab` | yes | built in | Cast only | in preparation |
| F-Droid | foss | no | built from source | none | in preparation |

### Verify your download

Releases include `SHA256SUMS`, the R8 mapping, a dependency list and a build provenance attestation.

```bash
sha256sum -c SHA256SUMS
gh attestation verify C0rePlayer-android.apk --repo klatschanstalt/C0rePlayer
```

Signing certificate SHA-256 fingerprint (public value):

```text
639236bef7bc2e844a9ea65205ac204e639d2236fc16c42f7884dedbba2fd374
```


---

<a id="quickstart"></a>

## 🚀 Quick start

1. **Install:** download `C0rePlayer-android.apk` from [Releases](https://github.com/klatschanstalt/C0rePlayer/releases/latest) and open it (allow “Install unknown apps” for your browser once). Updates install over the existing app; sources and settings are kept.
2. **Add a source:** open *Settings → Sources* (or the onboarding) and add your own M3U/Xtream/Plex/Jellyfin/Emby/Stremio source and, optionally, an XMLTV guide.
3. **Watch:** pick a channel, movie or series, or search for it.

**Requirements:** Android 10 or newer (API 29–37), phone, tablet, foldable or Android TV / Google TV; Cast needs the play variant and Google services on the device.

---

<a id="tech"></a>

## 🛠️ Technology

Modular clean architecture; the diagram shows the main dependencies (simplified).

```mermaid
graph TD
  APP[app-mobile] --> HOME[feature:home]
  APP --> LIVE[feature:livetv]
  APP --> VOD[feature:vod]
  APP --> SEARCH[feature:search]
  APP --> PUI[feature:player-ui]
  APP --> SET[feature:settings]
  HOME & LIVE & VOD & SEARCH & PUI & SET --> DS[core:designsystem]
  HOME & LIVE & VOD & SEARCH & SET --> DATA[core:data]
  PUI --> PLAYER[core:player]
  DATA --> NET[core:network]
  DATA --> PARS[core:parsers]
  DATA --> DB[core:database]
  DATA --> STORE[core:datastore]
  DB & STORE & NET & PARS & PLAYER --> MODEL[core:model]
  DATA & PLAYER --> COMMON[core:common]
```

| Area | Technology |
|:---|:---|
| Kotlin | 2.4.21 |
| Android Gradle Plugin | 9.5.3 |
| Jetpack Compose | BOM 2026.11.01, Material 3 |
| Media3 / ExoPlayer | 1.11.1 |
| Room (FTS5) | 2.8.5 |
| Hilt | 2.60.1 |
| OkHttp | 5.5.1 |
| Retrofit | 3.0.0 |
| Coil | 3.6.3 |
| Haze (glass blur) | 2.1.0 |
| Roborazzi | 1.79.0 (screenshot tests) |

Versions are taken from `gradle/libs.versions.toml`. Details: [ARCHITECTURE.md](ARCHITECTURE.md), [DECISIONS.md](DECISIONS.md).

### Build

**Via CI:** no local Gradle is required. GitHub Actions builds and tests every push/PR (`ci.yml`: unit tests, debug APK, lint, screenshots); releases (`release.yml`, tag `v*`) are signed and published. The debug APK is available as an artifact of each CI run. The manual workflow `perf.yml` measures cold start, APK size and method count.

<details>
<summary><strong>Optional: build locally (JDK 21 + Android SDK)</strong></summary>

```bash
git clone https://github.com/klatschanstalt/C0rePlayer.git
cd C0rePlayer
cp secrets.properties.example secrets.properties   # optional: your own API keys
./gradlew :app-mobile:assemblePlayDebug --no-daemon
```

**Variants:** `play` (Google Cast and prebuilt FFmpeg audio extension) and `foss` (no Google Play services/Cast; same package ID and signature, e.g. for F-Droid). `foss` only includes FFmpeg if a self-built AAR is passed with `-Pc0re.ffmpegAar=<path>` (build script: `scripts/build-ffmpeg-extension.sh`); without it the software audio decoders (AC-3/DTS/…) are missing, the app still runs. F-Droid details: [docs/fdroid/README.md](docs/fdroid/README.md).

</details>

### Quality

- Unit tests, Robolectric tests and Roborazzi screenshot tests (light/dark/OLED, phone/tablet/TV)
- Android Lint, license check against an allowlist, check for proprietary dependencies in `foss`
- Reproducible builds checked in `reproducible.yml`; 16 KB page-alignment check
- Release gate: tag/version/package ID/signature validation and emulator install (fresh and update)


---

<a id="privacy"></a>

## 🔐 Privacy

C0rePlayer has no ads, no analytics and no account. Credentials and API keys stay encrypted on your device; the app only contacts the sources and services you configure (e.g. your playlist server, OpenSubtitles or Trakt with your own key). Details: [docs/privacy-policy.md](docs/privacy-policy.md) and [SECURITY.md](SECURITY.md).

---

<a id="contribute"></a>

## 🤝 Contributing

Bug reports and ideas are welcome as [issues](https://github.com/klatschanstalt/C0rePlayer/issues). Pull requests: one topic per branch, CI must be green; see [AGENTS.md](AGENTS.md) and [CHANGELOG.md](CHANGELOG.md). Never include real playlist URLs, credentials or API keys in issues or code.

---

<a id="license"></a>

## 📄 License

This project is licensed under the **[MIT License](LICENSE)**.

**FFmpeg notice:** for AC-3/E-AC-3/DTS/MP2 the play variant uses the Media3 FFmpeg audio extension, built separately under the **LGPL**. The build is traceable in the `ffmpeg-extension.yml` workflow. The app contains no DRM circumvention.

---

<a id="faq"></a>

## ❓ FAQ

**Why are there no channels?**  
C0rePlayer is a player, not a content provider. Shipping channels or playlists would be legally problematic; you bring your own.

**What is BYOC?**  
Bring Your Own Content: the app starts empty and you add only sources you are allowed to use.

**play or foss?**  
Same package ID, signature and features, except: play adds Google Cast and the FFmpeg audio decoders; foss has no Google services and no proprietary dependencies.

**Does it run on Android TV?**  
Yes, the same APK supports Android TV / Google TV with Leanback launcher entry and D-pad focus. Behavior can vary by device.

**Is it really free?**  
Yes: no purchases, no subscription, no ads, no account.
