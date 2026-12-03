#!/usr/bin/env bash
# Baut ein .deb aus dem createDistributable-App-Ordner. Aus dem Repo-Root aufrufen.
# Nutzung: scripts/build-deb.sh [--appdir <pfad>] [--out <datei.deb>]
set -euo pipefail

APPDIR="app-desktop/build/compose/binaries/main/app/C0rePlayer"
OUT="app-desktop/build/linux/C0rePlayer-linux-amd64.deb"
while [ $# -gt 0 ]; do
  case "$1" in
    --appdir) APPDIR="${2:?}"; shift 2 ;;
    --out) OUT="${2:?}"; shift 2 ;;
    *) echo "Unbekannter Parameter: $1" >&2; exit 2 ;;
  esac
done

APP_ID="pw.c0re.C0rePlayer"
SRC="packaging/linux"
[ -x "$APPDIR/bin/C0rePlayer" ] || { echo "Launcher fehlt: $APPDIR/bin/C0rePlayer" >&2; exit 1; }

VERSION="$(sed -n 's/.*versionName[[:space:]]*=[[:space:]]*"\([0-9]*\.[0-9]*\.[0-9]*\)".*/\1/p' app-mobile/build.gradle.kts | head -n1)"
[ -n "$VERSION" ] || { echo "versionName nicht gefunden" >&2; exit 1; }
DATE="$(date -u +%Y-%m-%d)"

ROOT="$(mktemp -d)"
trap 'rm -rf "$ROOT"' EXIT
umask 022

install -d -m 0755 "$ROOT/opt" "$ROOT/usr/bin" "$ROOT/usr/share/applications" \
  "$ROOT/usr/share/metainfo" "$ROOT/usr/share/doc/c0replayer" "$ROOT/DEBIAN"

# App-Ordner kopieren; Rechte normalisieren, +x-Bits erhalten
cp -r "$APPDIR" "$ROOT/opt/c0replayer"
find "$ROOT/opt/c0replayer" -type d -exec chmod 0755 {} +
find "$ROOT/opt/c0replayer" -type f ! -perm -u+x -exec chmod 0644 {} +
find "$ROOT/opt/c0replayer" -type f -perm -u+x -exec chmod 0755 {} +
ln -s /opt/c0replayer/bin/C0rePlayer "$ROOT/usr/bin/c0replayer"

install -m 0644 "$SRC/$APP_ID.desktop" "$ROOT/usr/share/applications/$APP_ID.desktop"
sed -e "s/@VERSION@/$VERSION/g" -e "s/@DATE@/$DATE/g" "$SRC/$APP_ID.metainfo.xml" \
  > "$ROOT/usr/share/metainfo/$APP_ID.metainfo.xml"
chmod 0644 "$ROOT/usr/share/metainfo/$APP_ID.metainfo.xml"

for n in 48 64 128 256 512; do
  icon="$SRC/icons/${n}x${n}/$APP_ID.png"
  if [ -f "$icon" ]; then
    install -d -m 0755 "$ROOT/usr/share/icons/hicolor/${n}x${n}/apps"
    install -m 0644 "$icon" "$ROOT/usr/share/icons/hicolor/${n}x${n}/apps/$APP_ID.png"
  else
    echo "Hinweis: Icon fehlt: $icon" >&2
  fi
done

{
  echo "Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/"
  echo "Upstream-Name: C0rePlayer"
  echo "Source: https://github.com/klatschanstalt/C0rePlayer"
  echo
  echo "Files: *"
  echo "Copyright: klatschanstalt and C0rePlayer contributors"
  echo "License: MIT"
  echo
  echo "License: MIT"
  sed -e 's/^$/./' -e 's/^/ /' LICENSE
  echo
  echo "Third-party components keep their own licenses; see THIRD_PARTY_NOTICES in the"
  echo "source repository https://github.com/klatschanstalt/C0rePlayer."
} > "$ROOT/usr/share/doc/c0replayer/copyright"
chmod 0644 "$ROOT/usr/share/doc/c0replayer/copyright"

if [ -f CHANGELOG.md ]; then
  gzip -9n -c CHANGELOG.md > "$ROOT/usr/share/doc/c0replayer/changelog.gz"
  chmod 0644 "$ROOT/usr/share/doc/c0replayer/changelog.gz"
fi

SIZE="$(du -sk --exclude=DEBIAN "$ROOT" | cut -f1)"
cat > "$ROOT/DEBIAN/control" <<CTRL
Package: c0replayer
Version: $VERSION
Architecture: amd64
Maintainer: C0rePlayer Project <noreply@c0re.pw>
Section: video
Priority: optional
Homepage: https://github.com/klatschanstalt/C0rePlayer
Installed-Size: $SIZE
Depends: libmpv2 | libmpv1, libc6 (>= 2.31), libgl1, libfontconfig1, libfreetype6, libx11-6, libxext6, libxrender1, libxtst6, libxi6, libasound2t64 | libasound2, ca-certificates
Recommends: va-driver-all | mesa-va-drivers
Description: IPTV and media player
 C0rePlayer is a free IPTV and media player without ads or tracking.
 Bring your own content: M3U, Xtream, Plex, Jellyfin, Emby and Stremio
 sources, live TV with TV guide, movies and series, multi-view, recording,
 downloads and casting. The application starts empty and ships no channels.
CTRL

cat > "$ROOT/DEBIAN/postinst" <<'S'
#!/bin/sh
set -e
if command -v update-desktop-database >/dev/null 2>&1; then
  update-desktop-database -q /usr/share/applications || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
  gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor || true
fi
exit 0
S
cat > "$ROOT/DEBIAN/postrm" <<'S'
#!/bin/sh
set -e
if command -v update-desktop-database >/dev/null 2>&1; then
  update-desktop-database -q /usr/share/applications || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
  gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor || true
fi
exit 0
S
chmod 0755 "$ROOT/DEBIAN" "$ROOT/DEBIAN/postinst" "$ROOT/DEBIAN/postrm"
chmod 0644 "$ROOT/DEBIAN/control"

mkdir -p "$(dirname "$OUT")"
dpkg-deb --root-owner-group -Zxz --build "$ROOT" "$OUT"
dpkg-deb --info "$OUT"
dpkg-deb --contents "$OUT" | sed -n "1,30p"
echo "Fertig: $OUT"
