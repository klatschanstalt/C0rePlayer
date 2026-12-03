#!/usr/bin/env bash
# Baut das Arch-Paket (scripts/build-arch-pkg.sh) im offiziellen Container archlinux:base-devel als
# unprivilegierter Benutzer (makepkg verweigert root). Für CI (GitHub Actions, Docker vorhanden).
set -euo pipefail
cd "$(dirname "$0")/.."
docker run --rm -v "$PWD:/w" -w /w archlinux:base-devel bash -euo pipefail -c '
  pacman -Syu --noconfirm --needed base-devel >/dev/null
  useradd -m builder
  chown -R builder /w/app-desktop/build /w/packaging
  su builder -c "cd /w && bash scripts/build-arch-pkg.sh"
  chown -R '"$(id -u):$(id -g)"' /w/app-desktop/build /w/packaging
'
test -f app-desktop/build/linux/C0rePlayer-linux-x86_64.pkg.tar.zst
ls -la app-desktop/build/linux/
