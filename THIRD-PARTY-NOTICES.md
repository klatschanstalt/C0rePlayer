# Third-party notices

These notices cover components distributed with C0rePlayer. See the software bills of materials in the [release downloads](https://github.com/klatschanstalt/C0rePlayer/releases) for dependency versions and [licenses/](licenses/) for license texts.

## Native components

### libmpv (Windows)

The MSI and portable ZIP include `libmpv-2.dll` (LGPL-2.1-or-later), which C0rePlayer loads at runtime through JNA. You can replace it with an interface-compatible build. FFmpeg (LGPL-2.1-or-later) is statically linked into the DLL. The packages include license notices and component details in `libmpv-licenses/` next to the library.

Other libraries linked into the DLL include libass (ISC), FreeType (FTL), HarfBuzz (MIT), FriBidi and libplacebo (LGPL-2.1-or-later), Little CMS (MIT), dav1d (BSD-2-Clause), libjpeg-turbo (BSD-style/IJG), zlib (Zlib), bzip2, xz/liblzma, uchardet (MPL-1.1), and libiconv (LGPL).

The packages also include runtime DLLs for GCC (GPL-3.0 with the GCC Runtime Library Exception), winpthreads (MIT/BSD), shaderc, SPIRV-Cross, and the Vulkan loader (Apache-2.0).

### libmpv (Linux)

The DEB depends on the distribution's `libmpv2` or `libmpv1` package. The Arch package depends on `mpv`. The distribution provides the corresponding license notices.

### Media3 FFmpeg audio extension (Android)

The APK includes the Media3 FFmpeg audio extension (Apache-2.0) with FFmpeg (LGPL-2.1-or-later) linked into its native JNI library. See the [LGPL 2.1 text](licenses/LGPL-2.1.txt).

### Java runtime (desktop)

The desktop packages include an [Eclipse Temurin](https://adoptium.net/) Java runtime under GPL-2.0 with the Classpath Exception.

## Desktop JVM libraries

| Component | License | Notes |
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
| ZXing core (QR code generation) | Apache-2.0 | https://github.com/zxing/zxing |
| kXML 2 (XmlPull implementation) | BSD-style (to be verified) | http://kxml.sourceforge.net |
| XZ for Java | 0BSD / public domain | https://tukaani.org/xz/java.html |
| javax.inject | Apache-2.0 | |

## Other Android components

The app lists components under **Settings → Privacy → Open-source licenses**. Google Cast uses Google Play services under Google's terms and stays inactive on devices without those services.
