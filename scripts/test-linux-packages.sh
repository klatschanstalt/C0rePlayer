#!/usr/bin/env bash
# Installiert die Linux-Pakete in frischen Containern der unterstützten Distributionen über deren Paketmanager
# (zieht libmpv und alle Abhängigkeiten) und führt den Selbsttest der installierten App aus.
# Für CI (GitHub Actions, Docker vorhanden). Berichte: app-desktop/build/linux/selftest-<distro>.txt
set -euo pipefail
cd "$(dirname "$0")/.."
DEB=app-desktop/build/linux/C0rePlayer-linux-amd64.deb
PKG=app-desktop/build/linux/C0rePlayer-linux-x86_64.pkg.tar.zst
fail=0

run_deb() {
  local image="$1" tag="$2"
  echo "::group::$image"
  if docker run --rm -v "$PWD:/w" -w /w -e DEBIAN_FRONTEND=noninteractive "$image" bash -euo pipefail -c "
      apt-get update -qq
      apt-get install -y -qq ./$DEB >/dev/null
      dpkg -s c0replayer | grep -E '^(Status|Version)'
      test -x /usr/bin/c0replayer
      test -f /usr/share/applications/pw.c0re.C0rePlayer.desktop
      c0replayer --self-test=/w/app-desktop/build/linux/selftest-$tag.txt
      apt-get remove -y -qq c0replayer >/dev/null
      test ! -e /opt/c0replayer/bin/C0rePlayer
    "; then echo "$image: OK"; else echo "::error::$image: FAILED"; fail=1; fi
  cat "app-desktop/build/linux/selftest-$tag.txt" 2>/dev/null || true
  echo "::endgroup::"
}

run_deb debian:12 debian12
run_deb ubuntu:22.04 ubuntu2204
run_deb ubuntu:24.04 ubuntu2404

echo "::group::archlinux"
if docker run --rm -v "$PWD:/w" -w /w archlinux:latest bash -euo pipefail -c "
    pacman -Syu --noconfirm >/dev/null
    pacman -U --noconfirm ./$PKG >/dev/null
    pacman -Qi c0replayer-bin | grep -E '^(Name|Version)'
    test -x /usr/bin/c0replayer
    c0replayer --self-test=/w/app-desktop/build/linux/selftest-arch.txt
    pacman -R --noconfirm c0replayer-bin >/dev/null
    test ! -e /opt/c0replayer/bin/C0rePlayer
  "; then echo "archlinux: OK"; else echo "::error::archlinux: FAILED"; fail=1; fi
cat app-desktop/build/linux/selftest-arch.txt 2>/dev/null || true
echo "::endgroup::"

exit $fail
