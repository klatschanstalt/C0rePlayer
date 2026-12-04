# Third-party notices

C0rePlayer is licensed under the [MIT License](LICENSE). This file lists third-party components that are
distributed with the **desktop packages** (Windows MSI/ZIP, Linux deb/Arch) and points to the Android notices.
It is informational and not legal advice. Exact versions are pinned in `gradle/libs.versions.toml`; the
resolved versions of every release are listed in the CycloneDX SBOM files attached to the release
(`SHA256SUMS` covers them). License texts: [`licenses/`](licenses/) (some entries are still references with
SPDX identifier and official URL, see `licenses/README.txt`).

## Native components

### libmpv / mpv (Windows package)
- Component: `libmpv-2.dll`, the mpv player library (https://mpv.io), loaded at runtime as a separate shared
  library through JNA. It is not linked into the Java code at build time.
- Origin: build `20261111` (mpv commit `bcde6b93cc`) of mpv-winbuild-cmake
  (https://github.com/shinchiro/mpv-winbuild-cmake), archive `mpv-dev-x86_64-20261111-git-bcde6b93cc.7z`;
  an unmodified copy is kept in the release `libmpv-windows-20261111-bcde6b93cc` of this repository.
  The archive SHA-256 is pinned in `scripts/fetch-libmpv-windows.sh`.
- License: this build includes GPL components. The DLL is therefore distributed under the GNU General Public
  License, version 2 or later (GPL-2.0-or-later; version 3 where individual components require it). mpv itself is
  GPL-2.0-or-later (LGPL-2.1-or-later when built with `-Dgpl=false`). Texts: `licenses/GPL-2.0-or-later.txt`,
  `licenses/GPL-3.0.txt`.
- The bundled build also contains FFmpeg, libass, and further libraries. Their licenses and versions are
  defined by the upstream build recipes (see the source offer below); the complete list is **to be verified**
  against the build recipes of the pinned build.

### libmpv (Linux packages)
- Not bundled. The deb package depends on the distribution package `libmpv2` (or `libmpv1`), the Arch package
  on `mpv`. License, source code and notices come from the distribution package. Whether the distribution
  library is built as GPL or LGPL depends on the distribution.

### FFmpeg
- Contained in libmpv (see above); no separate copy in the desktop packages.
- Android (play variant): a separately built Media3 FFmpeg audio-decoder extension, LGPL-2.1-or-later, built
  without `--enable-gpl` and `--enable-nonfree` (`.github/workflows/ffmpeg-extension.yml`,
  `scripts/build-ffmpeg-extension.sh`). Build info, LGPL text and a NOTICE are published with the pre-release
  that hosts the AAR. Text: `licenses/LGPL-2.1.txt`.

### Java runtime
- The packages bundle a Java runtime created with jpackage from the JDK used for the build (Eclipse Temurin /
  OpenJDK): GPL-2.0 with Classpath Exception (https://adoptium.net). Exact version: see the release SBOM
  (**to be verified**: the JDK is not yet listed as a component there).

## JVM libraries used by the desktop app
Derived from `app-desktop/build.gradle.kts` and the `core/*-jvm` modules. Licenses as published by the projects;
the CI license check (`scripts/check-licenses.py`) covers the Android runtime classpath, not the desktop one.

| Component (catalog entry) | License | Notes |
|---|---|---|
| Kotlin standard library, kotlinx.coroutines (core, swing), kotlinx.serialization | Apache-2.0 | https://kotlinlang.org |
| Compose Multiplatform (ui, foundation, material3, material-icons-extended), Skiko/Skia | Apache-2.0 (Skia: BSD-3-Clause) | JetBrains |
| AndroidX Room runtime and paging, Paging common, DataStore core, SQLite bundled | Apache-2.0 | bundled SQLite: public domain |
| SQLite | Public domain | https://sqlite.org/copyright.html |
| OkHttp, Okio, Retrofit (incl. kotlinx.serialization converter) | Apache-2.0 | Square |
| Coil (compose, network-okhttp) | Apache-2.0 | https://coil-kt.github.io/coil/ |
| Haze (haze, haze-blur) | Apache-2.0 | https://github.com/chrisbanes/haze |
| JNA, JNA platform | Apache-2.0 OR LGPL-2.1-or-later (dual) | https://github.com/java-native-access/jna; used under Apache-2.0 |
| JmDNS | Apache-2.0 | https://github.com/jmdns/jmdns |
| kXML 2 (XmlPull implementation) | BSD-style (to be verified) | http://kxml.sourceforge.net |
| XZ for Java | 0BSD / public domain | https://tukaani.org/xz/java.html |
| javax.inject | Apache-2.0 | |

Transitive dependencies are not listed individually here; see the SBOM of the release.

## Android app
The Android app lists its open-source components in Settings → About → Open-source licenses (maintained
file `feature/settings/src/main/assets/open-source-licenses.txt`). The foss variant contains no Google Play
services; the play variant additionally contains Google Cast (Play services) and the FFmpeg audio extension.

## Written source offer (GPL components)
For the GPL-licensed libmpv build distributed in the Windows packages, the corresponding source code is available:

1. Upstream sources: mpv (https://github.com/mpv-player/mpv), FFmpeg (https://ffmpeg.org) and the other
   libraries of the build, in the versions defined by the build recipes
   (https://github.com/shinchiro/mpv-winbuild-cmake, build `20261111`).
2. The build scripts and configuration of that build are the repository above at the tag of the build.
3. On request we provide these materials on a data carrier or by download. The offer is valid for three years
   after the respective release and for as long as we distribute the binary. Contact: open an issue at
   https://github.com/klatschanstalt/C0rePlayer/issues.

This offer is made in good faith to fulfil the source-code obligations of the GPL and does not claim to be a
legal assessment.
