#!/usr/bin/env python3
"""Waehlt README-Screenshots aus Roborazzi-Ausgaben und legt sie verkleinert unter docs/screenshots ab.

Nur stdlib; Pillow wird nur fuer die Skalierung benoetigt (fehlt es, wird unveraendert kopiert).
"""
import argparse
import re
import shutil
import sys
from pathlib import Path

# Zielname -> (Roborazzi-Praefix, Geraet oder None, Theme)
TARGETS = {
    "phone-home-dark": ("home_home", "phone", "dark"),
    "phone-home-light": ("home_home", "phone", "light"),
    "phone-livetv": ("livetv_channels", "phone", "light"),
    "phone-epg": ("livetv_epg", "phone", "dark"),
    "phone-vod": ("vod_browser", "phone", "dark"),
    "phone-vod-detail": ("vod_detail", "phone", "dark"),
    "phone-player": ("playerui_overlay-live", "phone", "dark"),
    "phone-player-menu": ("playerui_playback-vod", None, "dark"),
    "phone-settings": ("settings_overview", "phone", "dark"),
    "phone-appearance": ("settings_appearance", "phone", "light"),
    "phone-search": ("search_results", "phone", "dark"),
    "phone-onboarding": ("mobile_onboarding-1", "phone", "dark"),
    "phone-playlists": ("home_playlists_sheet", "phone", "dark"),
    "phone-sync": ("home_sync_sheet", "phone", "dark"),
    "tablet-home": ("home_home", "tablet", "dark"),
    "tablet-epg": ("livetv_epg", "tablet", "dark"),
    "tv-home": ("home_home", "tv", "dark"),
    "tv-livetv": ("livetv_channels", "tv", "dark"),
    "design-glass-dark": ("gallery_glass", None, "dark"),
    "design-glass-light": ("gallery_glass", None, "light"),
}
MAX_WIDTH = {"phone": 720, "tablet": 1280, "tv": 1280, "design": 1280}
DEVICE_HINTS = {
    "phone": ("phone", "w411dp"),
    "tablet": ("tablet", "w1280dp", "w840dp"),
    "tv": ("tv", "television"),
}


def max_width(target):
    return MAX_WIDTH[target.split("-", 1)[0]]


def matches(stem, prefix, device, theme):
    """True, wenn der Dateiname (ohne .png) zu Praefix/Geraet/Theme passt."""
    if not stem.startswith(prefix + "_"):
        return False
    rest = stem[len(prefix) + 1:]
    tokens = re.split(r"[_]", rest)
    if not tokens or tokens[-1] != theme:
        return False
    middle = "_".join(tokens[:-1])
    if device is None:
        return not any(h in middle for hints in DEVICE_HINTS.values() for h in hints)
    return any(h in middle for h in DEVICE_HINTS[device])


def select(files, targets=None):
    """Liefert ({zielname: Pfad}, [fehlende Zielnamen]). Bei Mehrdeutigkeit gewinnt der kuerzeste Name."""
    targets = targets or TARGETS
    found, missing = {}, []
    for target, (prefix, device, theme) in targets.items():
        cands = [f for f in files
                 if f.name.lower().endswith(".png") and matches(f.name[:-4], prefix, device, theme)]
        if cands:
            found[target] = min(cands, key=lambda f: (len(f.name), f.name))
        else:
            missing.append(target)
    return found, missing


def render(src, dst, width):
    try:
        from PIL import Image
    except ImportError:
        shutil.copyfile(src, dst)
        return
    with Image.open(src) as im:
        im = im.convert("RGBA") if im.mode in ("P", "LA") else im
        if im.width > width:
            im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
        im.save(dst, format="PNG", optimize=True)


def main(argv=None):
    p = argparse.ArgumentParser()
    p.add_argument("--screenshots", required=True, type=Path)
    p.add_argument("--out", default=Path("docs/screenshots"), type=Path)
    a = p.parse_args(argv)
    files = sorted(a.screenshots.rglob("*.png"))
    found, missing = select(files)
    a.out.mkdir(parents=True, exist_ok=True)
    for target, src in found.items():
        render(src, a.out / f"{target}.png", max_width(target))
        print(f"OK      {target}.png <- {src.name}")
    for target in missing:
        print(f"MISSING {target}.png (uebersprungen)")
    if not found:
        print("Keine Screenshots gefunden", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
