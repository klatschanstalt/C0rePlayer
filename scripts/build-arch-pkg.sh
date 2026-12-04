#!/usr/bin/env bash
# Builds the Arch package (c0replayer-bin) from the Linux app image.
# Usage (repo root): scripts/build-arch-pkg.sh [--appdir <path to C0rePlayer app folder>]
# Prerequisite: ./gradlew :app-desktop:createDistributable (Linux).
#
# Output: app-desktop/build/arch/c0replayer-bin-<ver>-1-x86_64.pkg.tar.zst
#         app-desktop/build/linux/C0rePlayer-linux-x86_64.pkg.tar.zst
#
# makepkg refuses to run as root. In CI (container archlinux:base-devel):
#   pacman -Syu --noconfirm base-devel git
#   useradd -m builder
#   chown -R builder:builder "$PWD"
#   su builder -c "cd $PWD && scripts/build-arch-pkg.sh"
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

APPDIR="app-desktop/build/compose/binaries/main/app/C0rePlayer"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --appdir) APPDIR="${2:?--appdir needs a path}"; shift 2 ;;
    *) echo "Unknown argument: $1" >&2; exit 2 ;;
  esac
done

[[ -x "$APPDIR/bin/C0rePlayer" ]] || { echo "App image not found: $APPDIR (run :app-desktop:createDistributable)" >&2; exit 1; }

VER="$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app-mobile/build.gradle.kts | head -n1)"
[[ -n "$VER" ]] || { echo "versionName not found" >&2; exit 1; }
PKGVER="${VER//-/_}"

WORK="$ROOT/app-desktop/build/arch"
OUT="$ROOT/app-desktop/build/linux"
rm -rf "$WORK"
mkdir -p "$WORK" "$OUT"

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
TOP="$STAGE/c0replayer-$PKGVER"
mkdir -p "$TOP/app" "$TOP/packaging"
cp -a "$APPDIR" "$TOP/app/C0rePlayer"
cp -a packaging/linux "$TOP/packaging/linux"
cp LICENSE "$TOP/LICENSE"
cp THIRD-PARTY-NOTICES.md "$TOP/THIRD-PARTY-NOTICES.md"
cp -r licenses "$TOP/licenses"

TARBALL="c0replayer-$PKGVER-linux-x86_64.tar.gz"
tar -C "$STAGE" -czf "$WORK/$TARBALL" "c0replayer-$PKGVER"
SUM="$(sha256sum "$WORK/$TARBALL" | cut -d' ' -f1)"

cp packaging/arch/PKGBUILD "$WORK/PKGBUILD"
sed -i -e "s/^pkgver=.*/pkgver=$PKGVER/" -e "s/^sha256sums=.*/sha256sums=('$SUM')/" "$WORK/PKGBUILD"

if ! command -v makepkg >/dev/null 2>&1; then
  echo "makepkg not available; PKGBUILD and tarball prepared in $WORK" >&2
  exit 0
fi
if [[ "$(id -u)" -eq 0 ]]; then
  echo "Running as root: makepkg refused. Run as unprivileged user (see header); PKGBUILD prepared in $WORK" >&2
  exit 0
fi

( cd "$WORK" && makepkg -f --noconfirm --nodeps )

PKG="$WORK/c0replayer-bin-$PKGVER-1-x86_64.pkg.tar.zst"
[[ -f "$PKG" ]] || { echo "Package not found: $PKG" >&2; exit 1; }
cp "$PKG" "$OUT/C0rePlayer-linux-x86_64.pkg.tar.zst"
echo "Built: $PKG"
