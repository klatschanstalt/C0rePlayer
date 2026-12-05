[Deutsch](README.md) · **English**

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/hero-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/hero-light.svg">
    <img src="docs/brand/hero-dark.svg" width="100%" alt="C0rePlayer logo on a Liquid Glass banner">
  </picture>
</p>

# C0rePlayer

**Your live TV, movies, and series in one place.**

Bring your IPTV playlists and media servers into one app. Search your library, see what's on next in the program guide, and open your favorites with the Android TV remote.

**Free, open source, and ad-free.** For phones, tablets, foldables, and Android TV running Android 10 or later, and as a desktop app for Windows 10 and 11 and Linux (Debian, Ubuntu, Arch, and derivatives). The app requires no account and includes no usage analytics.

**[Download the latest APK](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** · **[Download for Windows](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** · **[Download for Linux](https://github.com/klatschanstalt/C0rePlayer/releases/latest)**  
[See downloads](#download) · [Get started in three steps](#quick-start)

<p align="center">
  <img src="docs/brand/devices.png" width="100%" alt="C0rePlayer on a phone, a TV, and a laptop running the desktop app">
</p>

> [!IMPORTANT]
> **Bring your own content.** The app starts with an empty library. Add playlists and services you have permission to use. C0rePlayer supplies no channels, playlist subscriptions, or streams and does not bypass copy protection.

## What you can do with C0rePlayer

- **Plan your live TV viewing.** See what's on now and what's coming up in the two-dimensional program guide. Set reminders, favorite channels, and catch up on earlier programs when your source supports it.
- **Search across your sources.** Use full-text search to find channels, programs, movies, and series. Browse all sources together or filter the library to a single playlist.
- **Keep several streams in view.** Watch up to four compatible streams at once with Multi-View. For viewing while you do something else, use Picture-in-Picture, the in-app mini player, or background audio, depending on your device.
- **Tune compatibility with your provider.** Pick one or more common user agents per source or as a default, or enter your own. If the server rejects the first one, the app automatically tries the next.
- **Navigate from the couch.** The layout adapts to different screens and supports remote and D-pad controls on Android TV and Google TV. Mobile layouts support touch, portrait and landscape, and split-screen.

## See the app

<p align="center">
  <img src="docs/screenshots/phone-home-dark.png" width="300" alt="Dark phone home screen with Continue Watching, favorites, and the TV guide">
</p>

**Home on a phone.** Open favorites, resume what you were watching, or see what's on TV.

![Tablet TV guide with a timeline and program grid](docs/screenshots/tablet-epg.png)

**TV guide on a tablet.** See channels and showtimes together.

<p align="center">
  <img src="docs/brand/desktop.png" width="100%" alt="Desktop app with the TV guide on a laptop">
</p>

**Desktop app for Windows and Linux.** The same source types as on Android, with live TV and a TV guide (program grid), movies, series, search, favorites, and resume. It also offers Multi-View with up to four streams, an always-on-top mini player, downloads (including HLS movies and series without DRM), recording of unprotected live streams, Google Cast, profiles with a kids PIN, and encrypted backups compatible with the Android app. Video plays through libmpv, using the GPU or a compatibility (software) mode with automatic fallback.

<details>
<summary>See more screens</summary>

<p align="center">
  <img src="docs/screenshots/phone-player.png" width="300" alt="Video player with playback controls on a phone">
</p>

**Player on a phone.** Playback controls and settings are available directly over the video.

![Android TV live TV screen with channel list](docs/screenshots/tv-livetv.png)

**Live TV on Android TV.** Browse categories and switch channels with the remote.

[Light theme](docs/screenshots/phone-home-light.png) · [Movies and series](docs/screenshots/phone-vod.png) · [Search](docs/screenshots/phone-search.png)

</details>

Screenshots come from the app's UI tests and show sample data.

## Sources and formats

- **M3U and M3U8.** Import your own playlists. The app parses large lists incrementally, detects text encoding, and supports `.xz` files.
- **Xtream Codes.** Connect your provider account for live TV, movies, or series.
- **Plex, Jellyfin, and Emby.** Connect your media servers. You can also add compatible Stremio add-ons as sources.
- **XMLTV.** Add a program guide, including compressed `.xz` files. Set a time offset if the schedule needs adjusting.
- **Source management.** Review duplicates in the import report, move sources using QR codes with optional credential sharing, and configure background sync, including a Wi-Fi filter.

## Features in detail

### Live TV and program guide

- Program grid with a current-time marker, reminders, and sports and event collections based on guide data.
- Favorite channels and categories you can rename, reorder, hide, or lock with a PIN.
- Catch-up and timeshift on compatible Xtream, Flussonic, and shift sources, plus local recording of unprotected streams (HLS, DASH with fMP4, MPEG-TS, UDP/RTP; RTSP on Windows and Linux only).

### Movies and series

- Separate movie and series views with details, seasons, and episodes.
- Continue Watching per profile and offline downloads for eligible content.
- Optional Trakt integration for playback history with your own API key.

### Playback

- Media3/ExoPlayer with brightness, volume, and seek gestures, double-tap seeking, and audio track and subtitle selection.
- Playback speed, zoom modes, a sleep timer, and audio sync adjustment from −2 to +2 seconds.
- Automatic reconnection with increasing delays and support for fallback stream URLs.
- Technical stream statistics, embedded subtitles, and optional OpenSubtitles search with your own API key.
- Windows and Linux: home screen, player options (speed, sleep timer, zoom, quality, OpenSubtitles, channel switching) and program reminders as on Android.
- Windows and Linux: audio device, passthrough to an AV receiver, loudness normalization, quality profiles, tone mapping and a track menu with external subtitles.
- Windows and Linux: adaptive playback that tries alternative decoder settings on decoder or output problems, plus optional handoff to external players such as VLC or mpv (only after confirmation).
- System diagnostics under Settings → Playback with a sanitized export; the [compatibility overview](docs/compatibility.md) shows which codecs and containers are tested automatically.
- HDR, Dolby Vision, refresh-rate matching, UDP/RTP multicast (including source-specific, e.g. `udp://source@group:port`), and Google Cast depend on device, source, network permissions, or Google services on the device. Multi-View capacity also depends on available hardware decoders.

### Interface and profiles

- Blue, black, and white Liquid Glass interface with light, dark, and OLED themes and a reduced-motion option.
- English and German interface, adaptive layouts, and touch, D-pad, and keyboard navigation.
- Profiles with separate Continue Watching lists and a kids profile with a PIN to exit.
- Favorites widget, app shortcuts, and deep links for quick access.
- The same design and settings on Android, Windows, and Linux.

### Updates

- Built-in updater for installs from GitHub: the app compares its version with the latest release (automatically at most once a day, can be turned off). Download a new release directly and install it over the existing version. The app verifies the SHA-256 checksum before installing; desktop updates additionally verify the OpenPGP signature of `SHA256SUMS` (`SHA256SUMS.asc`).
- The app is distributed only through GitHub Releases. On Linux, the signed package repository can handle updates.

## Download

Open **[GitHub Releases](https://github.com/klatschanstalt/C0rePlayer/releases/latest)** and choose the file for your system under **Assets**.

### Android

- **`C0rePlayer-android.apk`.** The single Android APK for phones, tablets, and Android TV, with Google Cast and additional FFmpeg software decoding for AC‑3, E‑AC‑3, DTS, and MP2. On devices without Google services it runs without Cast.
- **`C0rePlayer-android-foss.apk`.** Byte-identical transition copy of the same APK: installations of the former foss variant (up to 2.19.x) request this file name when updating. For a new install, use `C0rePlayer-android.apk`.

The APK uses the package ID `com.c0replayer.mobile` and the same signing certificate as all earlier versions. Install a compatible update over the existing app to keep your sources and settings. The built-in updater (Settings → Updates) can do this for you.

### Windows 10 and 11 (x64)

Choose `C0rePlayer-windows-x64.msi` to install (per user, no administrator rights needed) or `C0rePlayer-windows-x64-portable.zip` to unpack and run `C0rePlayer.exe`. The files are not code-signed: if Windows SmartScreen shows “Windows protected your PC”, choose **More info → Run anyway**. Verify the file first as described below.

### Linux (x86_64)

Playback uses libmpv from your distribution (hardware decoding via VA-API/NVDEC):

**Recommended: signed package repository** (updates arrive with your regular system update; apt or pacman verify the signature of every package). Signing key fingerprint: `FF840C31127D19B79FA58540AA680D5E0E4B9FF5`.

<details>
<summary>Set up the repository for Debian, Ubuntu, and derivatives</summary>

```bash
sudo install -d -m 0755 /etc/apt/keyrings
curl -fsSL https://raw.githubusercontent.com/klatschanstalt/C0rePlayer/main/packaging/linux/c0replayer-archive-keyring.gpg | sudo tee /etc/apt/keyrings/c0replayer.gpg > /dev/null
printf 'Types: deb\nURIs: https://github.com/klatschanstalt/C0rePlayer/releases/latest/download\nSuites: ./\nSigned-By: /etc/apt/keyrings/c0replayer.gpg\n' | sudo tee /etc/apt/sources.list.d/c0replayer.sources
sudo apt update && sudo apt install c0replayer
```

</details>

<details>
<summary>Set up the repository for Arch Linux and derivatives</summary>

```bash
curl -fsSLo /tmp/c0replayer.asc https://raw.githubusercontent.com/klatschanstalt/C0rePlayer/main/packaging/linux/c0replayer-archive-keyring.asc
sudo pacman-key --add /tmp/c0replayer.asc
sudo pacman-key --lsign-key FF840C31127D19B79FA58540AA680D5E0E4B9FF5
printf '\n[c0replayer]\nSigLevel = Required DatabaseRequired\nServer = https://github.com/klatschanstalt/C0rePlayer/releases/latest/download\n' | sudo tee -a /etc/pacman.conf
sudo pacman -Syu c0replayer-bin
```

</details>

Alternatively, individual package files:


- **Debian 12+, Ubuntu 22.04+, and derivatives** (for example Linux Mint, Pop!_OS, elementary OS): download `C0rePlayer-linux-amd64.deb` and install it with `sudo apt install ./C0rePlayer-linux-amd64.deb`. apt installs dependencies such as libmpv automatically.
- **Arch Linux and derivatives** (for example Manjaro, EndeavourOS): download `C0rePlayer-linux-x86_64.pkg.tar.zst` and install it with `sudo pacman -U C0rePlayer-linux-x86_64.pkg.tar.zst`. The PKGBUILD is in [`packaging/arch`](packaging/arch).

Then start C0rePlayer from your application menu or with `c0replayer`.

[Project website](https://c0re.pw/)

<details>
<summary>Verify downloads and build provenance</summary>

Download the file you want (APK, MSI, ZIP, DEB, or Arch package) and `SHA256SUMS` from the same release into one folder. Use GNU Coreutils to check the files you downloaded, on Windows for example in Git Bash or with `Get-FileHash` in PowerShell. The second command optionally verifies build provenance with GitHub CLI. Substitute the filename of the file you downloaded.

```bash
sha256sum -c --ignore-missing SHA256SUMS
gh attestation verify C0rePlayer-android.apk \
  --repo klatschanstalt/C0rePlayer
```

[Public signing certificate fingerprint](release/signing-cert.sha256) · [Release workflow](.github/workflows/release.yml)

</details>

## Quick start

1. **Install.** Download the APK you want and open it on your Android device. If Android prompts you, allow installation from the app you used to open the file. On Windows, run the MSI file or unpack the ZIP; on Linux, install the package as described above.
2. **Add a source.** Follow the setup screen or go to **Settings → Sources**. Add a playlist, supported media server, or add-on. You can also connect an XMLTV guide for live TV.
3. **Start watching.** Pick a channel, movie, or episode. Use search to find content from your configured sources.

## Privacy and security

Credentials and API keys are encrypted on the device. You can create and restore encrypted backups; besides sources and settings they contain the parental-control PIN (as a hash), OpenSubtitles and Trakt access, and watch progress. When you load content or use optional integrations such as Trakt and OpenSubtitles, the app connects to the services you configure.

[Privacy policy](https://c0re.pw/privacy/) · [Security policy](SECURITY.md) · [Report a vulnerability privately](https://github.com/klatschanstalt/C0rePlayer/security/advisories/new)

## FAQ

<details>
<summary>Why is my library empty after installing?</summary>

Add your own playlist, media server, or another supported source. An XMLTV guide adds program data for existing channels.

</details>

<details>
<summary>Which APK should I install on Android TV or Google TV?</summary>

The same APK (`C0rePlayer-android.apk`) includes a TV launcher entry and remote navigation. Google Cast requires a compatible device with Google services. Streams with a custom User-Agent or referrer are sent through a local relay in the app (only during the session, local network only); on Windows the firewall may block incoming connections.

</details>

<details>
<summary>Why does Windows show a warning at startup?</summary>

The Windows files are not code-signed. If SmartScreen shows a warning, choose **More info → Run anyway**. Verify the file first with `SHA256SUMS` and the build attestation.

</details>

<details>
<summary>Which Linux distributions are supported?</summary>

Packages are provided for x86_64: a DEB for Debian 12+, Ubuntu 22.04+, and derivatives, and an Arch package for Arch and derivatives. libmpv comes from your distribution.

</details>

<details>
<summary>Why is catch-up, HDR, or another Multi-View stream unavailable?</summary>

Catch-up depends on your source offering an archive. HDR and simultaneous streams depend on device compatibility and decoder capacity.

</details>

<details>
<summary>Do I need a subscription for any features?</summary>

The app is free. Any separate media service or IPTV access is subject to that provider's own terms and pricing.

</details>

## Support and contributions

- **Questions and ideas:** [GitHub Discussions](https://github.com/klatschanstalt/C0rePlayer/discussions)
- **Bugs and feature requests:** [GitHub Issues](https://github.com/klatschanstalt/C0rePlayer/issues). Include the app version, device and Android version or operating system/distribution, and steps to reproduce. Remove credentials and private playlist URLs from text, screenshots, and logs.
- **Code, translations, and documentation:** [Contributing guide](CONTRIBUTING.md) · [Architecture](docs/architecture.md) · [More help](SUPPORT.md)

If you enjoy C0rePlayer, you can star the repository or share it with someone who would use it. [Project on GitHub](https://github.com/klatschanstalt/C0rePlayer)

## License

C0rePlayer uses the [MIT License](LICENSE). The Android app uses a separately built LGPL-licensed Media3 FFmpeg audio extension for additional audio formats. [FFmpeg build workflow](.github/workflows/ffmpeg-extension.yml) The Windows packages contain libmpv as a separate library in our own LGPL build ([build workflow](.github/workflows/libmpv-windows-lgpl.yml)). Third-party components, license texts and the source offer: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) and [licenses/](licenses/); in the apps under "Open-source licenses" (desktop: Settings → About, Android: Settings → Privacy). Each release includes CycloneDX SBOMs (Android play/foss, desktop).
