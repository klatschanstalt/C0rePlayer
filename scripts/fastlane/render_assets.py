#!/usr/bin/env python3
"""Erzeugt Store-Bilder fuer fastlane/metadata/android/<locale>/images/ (Pillow erforderlich).

Eingabe: Verzeichnis mit Roborazzi-PNGs (Artefakt 'design-screenshots', entpackt).
Ausgabe: <out>/images/{icon.png, featureGraphic.png, phoneScreenshots, sevenInchScreenshots,
         tenInchScreenshots, tvScreenshots}.

Aufruf: render_assets.py --screenshots DIR --out DIR [--max-phone 8]
Es werden nur Bilder ohne Fehler-/Leerzustaende verwendet. Keine Netzwerkzugriffe.
"""
import argparse
import re
import shutil
import sys
from pathlib import Path

BLUE_TOP = (10, 40, 110)
BLUE_BOTTOM = (0, 0, 0)
BLUE_ACCENT = (41, 121, 255)
WHITE = (255, 255, 255)

# Reihenfolge = Prioritaet der Auswahl.
WANTED = ["home_home", "livetv_channels", "livetv_epg", "vod_browser", "vod_detail",
          "playerui_overlay", "settings_overview", "search_results"]
EXCLUDE = re.compile(r"error|empty|loading|skeleton|placeholder|fail|welcome|history", re.I)

# Roborazzi-Namen: "<screen>_phone_dark.png" bzw. mit Qualifier "w411dp…"
PHONE, TABLET, TV = ("w411dp", "_phone_"), ("w1280dp", "_tablet_"), ("television", "_tv_")


def classify(name):
    """Liefert (kategorie, bildschirm, theme) oder None."""
    stem = name[:-4] if name.lower().endswith(".png") else name
    if EXCLUDE.search(stem):
        return None
    screen = next((w for w in WANTED if stem.startswith(w)), None)
    if screen is None:
        return None
    if any(t in stem for t in TV):
        kind = "tv"
    elif any(t in stem for t in TABLET):
        kind = "tablet"
    elif any(t in stem for t in PHONE):
        kind = "phone"
    else:
        return None
    theme = "dark" if "dark" in stem else ("light" if "light" in stem else None)
    if theme is None:
        return None
    return kind, screen, theme


def select(files, max_phone=8, max_tablet=8, max_tv=8):
    """Waehlt Dateien je Kategorie (Phone: Light+Dark je Bildschirm), sortiert nach WANTED."""
    buckets = {"phone": [], "tablet": [], "tv": []}
    for f in files:
        c = classify(f.name)
        if c:
            kind, screen, theme = c
            buckets[kind].append((WANTED.index(screen), 0 if theme == "light" else 1, f.name, f))
    limits = {"phone": max_phone, "tablet": max_tablet, "tv": max_tv}
    result = {}
    for kind, items in buckets.items():
        items.sort()
        if kind != "phone":  # Tablet/TV: nur Dark-Variante je Bildschirm, falls vorhanden
            seen, picked = set(), []
            for idx, th, _, f in sorted(items, key=lambda t: (t[0], -t[1])):
                if idx not in seen:
                    seen.add(idx)
                    picked.append((idx, th, f.name, f))
            items = sorted(picked)
        result[kind] = [t[3] for t in items][: limits[kind]]
    return result


def gradient(size):
    from PIL import Image
    w, h = size
    img = Image.new("RGB", size)
    px = img.load()
    for y in range(h):
        t = y / max(h - 1, 1)
        row = tuple(int(BLUE_TOP[i] * (1 - t) + BLUE_BOTTOM[i] * t) for i in range(3))
        for x in range(w):
            px[x, y] = row
    return img


def find_font(size):
    from PIL import ImageFont
    for cand in ("DejaVuSans-Bold.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        try:
            return ImageFont.truetype(cand, size)
        except OSError:
            continue
    return ImageFont.load_default()


def draw_logo(draw, cx, cy, r):
    """Einfaches Logo: weisser Ring mit blauer Scheibe und Play-Dreieck (Blau/Weiss)."""
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=BLUE_ACCENT, outline=WHITE, width=max(r // 10, 2))
    k = r * 0.45
    draw.polygon([(cx - k * 0.6, cy - k), (cx - k * 0.6, cy + k), (cx + k, cy)], fill=WHITE)


def make_icon(path):
    from PIL import Image, ImageDraw
    img = gradient((512, 512))
    d = ImageDraw.Draw(img)
    draw_logo(d, 256, 256, 170)
    img.save(path, "PNG")


def make_feature_graphic(path, title="C0rePlayer"):
    from PIL import ImageDraw
    img = gradient((1024, 500))
    d = ImageDraw.Draw(img)
    draw_logo(d, 230, 250, 130)
    font = find_font(96)
    d.text((410, 250), title, font=font, fill=WHITE, anchor="lm")
    img.save(path, "PNG")


def copy_numbered(files, dest):
    if dest.exists():
        shutil.rmtree(dest)
    if not files:
        return 0
    dest.mkdir(parents=True)
    for i, f in enumerate(files, 1):
        shutil.copyfile(f, dest / ("%d_%s" % (i, f.name)))
    return len(files)


def main(argv=None):
    p = argparse.ArgumentParser()
    p.add_argument("--screenshots", required=True, type=Path)
    p.add_argument("--out", required=True, type=Path)
    p.add_argument("--max-phone", type=int, default=8)
    a = p.parse_args(argv)
    files = sorted(a.screenshots.rglob("*.png"))
    sel = select(files, max_phone=min(a.max_phone, 8))
    img = a.out / "images"
    img.mkdir(parents=True, exist_ok=True)
    counts = {
        "phoneScreenshots": copy_numbered(sel["phone"], img / "phoneScreenshots"),
        "sevenInchScreenshots": copy_numbered(sel["tablet"], img / "sevenInchScreenshots"),
        "tenInchScreenshots": copy_numbered(sel["tablet"], img / "tenInchScreenshots"),
        "tvScreenshots": copy_numbered(sel["tv"], img / "tvScreenshots"),
    }
    make_icon(img / "icon.png")
    make_feature_graphic(img / "featureGraphic.png")
    for k, v in counts.items():
        print("%s: %d" % (k, v))
        if k == "phoneScreenshots" and v < 2:
            print("WARNUNG: Play verlangt mindestens 2 Phone-Screenshots", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
