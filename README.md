<p align="center"><b>English</b> &nbsp;·&nbsp; <a href="README.de.md">Deutsch</a></p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/hero-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/hero-light.svg">
    <img src="docs/brand/hero-dark.svg" alt="C0rePlayer: Liquid Glass IPTV and media player for Android phones, tablets, foldables and Android TV" width="100%">
  </picture>
</p>

<h3 align="center">Your content. One beautiful player.</h3>

<p align="center">
  A free, ad-free IPTV and media player for Android phones, tablets, foldables and Android TV.<br>
  Bring your own playlists and media servers. No account, no ads, no tracking.
</p>

<p align="center">
  <a href="https://github.com/klatschanstalt/C0rePlayer/releases/latest"><img src="https://img.shields.io/github/v/release/klatschanstalt/C0rePlayer?label=release&labelColor=0A1224&color=1F6BFF&logo=github&logoColor=white" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-1F6BFF?labelColor=0A1224&logo=android&logoColor=white" alt="Android 10 and newer">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-3D8BFF?labelColor=0A1224" alt="MIT license"></a>
  <a href="https://github.com/klatschanstalt/C0rePlayer/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/klatschanstalt/C0rePlayer/ci.yml?branch=main&label=CI&labelColor=0A1224&color=1F6BFF" alt="CI status"></a>
  <img src="https://img.shields.io/badge/no%20ads%20%C2%B7%20no%20tracking-0A1224?labelColor=0A1224&color=3D8BFF" alt="No ads, no tracking">
</p>

<p align="center">
  <a href="https://github.com/klatschanstalt/C0rePlayer/releases/latest"><b>⬇️ Download latest APK</b></a>
  &nbsp;·&nbsp;
  <a href="https://c0re.pw"><b>🌐 c0re.pw</b></a>
  &nbsp;·&nbsp;
  <a href="#quick-start">Quick start</a>
  &nbsp;·&nbsp;
  <a href="#faq">FAQ</a>
</p>

<p align="center">
  <img src="docs/brand/devices.png" alt="C0rePlayer on a phone, a tablet and an Android TV screen" width="92%">
</p>

> [!IMPORTANT]
> **Bring Your Own Content (BYOC).** C0rePlayer ships with **no channels, playlists, movies, series or streams** and provides no content. The app starts empty; you add only sources you are allowed to use. DRM and copy protection are never bypassed.

---

## Why C0rePlayer

<table>
  <tr>
    <td width="33%" valign="top"><b>🌐 One app, every screen</b><br>The same APK adapts to phone, tablet, foldable and Android TV: touch, D-pad, remote and keyboard, split-screen and system Picture-in-Picture.</td>
    <td width="33%" valign="top"><b>🔌 Many sources, one library</b><br>M3U/M3U8, Xtream Codes, Plex, Jellyfin, Emby, Stremio and XMLTV guides, searchable together.</td>
    <td width="33%" valign="top"><b>🆓 Everything is free</b><br>No paywall, no subscription, no ads, no account. Multi-View, catch-up, downloads and the rest are all included.</td>
  </tr>
  <tr>
    <td valign="top"><b>⚡ Built for huge lists</b><br>Streaming parsers read playlists with more than 100,000 lines and XMLTV files over 100 MB without loading them into memory.</td>
    <td valign="top"><b>🔒 Private by design</b><br>Credentials are encrypted on the device, there is no analytics, and the app only talks to the sources you configure.</td>
    <td valign="top"><b>🪟 Liquid Glass design</b><br>A glassy blue/black/white interface in light, dark and OLED themes, with a reduced-motion option.</td>
  </tr>
</table>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/phone-home-dark.png" width="23%" alt="Home with continue watching, favorites and TV guide">
  <img src="docs/screenshots/phone-livetv.png" width="23%" alt="Live TV with categories and channels">
  <img src="docs/screenshots/phone-epg.png" width="23%" alt="2D EPG grid">
  <img src="docs/screenshots/phone-player.png" width="23%" alt="Player">
</p>
<p align="center"><sub>Home · Live TV · EPG · Player</sub></p>

<p align="center">
  <img src="docs/screenshots/tablet-epg.png" width="48%" alt="EPG grid on a tablet">
  <img src="docs/screenshots/tv-livetv.png" width="48%" alt="Live TV on Android TV">
</p>
<p align="center"><sub>Tablet EPG · Android TV Live TV</sub></p>

<details>
<summary><b>More screenshots</b></summary>
<br>
<p align="center">
  <img src="docs/screenshots/phone-vod.png" width="23%" alt="Movies and series browser">
  <img src="docs/screenshots/phone-vod-detail.png" width="23%" alt="Movie details">
  <img src="docs/screenshots/phone-search.png" width="23%" alt="Search">
  <img src="docs/screenshots/phone-player-menu.png" width="23%" alt="Playback menu">
</p>
<p align="center">
  <img src="docs/screenshots/phone-playlists.png" width="23%" alt="My playlists">
  <img src="docs/screenshots/phone-sync.png" width="23%" alt="Sync">
  <img src="docs/screenshots/phone-settings.png" width="23%" alt="Settings">
  <img src="docs/screenshots/phone-onboarding.png" width="23%" alt="Onboarding">
</p>
<p align="center">
  <img src="docs/screenshots/phone-home-dark.png" width="23%" alt="Dark theme">
  <img src="docs/screenshots/phone-home-light.png" width="23%" alt="Light theme">
  <img src="docs/screenshots/phone-appearance.png" width="23%" alt="Appearance settings">
  <img src="docs/screenshots/design-glass-light.png" width="23%" alt="Glass components in the light theme">
</p>
<p align="center"><sub>Movies &amp; series · Details · Search · Playback menu · My playlists · Sync · Settings · Onboarding · Dark · Light · Appearance · Glass components</sub></p>
</details>

<sub>Screenshots are rendered from the app's own UI tests with placeholder data.</sub>

---

## Features

<table>
  <tr>
    <td align="center" width="20%"><img src="docs/brand/icon-live.svg" width="56" alt="Live TV icon"><br><b>Live TV &amp; EPG</b></td>
    <td align="center" width="20%"><img src="docs/brand/icon-vod.svg" width="56" alt="Movies and series icon"><br><b>Movies &amp; series</b></td>
    <td align="center" width="20%"><img src="docs/brand/icon-player.svg" width="56" alt="Player icon"><br><b>Player</b></td>
    <td align="center" width="20%"><img src="docs/brand/icon-devices.svg" width="56" alt="Devices icon"><br><b>Devices</b></td>
    <td align="center" width="20%"><img src="docs/brand/icon-privacy.svg" width="56" alt="Privacy icon"><br><b>Privacy</b></td>
  </tr>
</table>

### 📺 Live TV & EPG

- Smooth 2D EPG grid with a live "now" line
- Categories: rename, sort, hide and PIN-lock; channel favorites
- Catch-up/timeshift (Xtream, Flussonic, shift) where the source supports it
- Program reminders and live sport/event carousels derived from the EPG
- Local recording of unprotected streams

### 🎬 Movies & series

- Separate movie and series browsers across all sources, details, season/episode matrix
- Continue watching per profile and offline downloads
- Real-time full-text search across channels, EPG programs, movies and series

### ▶️ Player

- Media3/ExoPlayer with gestures (brightness, volume, seek, double-tap), audio track and subtitle menu
- Audio delay from -2000 ms to +2000 ms, playback speed, sleep timer, zoom modes
- Multi-View with up to 4 streams, system Picture-in-Picture, in-app mini player, background audio
- Automatic reconnect with exponential backoff, without closing the player
- HDR and Dolby Vision where the device supports it; Google Cast in the play variant

### 📱 Devices

- Android 10 or newer; phone, tablet, foldable, Android TV / Google TV (Leanback launcher entry)
- Touch, D-pad, remote and keyboard; split-screen; portrait and landscape
- Favorites widget, app shortcuts and deep links
- German and English interface

### 🔐 Privacy

- Profiles including a kids profile; PIN protection for categories and for leaving the kids profile
- Credentials encrypted with the Android Keystore; encrypted backup
- No ads, no analytics, no account, no VPN client

<details>
<summary><b>Full feature list</b></summary>

#### Sources & import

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

#### Home

- Playlist switcher and search bar, continue watching, favorite tiles
- Compact TV guide with "Show all", local "For you" recommendations
- Profile avatar with quick switching
- Sheets for "My playlists", playlist details with server info, and a sync checklist

#### Player details

| Feature | Details |
|:---|:---|
| FFmpeg audio (play variant) | Software decoders for AC-3/E-AC-3/DTS/MP2 |
| Quality, speed, sleep timer | Quality selection, playback speed, sleep timer |
| Pinch zoom, smart zapping | Zoom modes, last-channel switching |
| Subtitles | Embedded tracks, styling, search via OpenSubtitles with your own API key |
| Statistics overlay | Technical stream info |
| Multi-View 2×2 | Up to 4 streams with decoder protection (hardware-dependent) |
| PiP | System Picture-in-Picture with actions; in-app floating mini player |
| Recording | Local recording of unprotected streams only |
| Frame-rate matching | Display refresh-rate adaption (device-dependent) |
| Reconnect & failover | Exponential-backoff reconnect; stream failover |
| Multicast | UDP/RTP multicast (needs local network permission) |

#### Integration & design

- Android 17 (targetSdk 37) including the "Local network" permission flow
- Trakt sign-in and scrobbling (optional, your own API key)
- Notifications for reminders and downloads
- "C0re Glass" Liquid Glass design system; light, dark and OLED themes; 90/120 Hz friendly
- Adaptive layouts with full D-pad focus

Hardware-dependent features are marked as such; their availability varies by device.

</details>

---

## Sources

| | | |
|:---|:---|:---|
| **M3U / M3U8** playlists | **Xtream Codes** accounts | **XMLTV** guides |
| **Plex** | **Jellyfin** | **Emby** |
| **Stremio** add-ons | Auto-sync in the background | QR transfer between devices |

You add your own, legal sources. C0rePlayer does not provide any.

---

## Download

**[⬇️ Download latest APK](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** from GitHub Releases. Updates install over the existing app; sources and settings are kept.

> Google Play and F-Droid: planned.

| Variant | File | Notes |
|:---|:---|:---|
| **play** | `C0rePlayer-android.apk` | Google Cast and FFmpeg audio decoders |
| **foss** | `C0rePlayer-android-foss.apk` | No Google services, no proprietary dependencies |

Both variants share the package ID `com.c0replayer.mobile` and the same signature. Otherwise the feature set is the same.

<details>
<summary><b>Verify your download</b></summary>

Each release includes `SHA256SUMS`, a dependency list and a build provenance attestation.

```bash
sha256sum -c --ignore-missing SHA256SUMS
gh attestation verify C0rePlayer-android.apk --repo klatschanstalt/C0rePlayer
```

Signing certificate SHA-256 fingerprint (public value):

```text
639236bef7bc2e844a9ea65205ac204e639d2236fc16c42f7884dedbba2fd374
```

</details>

---

## Quick start

1. **Install.** Download the APK from [Releases](https://github.com/klatschanstalt/C0rePlayer/releases/latest) and open it. Allow "Install unknown apps" for your browser once.
2. **Add a source.** Open *Settings → Sources* (or the onboarding) and add your own M3U, Xtream, Plex, Jellyfin, Emby or Stremio source, optionally with an XMLTV guide.
3. **Watch.** Pick a channel, movie or series, or search for it.

**Requirements:** Android 10 or newer, on a phone, tablet, foldable or Android TV / Google TV. Cast needs the play variant and Google services on the device.

---

## Privacy & security

C0rePlayer has no ads, no analytics and no account. Credentials and API keys stay encrypted on your device. The app only contacts the sources and services you configure, for example your playlist server, or OpenSubtitles and Trakt with your own key.

- Privacy policy: **[c0re.pw/privacy](https://c0re.pw/privacy/)**
- Security model and how to report a vulnerability: **[SECURITY.md](SECURITY.md)**

---

## FAQ

<details>
<summary><b>Why are there no channels?</b></summary>
C0rePlayer is a player, not a content provider. You bring your own playlists and servers.
</details>

<details>
<summary><b>What does BYOC mean?</b></summary>
Bring Your Own Content: the app starts empty and you add only sources you are allowed to use.
</details>

<details>
<summary><b>play or foss?</b></summary>
Same package ID, signature and features, except: play adds Google Cast and the FFmpeg audio decoders; foss has no Google services and no proprietary dependencies.
</details>

<details>
<summary><b>Does it run on Android TV?</b></summary>
Yes. The same APK supports Android TV / Google TV with a Leanback launcher entry and D-pad focus. Behavior can vary by device.
</details>

<details>
<summary><b>Is it really free?</b></summary>
Yes: no purchases, no subscription, no ads, no account.
</details>

---

## Support & community

- 💬 Questions and ideas: [Discussions](https://github.com/klatschanstalt/C0rePlayer/discussions)
- 🐞 Bugs and feature requests: [Issues](https://github.com/klatschanstalt/C0rePlayer/issues) (never post playlist URLs or credentials)
- 🛡️ Security reports: [private advisory](https://github.com/klatschanstalt/C0rePlayer/security/advisories/new)
- More: [SUPPORT.md](SUPPORT.md)

## Support the project

C0rePlayer is free and stays free. If you like it:

- ⭐ star the repository
- 📣 tell friends who would enjoy it
- 🐞 report bugs and share ideas
- 🤝 contribute code, translations or documentation

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the build setup and PR rules, and [docs/architecture.md](docs/architecture.md) for the project structure.

## License

[MIT License](LICENSE).

**FFmpeg notice:** for AC-3/E-AC-3/DTS/MP2 the play variant uses the Media3 FFmpeg audio extension, built separately under the **LGPL**. The build is traceable in the `ffmpeg-extension.yml` workflow. The app contains no DRM circumvention.
