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
- Origin: own LGPL build from fixed sources – mpv `v0.42.0` built with `-Dgpl=false`, FFmpeg `n9.0.3` configured
  without `--enable-gpl`/`--enable-nonfree` and linked statically – produced by
  `.github/workflows/libmpv-windows-lgpl.yml` (`scripts/build-libmpv-windows-lgpl.sh`) and published unchanged in the
  pre-release `libmpv-windows-lgpl-v0.42.0-n9.0.3-fbb58fd` of this repository. The archive SHA-256 is pinned in
  `scripts/fetch-libmpv-windows.sh`, the DLL SHA-256 in `packaging/windows/libmpv.sha256`.
- License: LGPL-2.1-or-later (mpv with `-Dgpl=false`, FFmpeg "LGPL version 2.1 or later"). Text:
  `licenses/LGPL-2.1.txt`. The build configuration, the exact source commits and the license of every bundled
  library are listed in `BUILDINFO.txt`, shipped together with the libraries' license files in
  `libmpv-licenses/` next to the DLL.
- Statically included libraries (permissive or LGPL only): libass (ISC), FreeType (FTL), HarfBuzz (MIT),
  FriBidi (LGPL-2.1-or-later), libplacebo (LGPL-2.1-or-later), Little CMS (MIT), dav1d (BSD-2-Clause),
  libjpeg-turbo (BSD-style/IJG), zlib (Zlib), bzip2, xz/liblzma, uchardet (MPL-1.1), libiconv (LGPL).
- Runtime DLLs shipped next to `libmpv-2.dll`: `libgcc_s_seh-1.dll` and `libstdc++-6.dll` (GCC runtime,
  GPL-3.0 with the GCC Runtime Library Exception), `libwinpthread-1.dll` (MIT/BSD), `libshaderc_shared.dll`
  and `libspirv-cross-c-shared.dll` (Apache-2.0), `vulkan-1.dll` (Vulkan loader, Apache-2.0).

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
| ZXing core (QR-Code-Erzeugung) | Apache-2.0 | https://github.com/zxing/zxing |
| kXML 2 (XmlPull implementation) | BSD-style (to be verified) | http://kxml.sourceforge.net |
| XZ for Java | 0BSD / public domain | https://tukaani.org/xz/java.html |
| javax.inject | Apache-2.0 | |

Transitive dependencies are not listed individually here; see the SBOM of the release.

## Android app
The Android app lists its open-source components in Settings → About → Open-source licenses (maintained
file `feature/settings/src/main/assets/open-source-licenses.txt`). The foss variant contains no Google Play
services; the play variant additionally contains Google Cast (Play services) and the FFmpeg audio extension.

## Source code for the LGPL libraries
For the LGPL-licensed libmpv build distributed in the Windows packages, the corresponding source code is available:

1. Sources: mpv (https://github.com/mpv-player/mpv, tag `v0.42.0`) and FFmpeg (https://git.ffmpeg.org/ffmpeg.git,
   tag `n9.0.3`); the exact commits and the versions of all other bundled libraries (MSYS2 UCRT64 packages) are
   listed in `BUILDINFO.txt`.
2. The complete build script and configuration are part of this repository
   (`scripts/build-libmpv-windows-lgpl.sh`, `.github/workflows/libmpv-windows-lgpl.yml`).
3. You may replace `libmpv-2.dll` with your own modified build of the same API; the application loads it at runtime.
4. On request we provide these materials on a data carrier or by download. The offer is valid for three years
   after the respective release and for as long as we distribute the binary. Contact: open an issue at
   https://github.com/klatschanstalt/C0rePlayer/issues.

This offer is made in good faith to fulfil the source-code obligations of the LGPL and does not claim to be a
legal assessment.
