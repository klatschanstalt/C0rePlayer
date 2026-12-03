# Arch Linux package

`c0replayer-bin` repackages the jpackage app image (bundled Java runtime) for Arch Linux.
libmpv comes from the distribution (`mpv`). The package is not published in the AUR.

## Install a built package

    sudo pacman -U C0rePlayer-linux-x86_64.pkg.tar.zst

Start with `c0replayer` or from the application menu.

## Build from the repository

    ./gradlew :app-desktop:createDistributable
    scripts/build-arch-pkg.sh

Requires `makepkg` (base-devel) and an unprivileged user. Output:
`app-desktop/build/arch/c0replayer-bin-<version>-1-x86_64.pkg.tar.zst`, copied to
`app-desktop/build/linux/C0rePlayer-linux-x86_64.pkg.tar.zst`.
