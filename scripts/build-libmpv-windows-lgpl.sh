#!/usr/bin/env bash
# Baut libmpv-2.dll (Windows x86_64) als reinen LGPL-Build aus festen Quellen (FFmpeg ohne --enable-gpl/--enable-nonfree,
# mpv mit -Dgpl=false). Wird im MSYS2-Shell (UCRT64) von .github/workflows/libmpv-windows-lgpl.yml aufgerufen.
#
# Parameter (Umgebungsvariablen):
#   MPV_REF           (Pflicht) fester mpv-Release-Tag, z. B. v0.42.0
#   FFMPEG_REF        (Pflicht) fester FFmpeg-Release-Tag, z. B. n9.0.3
#   WORK_DIR          (optional) Arbeitsverzeichnis, Standard: <Repo>/libmpv-build-work
#   OUT_DIR           (optional) Ausgabe, Standard: <Repo>/out
#   JOBS              (optional) Parallelität, Standard: nproc
#   MPV_MESON_OPTS    (optional) zusätzliche/übersteuernde Meson-Optionen (an die Standardliste angehängt)
#   SKIP_PACMAN       (optional) 1 = Paketinstallation überspringen (Pakete müssen dann bereits vorhanden sein)
#
# Ausgabe in OUT_DIR: libmpv-windows-lgpl-<mpv>-<ffmpeg>.zip (libmpv-2.dll + Laufzeit-DLLs + BUILDINFO.txt + licenses/),
# BUILDINFO.txt, SHA256SUMS. Idempotent: Quell-Checkouts werden wiederverwendet, Build-/Staging-Verzeichnisse neu angelegt.
# Hinweis: MSYS2 ist ein Rolling-Release; die exakten Paketversionen stehen deshalb in BUILDINFO.txt. Bit-genau
# reproduzierbar ist der Build nicht, die Unveränderlichkeit stellt der Pre-Release-Tag sicher.
set -euo pipefail

: "${MPV_REF:?MPV_REF fehlt}"
: "${FFMPEG_REF:?FFMPEG_REF fehlt}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK_DIR="$(mkdir -p "${WORK_DIR:-$ROOT/libmpv-build-work}" && cd "${WORK_DIR:-$ROOT/libmpv-build-work}" && pwd)"
OUT_DIR="$(mkdir -p "${OUT_DIR:-$ROOT/out}" && cd "${OUT_DIR:-$ROOT/out}" && pwd)"
JOBS="${JOBS:-$(nproc)}"
[[ "$MPV_REF" =~ ^v[0-9][0-9A-Za-z._-]*$ ]] || { echo "Ungültiger MPV_REF (erwartet Release-Tag wie v0.42.0)" >&2; exit 1; }
[[ "$FFMPEG_REF" =~ ^n[0-9][0-9A-Za-z._-]*$ ]] || { echo "Ungültiger FFMPEG_REF (erwartet Release-Tag wie n9.0.3)" >&2; exit 1; }

# MSYSTEM UCRT64: Windows 10+ bringt die UCRT mit, es entfällt die veraltete msvcrt.dll. Das Skript muss im UCRT64-Shell laufen.
[ "${MSYSTEM:-}" = "UCRT64" ] || { echo "Dieses Skript muss in der MSYS2-UCRT64-Shell laufen (MSYSTEM=UCRT64)." >&2; exit 1; }
P="mingw-w64-ucrt-x86_64"
NAME="libmpv-windows-lgpl-${MPV_REF}-${FFMPEG_REF}"

# Direkte Abhängigkeiten (nur permissive/LGPL-Lizenzen). Bewusst NICHT enthalten: x264, x265, rubberband, libdvdnav,
# libdvdread, libcdio, libbluray, libarchive (GPL bzw. nicht benötigt).
DEPS="libass freetype harfbuzz fribidi libplacebo lcms2 dav1d libjpeg-turbo zlib shaderc spirv-cross vulkan-headers vulkan-loader uchardet libiconv bzip2 xz"
TOOLS="toolchain meson ninja pkgconf nasm python ntldd"

if [ "${SKIP_PACMAN:-0}" != "1" ]; then
  pacman -S --noconfirm --needed git zip unzip diffutils make patch pacman-contrib
  # shellcheck disable=SC2086
  pacman -S --noconfirm --needed $(for t in $TOOLS $DEPS; do echo "$P-$t"; done)
fi

# Lizenz-Schutz: Paket-Abhängigkeitsschluss darf keine GPL-Bibliotheken enthalten.
DENY='x264|x265|rubberband|libdvdnav|libdvdread|libcdio|libbluray|vid\.stab|frei0r|avisynth|libarchive|libmfx|libvpl'
CLOSURE=""
for d in $DEPS; do CLOSURE="$CLOSURE $(pactree -u "$P-$d")"; done
CLOSURE="$(tr ' ' '\n' <<<"$CLOSURE" | sed '/^$/d' | sort -u)"
if grep -E "^${P}-(${DENY})" <<<"$CLOSURE"; then
  echo "Abhängigkeitsschluss enthält verbotene (GPL) Pakete." >&2; exit 1
fi

# Quellen (feste Tags, Commit wird protokolliert und gegen den Tag geprüft).
fetch() { # <url> <tag> <dir>
  if [ ! -d "$3/.git" ]; then git clone --depth 1 --branch "$2" "$1" "$3"; fi
  [ "$(git -C "$3" describe --tags --exact-match 2>/dev/null || echo "$2")" = "$2" ] || { echo "Checkout $3 ist nicht $2" >&2; exit 1; }
}
fetch https://git.ffmpeg.org/ffmpeg.git "$FFMPEG_REF" "$WORK_DIR/ffmpeg"
fetch https://github.com/mpv-player/mpv.git "$MPV_REF" "$WORK_DIR/mpv"
FFMPEG_COMMIT="$(git -C "$WORK_DIR/ffmpeg" rev-parse HEAD)"
MPV_COMMIT="$(git -C "$WORK_DIR/mpv" rev-parse HEAD)"

SOURCE_DATE_EPOCH="$(git -C "$WORK_DIR/mpv" log -1 --format=%ct)"
export SOURCE_DATE_EPOCH TZ=UTC LC_ALL=C
REPRO="-ffile-prefix-map=$WORK_DIR=/build -fdebug-prefix-map=$WORK_DIR=/build"
export CFLAGS="-O2 $REPRO" CXXFLAGS="-O2 $REPRO"
PREFIX="$WORK_DIR/prefix"
rm -rf "${PREFIX:?}" "${WORK_DIR:?}/mpv-build" "${WORK_DIR:?}/stage" "${WORK_DIR:?}/smoke"
mkdir -p "$PREFIX"
export PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig:/ucrt64/lib/pkgconfig"

# --- FFmpeg (LGPL) ---------------------------------------------------------------------------------------------
# --disable-shared/--enable-static: FFmpeg wird statisch in libmpv-2.dll gelinkt, damit möglichst EINE DLL entsteht
# (kein Dutzend av*.dll mit gesondertem Versionsabgleich). Statische Fremdbibliotheken kommen über pkg-config --static
# aus den MSYS2-.a-Archiven; was MSYS2 nur als DLL liefert, wird per ntldd erkannt und mitgeliefert.
# --disable-autodetect: nur ausdrücklich genannte Bibliotheken (Lizenzhygiene, kein stilles GPL-Feature).
# Decoder/Demuxer/Protokolle: Standardumfang (nichts abgeschaltet).
FFMPEG_CONFIGURE=(
  --prefix="$PREFIX" --arch=x86_64 --target-os=mingw32
  --disable-autodetect --disable-programs --disable-doc --disable-debug
  --enable-static --disable-shared
  --enable-libdav1d --enable-d3d11va --enable-dxva2 --enable-schannel
  --enable-zlib --enable-bzlib --enable-lzma --enable-iconv
  --pkg-config-flags=--static
  "--extra-cflags=$REPRO" "--extra-ldflags=-Wl,--build-id=none"
)
cd "$WORK_DIR/ffmpeg"
make distclean >/dev/null 2>&1 || true
./configure "${FFMPEG_CONFIGURE[@]}" 2>&1 | tee "$WORK_DIR/ffmpeg-configure.log"
if ! grep -q '^License: LGPL version 2.1 or later' "$WORK_DIR/ffmpeg-configure.log"; then
  echo "FFmpeg-Lizenzzeile ist nicht 'LGPL version 2.1 or later' – Abbruch." >&2; exit 1
fi
if grep -E '^(CONFIG_GPL|CONFIG_NONFREE|CONFIG_VERSION3)=yes' ffbuild/config.mak; then
  echo "FFmpeg-Konfiguration aktiviert GPL/Nonfree/Version3 – Abbruch." >&2; exit 1
fi
make -j"$JOBS" ARFLAGS=rcD
make install
FFMPEG_CONFIG_LINE="$(grep -m1 -oP '#define FFMPEG_CONFIGURATION "\K[^"]*' config.h || true)"

# --- mpv (libmpv, LGPL) ------------------------------------------------------------------------------------------
# Optionen, die GPL-Code erzwingen oder nicht benötigt werden, sind aus. Standardliste ist anpassbar über MPV_MESON_OPTS.
MESON_OPTS=(
  -Dlibmpv=true -Dgpl=false -Dcplayer=false -Dtests=false -Dbuild-date=false
  -Dlua=disabled -Djavascript=disabled -Dvapoursynth=disabled -Dlibarchive=disabled -Dlibbluray=disabled
  -Ddvdnav=disabled -Dcdda=disabled -Drubberband=disabled -Dzimg=disabled -Dmanpage-build=disabled
  -Dlcms2=enabled -Dd3d11=enabled -Dvulkan=enabled -Duchardet=enabled -Diconv=enabled
)
# shellcheck disable=SC2206
MESON_OPTS+=(${MPV_MESON_OPTS:-})
cd "$WORK_DIR/mpv"
meson setup "$WORK_DIR/mpv-build" --buildtype=release --default-library=shared --prefer-static --wrap-mode=nodownload \
  -Dc_args="$REPRO" -Dc_link_args="-Wl,--build-id=none" "${MESON_OPTS[@]}" 2>&1 | tee "$WORK_DIR/meson-setup.log"
GPL_VALUE="$(meson configure "$WORK_DIR/mpv-build" | awk '$1=="gpl"{print $2; exit}')"
[ "$GPL_VALUE" = "false" ] || { echo "Meson-Option gpl ist '$GPL_VALUE' statt false – Abbruch." >&2; exit 1; }
if grep -Ei 'gpl[^a-z]*:[[:space:]]*(yes|true)|GPL-only|requires.*gpl' "$WORK_DIR/meson-setup.log"; then
  echo "Meson meldet ein aktiviertes GPL-Feature – Abbruch." >&2; exit 1
fi
meson compile -C "$WORK_DIR/mpv-build" -j "$JOBS"
DLL="$(find "$WORK_DIR/mpv-build" -maxdepth 1 -name 'libmpv-2.dll' | head -1)"
[ -n "$DLL" ] || { echo "libmpv-2.dll nicht gefunden." >&2; exit 1; }
strip --strip-unneeded "$DLL"

# --- Laufzeit-Abhängigkeiten ermitteln und Staging ----------------------------------------------------------------
STAGE="$WORK_DIR/stage"
mkdir -p "$STAGE/licenses"
cp "$DLL" "$STAGE/libmpv-2.dll"
# Breitensuche über DIREKTE Abhängigkeiten (ntldd ohne -R): Rekursion nur in mitgelieferte (MSYS2-)DLLs, nicht in
# Windows-Systembibliotheken. API-Set-Namen (api-ms-*, ext-ms-*) sind virtuell und werden vom System aufgelöst.
EXTRA_DLLS=""
QUEUE=("$STAGE/libmpv-2.dll")
declare -A SEEN=([libmpv-2.dll]=1)
while [ "${#QUEUE[@]}" -gt 0 ]; do
  current="${QUEUE[0]}"; QUEUE=("${QUEUE[@]:1}")
  echo "== Abhängigkeiten von $(basename "$current")"
  while IFS= read -r line; do
    echo "$line"
    name="$(awk '{print $1}' <<<"$line")"
    lname="${name,,}"
    case "$lname" in ""|api-ms-*|ext-ms-*) continue ;; esac
    [ -n "${SEEN[$lname]:-}" ] && continue
    SEEN[$lname]=1
    if grep -q 'not found' <<<"$line"; then
      # Fehlt eine System-DLL im Runner, ist das unkritisch, wenn sie unter Windows immer vorhanden ist; eine fehlende
      # Nicht-System-DLL dagegen bricht ab.
      echo "Nicht auflösbare Abhängigkeit von $(basename "$current"): $line" >&2; exit 1
    fi
    path="$(sed -E 's/^[^=]*=>[[:space:]]*(.*)[[:space:]]\(0x[0-9a-fA-F]+\)[[:space:]]*$/\1/' <<<"$line")"
    upath="$(cygpath -u "$path" 2>/dev/null || echo "$path")"
    # System-DLLs (Windows) werden weder mitgeliefert noch weiter verfolgt.
    if grep -qiE '/windows/' <<<"$upath"; then continue; fi
    cp -f "$upath" "$STAGE/$name"
    EXTRA_DLLS="$EXTRA_DLLS $name"
    QUEUE+=("$STAGE/$name")
  done < <(ntldd "$current" | grep '=>')
done
if grep -qiE '^(libx26[45]|librubberband|libdvd|libcdio)' <<<"$(tr ' ' '\n' <<<"$EXTRA_DLLS")"; then
  echo "Mitgelieferte DLLs enthalten GPL-Bibliotheken – Abbruch." >&2; exit 1
fi

# --- Lizenztexte ------------------------------------------------------------------------------------------------
cp "$WORK_DIR/ffmpeg/COPYING.LGPLv2.1" "$STAGE/licenses/FFmpeg-COPYING.LGPLv2.1.txt"
cp "$WORK_DIR/ffmpeg/LICENSE.md" "$STAGE/licenses/FFmpeg-LICENSE.md"
cp "$WORK_DIR/mpv/LICENSE.LGPL" "$STAGE/licenses/mpv-LICENSE.LGPL.txt"
DEP_TABLE=""
while IFS= read -r pkg; do
  short="${pkg#"$P"-}"
  ver="$(pacman -Q "$pkg" | awk '{print $2}')"
  lic="$(pacman -Qi "$pkg" | awk -F' *: *' '/^Licenses/{print $2; exit}')"
  DEP_TABLE="$DEP_TABLE
$pkg $ver | $lic"
  if [ -d "/ucrt64/share/licenses/$short" ]; then
    mkdir -p "$STAGE/licenses/deps/$short"
    cp -r "/ucrt64/share/licenses/$short/." "$STAGE/licenses/deps/$short/"
  fi
done <<<"$CLOSURE"
GPLISH="$(grep -E '(^|[^L])GPL' <<<"$DEP_TABLE" | grep -vE 'LGPL|FTL|GCC-exception|Classpath|OR' || true)"
[ -z "$GPLISH" ] || echo "::warning::Reine GPL-Lizenzangabe bei Abhängigkeiten, bitte prüfen:$GPLISH"

# --- Smoke-Test (gegen die ausgelieferte DLL-Menge, nur mit Windows-Systempfad im PATH) ---------------------------
SMOKE="$WORK_DIR/smoke"
mkdir -p "$SMOKE"
cat > "$WORK_DIR/smoke.c" <<'CEOF'
#include <stdio.h>
#include <string.h>
#include <mpv/client.h>
int main(void) {
  mpv_handle *h = mpv_create();
  if (!h) { fprintf(stderr, "mpv_create fehlgeschlagen\n"); return 2; }
  mpv_set_option_string(h, "vo", "null");
  mpv_set_option_string(h, "ao", "null");
  mpv_set_option_string(h, "terminal", "no");
  if (mpv_initialize(h) < 0) { fprintf(stderr, "mpv_initialize fehlgeschlagen\n"); return 3; }
  char *ff = mpv_get_property_string(h, "ffmpeg-version");
  if (!ff || !*ff) { fprintf(stderr, "ffmpeg-version leer\n"); return 4; }
  printf("ffmpeg-version: %s\n", ff);
  mpv_free(ff);
  const char *cmd[] = {"loadfile", "av://lavfi:testsrc=duration=1", NULL};
  if (mpv_command(h, cmd) < 0) { fprintf(stderr, "loadfile fehlgeschlagen\n"); return 5; }
  for (int i = 0; i < 60; i++) {
    mpv_event *ev = mpv_wait_event(h, 1.0);
    if (ev->event_id == MPV_EVENT_END_FILE) {
      mpv_event_end_file *ef = ev->data;
      printf("END_FILE reason=%d error=%d\n", ef->reason, ef->error);
      int ok = (ef->reason == MPV_END_FILE_REASON_EOF && ef->error == 0);
      mpv_terminate_destroy(h);
      return ok ? 0 : 6;
    }
  }
  fprintf(stderr, "Timeout ohne END_FILE\n");
  return 7;
}
CEOF
(cd "$STAGE" && zip -qr "$WORK_DIR/smoke-stage.zip" .)
unzip -q "$WORK_DIR/smoke-stage.zip" -d "$SMOKE"
gcc -O1 "$WORK_DIR/smoke.c" -I"$WORK_DIR/mpv/include" "$SMOKE/libmpv-2.dll" -o "$SMOKE/smoke.exe"
SYSROOT_U="$(cygpath -u "${SYSTEMROOT:-C:\\Windows}")"
(cd "$SMOKE" && PATH="$SMOKE:$SYSROOT_U/System32:$SYSROOT_U" ./smoke.exe) | tee "$WORK_DIR/smoke.log"
FFMPEG_VERSION_RUNTIME="$(sed -n 's/^ffmpeg-version: //p' "$WORK_DIR/smoke.log")"

# --- BUILDINFO, ZIP, Prüfsummen -----------------------------------------------------------------------------------------
{
  echo "C0rePlayer libmpv (LGPL-Build, Windows x86_64, MSYS2 UCRT64)"
  echo "Workflow-Commit: ${GITHUB_SHA:-unbekannt}"
  echo "mpv: ${MPV_REF} (${MPV_COMMIT})"
  echo "FFmpeg: ${FFMPEG_REF} (${FFMPEG_COMMIT}), Laufzeit-Version: ${FFMPEG_VERSION_RUNTIME}"
  echo "Compiler: $(gcc --version | head -1)"
  echo "Meson: $(meson --version), Ninja: $(ninja --version)"
  echo "FFmpeg-configure-Zeile: ${FFMPEG_CONFIG_LINE}"
  echo "FFmpeg-Lizenz: $(grep -m1 '^License:' "$WORK_DIR/ffmpeg-configure.log")"
  echo "mpv-Meson-Optionen: ${MESON_OPTS[*]}"
  echo "mpv gpl-Option: ${GPL_VALUE}"
  echo "Mitgelieferte Laufzeit-DLLs außer libmpv-2.dll:${EXTRA_DLLS:- keine}"
  echo
  echo "Abhängigkeiten (MSYS2-Pakete, Version | Lizenz laut Paketdatenbank):${DEP_TABLE}"
  echo
  echo "Hinweis: MSYS2 ist Rolling-Release; Quellpakete siehe https://github.com/msys2/MINGW-packages (Versionen oben)."
  echo "Quellangebot: FFmpeg/mpv-Quellen über die oben genannten Tags/Commits; Bauskript scripts/build-libmpv-windows-lgpl.sh."
  echo "libmpv-2.dll SHA-256: $(sha256sum "$STAGE/libmpv-2.dll" | cut -d' ' -f1)"
} > "$STAGE/BUILDINFO.txt"
cp "$STAGE/BUILDINFO.txt" "$OUT_DIR/BUILDINFO.txt"
rm -f "${OUT_DIR:?}/${NAME:?}.zip"
(cd "$STAGE" && zip -qr -X "$OUT_DIR/$NAME.zip" .)
(cd "$OUT_DIR" && sha256sum "$NAME.zip" BUILDINFO.txt > SHA256SUMS)
cat "$OUT_DIR/BUILDINFO.txt"
cat "$OUT_DIR/SHA256SUMS"
