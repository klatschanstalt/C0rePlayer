#!/usr/bin/env bash
# Erzeugt signierte Paketquellen aus den gebauten Linux-Paketen (für GitHub Releases, Basis-URL
# https://github.com/klatschanstalt/C0rePlayer/releases/latest/download):
#   APT (Debian/Ubuntu, "flat repository"): Packages(.gz), Release, InRelease, Release.gpg
#   pacman (Arch): c0replayer.db/.files (+ .sig), signiertes Paket c0replayer-bin-<ver>-1-x86_64.pkg.tar.zst(.sig)
# Signiert mit dem GPG-Schlüssel REPO_KEY_FPR aus GNUPGHOME (Release: echter Schlüssel aus dem Secret,
# CI: kurzlebiger Testschlüssel). Der pacman-Teil braucht repo-add und läuft daher im Container archlinux:base-devel.
# Ausgabe: app-desktop/build/linux/repo/
set -euo pipefail
cd "$(dirname "$0")/.."
: "${REPO_KEY_FPR:?REPO_KEY_FPR fehlt}"
: "${GNUPGHOME:?GNUPGHOME fehlt}"
OUT=app-desktop/build/linux/repo
DEB=app-desktop/build/linux/C0rePlayer-linux-amd64.deb
PKG=$(ls app-desktop/build/arch/c0replayer-bin-*-x86_64.pkg.tar.zst | head -1)
rm -rf "$OUT" && mkdir -p "$OUT"

# --- APT ---------------------------------------------------------------------------------------
cp "$DEB" "$OUT/"
(
  cd "$OUT"
  dpkg-scanpackages --multiversion . /dev/null > Packages 2>/dev/null
  gzip -9 -k -n Packages
  apt-ftparchive \
    -o APT::FTPArchive::Release::Origin="C0rePlayer" \
    -o APT::FTPArchive::Release::Label="C0rePlayer" \
    -o APT::FTPArchive::Release::Suite="stable" \
    -o APT::FTPArchive::Release::Codename="stable" \
    -o APT::FTPArchive::Release::Architectures="amd64" \
    -o APT::FTPArchive::Release::Description="C0rePlayer – signed packages for Debian, Ubuntu and derivatives" \
    release . > Release
  gpg --batch --yes --local-user "$REPO_KEY_FPR" --clearsign -o InRelease Release
  gpg --batch --yes --local-user "$REPO_KEY_FPR" --armor --detach-sign -o Release.gpg Release
)

# --- pacman (im Arch-Container) ------------------------------------------------------------------
cp "$PKG" "$OUT/"
# Privater Schlüssel nur kurzzeitig für den Container; wird in jedem Fall (auch bei Fehlern) gelöscht.
trap 'rm -f "$OUT/.signing-key.asc"' EXIT
(umask 077 && gpg --batch --armor --export-secret-keys "$REPO_KEY_FPR" > "$OUT/.signing-key.asc")
docker run --rm -v "$PWD/$OUT:/repo" -w /repo -e REPO_KEY_FPR archlinux:base-devel bash -euo pipefail -c '
  export GNUPGHOME=/tmp/gnupg && mkdir -m 700 -p $GNUPGHOME
  gpg --batch --quiet --import .signing-key.asc
  pkg=$(ls c0replayer-bin-*-x86_64.pkg.tar.zst | head -1)
  gpg --batch --yes --local-user "$REPO_KEY_FPR" --detach-sign --no-armor -o "$pkg.sig" "$pkg"
  repo-add --quiet --sign --key "$REPO_KEY_FPR" c0replayer.db.tar.gz "$pkg"
  # GitHub-Releases kennen keine Symlinks: Datenbanken als echte Dateien unter dem erwarteten Namen.
  for f in db files; do
    cp --remove-destination "c0replayer.$f.tar.gz" "c0replayer.$f"
    cp --remove-destination "c0replayer.$f.tar.gz.sig" "c0replayer.$f.sig"
  done
  rm -f .signing-key.asc
  chown -R '"$(id -u):$(id -g)"' /repo
'
rm -f "$OUT/.signing-key.asc"
# Verifikation: Signaturen gegen den öffentlichen Schlüssel prüfen.
gpg --batch --verify "$OUT/InRelease" 2>&1 | grep -q "Good signature\|Korrekte Signatur"
gpg --batch --verify "$OUT/Release.gpg" "$OUT/Release" 2>/dev/null
gpg --batch --verify "$OUT/$(basename "$PKG").sig" "$OUT/$(basename "$PKG")" 2>/dev/null
ls -la "$OUT"
