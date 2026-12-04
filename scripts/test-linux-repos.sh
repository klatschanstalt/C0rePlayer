#!/usr/bin/env bash
# Richtet die signierten Paketquellen (scripts/build-linux-repos.sh) in frischen Containern ein – mit voller
# Signaturprüfung durch apt bzw. pacman – und installiert C0rePlayer darüber. Die Quelle wird lokal per HTTP
# bereitgestellt (gleiche Struktur wie auf GitHub Releases). Erwartet den öffentlichen Schlüssel in
# app-desktop/build/linux/repo-key.asc/.gpg und REPO_KEY_FPR. Für CI.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${REPO_KEY_FPR:?REPO_KEY_FPR fehlt}"
REPO=app-desktop/build/linux/repo
python3 -m http.server --bind 127.0.0.1 8765 --directory "$REPO" >/dev/null 2>&1 &
srv=$!
trap 'kill $srv' EXIT
sleep 1
fail=0

for image in debian:12 ubuntu:22.04 ubuntu:24.04; do
  echo "::group::$image (apt)"
  if docker run --rm --network host -v "$PWD:/w" -w /w -e DEBIAN_FRONTEND=noninteractive "$image" bash -euo pipefail -c '
      install -d -m 0755 /etc/apt/keyrings
      cp app-desktop/build/linux/repo-key.gpg /etc/apt/keyrings/c0replayer.gpg
      printf "Types: deb\nURIs: http://127.0.0.1:8765\nSuites: ./\nSigned-By: /etc/apt/keyrings/c0replayer.gpg\n" > /etc/apt/sources.list.d/c0replayer.sources
      apt-get update -qq 2>&1 | tee /tmp/update.log
      ! grep -qiE "NO_PUBKEY|not signed|unsigned|insecure" /tmp/update.log
      apt-get install -y -qq c0replayer >/dev/null
      apt-cache policy c0replayer | sed -n "1,3p"
      c0replayer --self-test >/dev/null && echo "self-test OK"
    '; then echo "$image: OK"; else echo "::error::$image (apt): FAILED"; fail=1; fi
  echo "::endgroup::"
done

echo "::group::archlinux (pacman)"
if docker run --rm --network host -v "$PWD:/w" -w /w -e REPO_KEY_FPR archlinux:latest bash -euo pipefail -c '
    pacman-key --init >/dev/null 2>&1
    pacman-key --add app-desktop/build/linux/repo-key.asc >/dev/null 2>&1
    pacman-key --lsign-key "$REPO_KEY_FPR" >/dev/null 2>&1
    printf "\n[c0replayer]\nSigLevel = Required DatabaseRequired\nServer = http://127.0.0.1:8765\n" >> /etc/pacman.conf
    pacman -Syu --noconfirm >/dev/null
    pacman -S --noconfirm c0replayer-bin >/dev/null
    pacman -Qi c0replayer-bin | grep -E "^(Name|Version)"
    c0replayer --self-test >/dev/null && echo "self-test OK"
  '; then echo "archlinux: OK"; else echo "::error::archlinux (pacman): FAILED"; fail=1; fi
echo "::endgroup::"
exit $fail
