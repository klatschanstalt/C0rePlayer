#!/usr/bin/env python3
"""Erzeugt die zusammengesetzten Markenbilder in docs/brand aus den Quellen in docs/brand/source:
- devices.png        Smartphone + TV (Android, aus devices-android.png) und Laptop mit der Desktop-App (Windows/Linux)
- desktop.png        Laptop mit Desktop-App (TV-Guide)
- social-preview.png 1280x640 fuer GitHub (Logo, Titel, Plattformen, Geraete)
Desktop-Screenshots: ./gradlew :app-desktop:test --tests '*BrandScreenshotTest*' -Pc0re.brandShots=true
(Ausgabe app-desktop/build/brand/, danach nach docs/brand/source kopieren). Benoetigt Pillow."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BRAND = ROOT / "docs" / "brand"
SRC = BRAND / "source"
FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def gradient(size, stops, diagonal=True):
    w, h = size
    img = Image.new("RGB", size)
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = ((x / w) + (y / h)) / 2 if diagonal else y / h
            for i in range(len(stops) - 1):
                (t0, c0), (t1, c1) = stops[i], stops[i + 1]
                if t0 <= t <= t1:
                    f = (t - t0) / (t1 - t0) if t1 > t0 else 0
                    px[x, y] = tuple(int(c0[k] + (c1[k] - c0[k]) * f) for k in range(3))
                    break
    return img


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.size[0] - 1, img.size[1] - 1), radius=radius, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def laptop(screen: Image.Image, screen_w: int) -> Image.Image:
    """Laptop-Mockup: Display mit Rahmen und Unterteil, Bildschirminhalt = screen (beliebiges Seitenverhaeltnis)."""
    sh = int(screen_w * screen.size[1] / screen.size[0])
    bezel = max(10, screen_w // 40)
    lid_w, lid_h = screen_w + 2 * bezel, sh + 2 * bezel
    base_h = max(18, screen_w // 32)
    base_extra = screen_w // 9
    w, h = lid_w + 2 * base_extra, lid_h + base_h + 6
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(out)
    x0 = base_extra
    d.rounded_rectangle((x0, 0, x0 + lid_w, lid_h), radius=bezel * 2, fill=(14, 20, 34, 255), outline=(70, 88, 120, 255), width=2)
    out.paste(rounded(screen.resize((screen_w, sh), Image.LANCZOS), 6), (x0 + bezel, bezel), rounded(screen.resize((screen_w, sh), Image.LANCZOS), 6))
    d.ellipse((x0 + lid_w // 2 - 3, bezel // 2 - 3, x0 + lid_w // 2 + 3, bezel // 2 + 3), fill=(40, 52, 76, 255))
    # Unterteil (Trapez) mit Griffmulde
    d.polygon([(0, lid_h + 2), (w, lid_h + 2), (w - base_extra // 3, lid_h + base_h), (base_extra // 3, lid_h + base_h)], fill=(52, 66, 94, 255))
    d.rectangle((0, lid_h, w, lid_h + 3), fill=(120, 138, 170, 255))
    d.rounded_rectangle((w // 2 - screen_w // 10, lid_h + 3, w // 2 + screen_w // 10, lid_h + 9), radius=4, fill=(36, 46, 68, 255))
    return out


def with_shadow(img: Image.Image, blur=28, offset=(0, 18), alpha=150) -> Image.Image:
    pad = blur * 3
    canvas = Image.new("RGBA", (img.size[0] + 2 * pad, img.size[1] + 2 * pad), (0, 0, 0, 0))
    shadow = Image.new("RGBA", img.size, (0, 0, 0, alpha))
    shadow.putalpha(img.split()[3].point(lambda a: alpha if a > 0 else 0))
    canvas.paste(shadow, (pad + offset[0], pad + offset[1]), shadow)
    canvas = canvas.filter(ImageFilter.GaussianBlur(blur))
    canvas.paste(img, (pad, pad), img)
    return canvas


def devices() -> Image.Image:
    base = Image.open(SRC / "devices-android.png").convert("RGBA")  # 1800x900: Smartphone, TV, Tablet
    # Den rechten, nicht vom Laptop verdeckten Teil des Tablets entfernen: Hintergrund spaltenweise zwischen den
    # Pixeln ober- und unterhalb des Tablets interpolieren (dort ist nur der Verlauf).
    px = base.load()
    top, bottom = 322, 752
    for x in range(1445, 1766):
        c0, c1 = px[x, top], px[x, bottom]
        for y in range(top, bottom + 1):
            f = (y - top) / (bottom - top)
            px[x, y] = tuple(int(c0[k] + (c1[k] - c0[k]) * f) for k in range(3)) + (255,)
    blur, screen_w = 28, 760
    lap = with_shadow(laptop(Image.open(SRC / "desktop-guide.png").convert("RGB"), screen_w), blur=blur)
    pad = blur * 3
    base_extra = screen_w // 9
    lid_w = screen_w + 2 * max(10, screen_w // 40)
    # Laptop vorn rechts (Plattformen: Android, Android TV, Windows/Linux); Deckel-Oberkante bei y=318.
    base.alpha_composite(lap, (1772 - (pad + base_extra + lid_w), 318 - pad))
    return base


def desktop() -> Image.Image:
    bg = gradient((1800, 1000), [(0, (5, 7, 13)), (0.55, (10, 18, 36)), (1, (11, 61, 145))]).convert("RGBA")
    lap = with_shadow(laptop(Image.open(SRC / "desktop-guide.png").convert("RGB"), 1300))
    bg.alpha_composite(lap, ((bg.size[0] - lap.size[0]) // 2, (bg.size[1] - lap.size[1]) // 2 + 10))
    return rounded(bg, 36)


def social(dev: Image.Image) -> Image.Image:
    img = gradient((1280, 640), [(0, (5, 7, 13)), (0.5, (10, 18, 36)), (1, (12, 60, 150))]).convert("RGBA")
    # Halbtransparentes auf eigener Ebene zeichnen und ueberblenden (ImageDraw blendet nicht).
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # Logo (Ring + Play) wie im Hero-Banner
    cx, cy, r = 128, 150, 58
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, 40), outline=(255, 255, 255, 200), width=3)
    d.polygon([(cx - 18, cy - 30), (cx - 18, cy + 30), (cx + 32, cy)], fill=(255, 255, 255, 245))
    title = ImageFont.truetype(FONT_BOLD, 82)
    d.text((64, 230), "C0rePlayer", font=title, fill=(255, 255, 255))
    d.text((68, 332), "Your content. One beautiful player.", font=ImageFont.truetype(FONT, 27), fill=(207, 227, 255))
    d.text((68, 376), "IPTV & media player", font=ImageFont.truetype(FONT, 23), fill=(207, 227, 255))
    chip_font = ImageFont.truetype(FONT_BOLD, 18)
    x, y = 68, 432
    for label in ("Android", "Android TV", "Windows", "Linux"):
        w = int(chip_font.getlength(label)) + 30
        d.rounded_rectangle((x, y, x + w, y + 38), radius=19, fill=(255, 255, 255, 30), outline=(255, 255, 255, 130), width=2)
        d.text((x + 15, y + 8), label, font=chip_font, fill=(230, 240, 255))
        x += w + 10
    assert x < 640, f"chips overlap device panel ({x})"
    small = ImageFont.truetype(FONT, 20)
    d.text((68, 500), "Free  ·  No ads, no tracking  ·  Bring your own content  ·  MIT", font=small, fill=(180, 205, 240))
    img.alpha_composite(layer)
    panel = dev.copy()
    panel.thumbnail((600, 320), Image.LANCZOS)
    img.alpha_composite(panel, (1280 - panel.size[0] - 24, (640 - panel.size[1]) // 2))
    return img.convert("RGB")


def main() -> int:
    dev = devices()
    dev.save(BRAND / "devices.png", optimize=True)
    desktop().save(BRAND / "desktop.png", optimize=True)
    social(dev).save(BRAND / "social-preview.png", optimize=True)
    for f in ("devices.png", "desktop.png", "social-preview.png"):
        print(f, Image.open(BRAND / f).size)
    return 0


if __name__ == "__main__":
    sys.exit(main())
