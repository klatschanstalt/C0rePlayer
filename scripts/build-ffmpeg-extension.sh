#!/usr/bin/env bash
# Baut die Media3-FFmpeg-Audio-Erweiterung (AAR) reproduzierbar aus festen Quellen.
# Genutzt von .github/workflows/ffmpeg-extension.yml und für lokale Quellcode-Builds (das Ergebnis
# liegt dann als app-mobile/libs/media3-decoder-ffmpeg-<media3-Version>.aar). Keine Secrets, keine Netzwerkziele außer den
# beiden Quell-Repositories.
#
# Parameter (Umgebungsvariablen):
#   MEDIA3_TAG        (Pflicht) Tag von androidx/media, z. B. 1.11.1; muss zu gradle/libs.versions.toml passen.
#   FFMPEG_COMMIT     (Pflicht) Voller 40-stelliger FFmpeg-Commit (muss in FFMPEG_BRANCH enthalten sein).
#   NDK_PATH          (Pflicht) Pfad zum Android NDK (Media3 testet r26b; r28+ gesondert evaluieren).
#   NDK_LABEL         (optional) Kurzname für BUILD-INFO, z. B. r26b (Standard: Revision aus source.properties).
#   FFMPEG_BRANCH     (optional) Standard: release/6.0
#   ANDROID_ABI       (optional) API-Level der nativen Toolchain, Standard: 21 (<= minSdk 29)
#   ENABLED_DECODERS  (optional) Standard: AC-3/E-AC-3/DTS/TrueHD/MP2 u. a. (typische IPTV-Lücken)
#   HOST_PLATFORM     (optional) Standard: linux-x86_64
#   WORK_DIR          (optional) Arbeitsverzeichnis für die Quellen, Standard: ./ffmpeg-build-work
#   OUT_DIR           (optional) Ausgabeverzeichnis, Standard: ./ffmpeg-build-out
#   MEDIA3_SRC_DIR    (optional) Vorhandener androidx/media-Checkout (z. B. ein lokaler Checkout); dann kein git clone.
#                     Pruefung: HEAD = MEDIA3_COMMIT (falls gesetzt) bzw. Commit des Tags MEDIA3_TAG (falls vorhanden).
#   MEDIA3_COMMIT     (optional) Erwarteter Media3-Commit (40 Zeichen) fuer die Pruefung.
#   FFMPEG_SRC_DIR    (optional) Vorhandener FFmpeg-Checkout (z. B. ein lokaler Checkout); dann kein git clone, HEAD muss
#                     FFMPEG_COMMIT sein (kein checkout, Quelle bleibt unveraendert; wird nach jni/ffmpeg verlinkt).
# Determinismus: SOURCE_DATE_EPOCH = FFmpeg-Commit-Datum, -ffile-prefix-map/-fdebug-prefix-map, ARFLAGS=rcD,
# Gradle ohne Build-/Configuration-Cache.
#
# Ausgabe in OUT_DIR: media3-decoder-ffmpeg-<MEDIA3_TAG>.aar (+ .sha256), BUILD-INFO.txt, NOTICE.txt,
# LICENSE-FFmpeg-LGPL-2.1.txt, LICENSE-Media3-Apache-2.0.txt.
# Lizenz: LGPL-2.1-or-later; --enable-gpl/--enable-nonfree werden hart abgelehnt.
set -euo pipefail

: "${MEDIA3_TAG:?MEDIA3_TAG fehlt}"
: "${FFMPEG_COMMIT:?FFMPEG_COMMIT fehlt}"
: "${NDK_PATH:?NDK_PATH fehlt}"
FFMPEG_BRANCH="${FFMPEG_BRANCH:-release/6.0}"
ANDROID_ABI="${ANDROID_ABI:-21}"
ENABLED_DECODERS="${ENABLED_DECODERS:-ac3 eac3 dca mlp truehd mp2 mp3 aac vorbis opus flac alac pcm_mulaw pcm_alaw}"
HOST_PLATFORM="${HOST_PLATFORM:-linux-x86_64}"
WORK_DIR="$(mkdir -p "${WORK_DIR:-./ffmpeg-build-work}" && cd "${WORK_DIR:-./ffmpeg-build-work}" && pwd)"
OUT_DIR="$(mkdir -p "${OUT_DIR:-./ffmpeg-build-out}" && cd "${OUT_DIR:-./ffmpeg-build-out}" && pwd)"

if ! [[ "$FFMPEG_COMMIT" =~ ^[0-9a-f]{40}$ ]]; then
  echo "FFMPEG_COMMIT muss ein voller 40-stelliger Commit-Hash sein." >&2
  exit 1
fi
test -d "$NDK_PATH" || { echo "NDK_PATH existiert nicht: $NDK_PATH" >&2; exit 1; }

NDK_REVISION="$(grep -oP '^Pkg\.Revision\s*=\s*\K\S+' "$NDK_PATH/source.properties" || echo unbekannt)"
NDK_LABEL="${NDK_LABEL:-$NDK_REVISION}"

if [ -n "${MEDIA3_SRC_DIR:-}" ]; then
  MEDIA_DIR="$(cd "$MEDIA3_SRC_DIR" && pwd)"
  test -d "$MEDIA_DIR/libraries/decoder_ffmpeg" || { echo "MEDIA3_SRC_DIR ist kein androidx/media-Checkout." >&2; exit 1; }
else
  MEDIA_DIR="$WORK_DIR/media"
  if [ ! -d "$MEDIA_DIR/.git" ]; then
    git clone --depth 1 --branch "$MEDIA3_TAG" https://github.com/androidx/media.git "$MEDIA_DIR"
  fi
fi
MEDIA3_COMMIT_ACTUAL="$(git -C "$MEDIA_DIR" rev-parse HEAD)"
EXPECTED_MEDIA3="${MEDIA3_COMMIT:-$(git -C "$MEDIA_DIR" rev-parse -q --verify "refs/tags/${MEDIA3_TAG}^{commit}" || true)}"
if [ -n "$EXPECTED_MEDIA3" ] && [ "$EXPECTED_MEDIA3" != "$MEDIA3_COMMIT_ACTUAL" ]; then
  echo "Media3-Commit stimmt nicht: erwartet $EXPECTED_MEDIA3, ist $MEDIA3_COMMIT_ACTUAL" >&2; exit 1
fi
MEDIA3_COMMIT="$MEDIA3_COMMIT_ACTUAL"

MODULE_PATH="$MEDIA_DIR/libraries/decoder_ffmpeg/src/main"
JNI_DIR="$MODULE_PATH/jni"
if [ -n "${FFMPEG_SRC_DIR:-}" ]; then
  FFMPEG_DIR="$(cd "$FFMPEG_SRC_DIR" && pwd)"
  test "$(git -C "$FFMPEG_DIR" rev-parse HEAD)" = "$FFMPEG_COMMIT" || { echo "FFmpeg-Commit (FFMPEG_SRC_DIR) stimmt nicht" >&2; exit 1; }
  rm -rf "$JNI_DIR/ffmpeg"
  ln -s "$FFMPEG_DIR" "$JNI_DIR/ffmpeg"
else
  if [ ! -d "$JNI_DIR/ffmpeg/.git" ]; then
    git clone --single-branch --branch "$FFMPEG_BRANCH" https://git.ffmpeg.org/ffmpeg.git "$JNI_DIR/ffmpeg"
  fi
  git -C "$JNI_DIR/ffmpeg" checkout --detach "$FFMPEG_COMMIT"
  test "$(git -C "$JNI_DIR/ffmpeg" rev-parse HEAD)" = "$FFMPEG_COMMIT" || { echo "FFmpeg-Commit stimmt nicht" >&2; exit 1; }
fi

# Deterministische Umgebung: Zeitstempel aus dem Commit, Build-Pfade aus Debug-/Makro-Pfaden entfernen.
SOURCE_DATE_EPOCH="$(git -C "$JNI_DIR/ffmpeg" log -1 --format=%ct "$FFMPEG_COMMIT")"
export SOURCE_DATE_EPOCH TZ=UTC LC_ALL=C
REPRO_FLAGS="-ffile-prefix-map=$MEDIA_DIR=/build/media -fdebug-prefix-map=$MEDIA_DIR=/build/media -ffile-prefix-map=$NDK_PATH=/build/ndk -fdebug-prefix-map=$NDK_PATH=/build/ndk -ffile-prefix-map=$(cd "$JNI_DIR/ffmpeg" && pwd -P)=/build/ffmpeg -fdebug-prefix-map=$(cd "$JNI_DIR/ffmpeg" && pwd -P)=/build/ffmpeg"
export CFLAGS="${CFLAGS:-} $REPRO_FLAGS"
export CXXFLAGS="${CXXFLAGS:-} $REPRO_FLAGS"
export LDFLAGS="${LDFLAGS:-} -Wl,--build-id=none"
export ARFLAGS="rcD"

# Lizenz-Schutz: keine GPL-/Nonfree-Optionen im Bauskript.
if grep -E -- '--enable-(gpl|nonfree)' "$JNI_DIR/build_ffmpeg.sh"; then
  echo "build_ffmpeg.sh enthält GPL/Nonfree-Optionen." >&2
  exit 1
fi

cd "$JNI_DIR"
# shellcheck disable=SC2086
./build_ffmpeg.sh "$MODULE_PATH" "$NDK_PATH" "$HOST_PLATFORM" "$ANDROID_ABI" $ENABLED_DECODERS

CONFIGURE_FLAGS="$(grep -m1 -oP '#define FFMPEG_CONFIGURATION "\K[^"]*' "$JNI_DIR/ffmpeg/config.h" || true)"
if grep -E -- '--enable-(gpl|nonfree)' <<<"$CONFIGURE_FLAGS"; then
  echo "configure-Flags enthalten GPL/Nonfree." >&2
  exit 1
fi

# Der JNI-Wrapper wird von AGP per CMake gebaut und liest CFLAGS/LDFLAGS aus der Umgebung nicht. Deshalb die
# Reproduzierbarkeits-Flags in die CMakeLists.txt des (frisch geklonten bzw. Wegwerf-)Checkouts anhaengen
# (CMAKE_*_FLAGS werden erst am Ende des Verzeichnisses ausgewertet, Anhaengen genuegt).
CMAKE_FILE="$JNI_DIR/CMakeLists.txt"
test -f "$CMAKE_FILE" || { echo "CMakeLists.txt nicht gefunden: $CMAKE_FILE" >&2; exit 1; }
if ! grep -q 'c0re-reproducible' "$CMAKE_FILE"; then
  cat >> "$CMAKE_FILE" <<CMAKE_EOF

# c0re-reproducible
set(CMAKE_C_FLAGS "\${CMAKE_C_FLAGS} $REPRO_FLAGS")
set(CMAKE_CXX_FLAGS "\${CMAKE_CXX_FLAGS} $REPRO_FLAGS")
set(CMAKE_SHARED_LINKER_FLAGS "\${CMAKE_SHARED_LINKER_FLAGS} -Wl,--build-id=none")
CMAKE_EOF
fi

cd "$MEDIA_DIR"
./gradlew :lib-decoder-ffmpeg:assembleRelease --no-daemon --no-build-cache --no-configuration-cache
AAR="$(find libraries/decoder_ffmpeg -name '*release*.aar' | head -1)"
test -n "$AAR" || { echo "AAR nicht gefunden." >&2; exit 1; }

AAR_NAME="media3-decoder-ffmpeg-${MEDIA3_TAG}.aar"
cp "$AAR" "$OUT_DIR/$AAR_NAME"
cp "$JNI_DIR/ffmpeg/COPYING.LGPLv2.1" "$OUT_DIR/LICENSE-FFmpeg-LGPL-2.1.txt"
cp "$MEDIA_DIR/LICENSE" "$OUT_DIR/LICENSE-Media3-Apache-2.0.txt"
(cd "$OUT_DIR" && sha256sum "$AAR_NAME" > "$AAR_NAME.sha256")

cat > "$OUT_DIR/BUILD-INFO.txt" <<INFO
Media3-Tag: ${MEDIA3_TAG} (${MEDIA3_COMMIT})
FFmpeg: ${FFMPEG_BRANCH} @ ${FFMPEG_COMMIT}
Decoder: ${ENABLED_DECODERS}
NDK: ${NDK_LABEL} (${NDK_REVISION}), ANDROID_ABI: ${ANDROID_ABI}, Host: ${HOST_PLATFORM}
configure-Flags (letzte gebaute ABI): ${CONFIGURE_FLAGS:-nicht ermittelbar}
build_ffmpeg.sh SHA-256: $(sha256sum "$JNI_DIR/build_ffmpeg.sh" | cut -d' ' -f1)
AAR SHA-256: $(cut -d' ' -f1 "$OUT_DIR/$AAR_NAME.sha256")
INFO

cat > "$OUT_DIR/NOTICE.txt" <<NOTICE
Dieses Archiv enthält FFmpeg (https://ffmpeg.org), lizenziert unter der GNU LGPL, Version 2.1 oder später
(Text: LICENSE-FFmpeg-LGPL-2.1.txt), gebaut ohne --enable-gpl und ohne --enable-nonfree, sowie den
JNI-Wrapper der Android-Media3-Decoder-Erweiterung (Apache License 2.0, LICENSE-Media3-Apache-2.0.txt).

Quellcode: FFmpeg-Commit ${FFMPEG_COMMIT} (${FFMPEG_BRANCH}), Media3-Tag ${MEDIA3_TAG}.
Genaue Bauparameter: BUILD-INFO.txt; Bauskript: scripts/build-ffmpeg-extension.sh im C0rePlayer-Repository.
Die FFmpeg-Bibliotheken sind dynamisch gelinkt (libffmpeg JNI-Bibliothek) und lassen sich mit dem
angegebenen Skript aus dem Quellcode neu bauen und ersetzen.
NOTICE

cat "$OUT_DIR/BUILD-INFO.txt"
