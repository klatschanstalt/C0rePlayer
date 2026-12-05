#!/usr/bin/env python3
"""Erzeugt das Windows-App-Icon (app-desktop/icons/c0replayer.ico), das Fenster-Icon
(app-desktop/src/main/resources/c0replayer.png) und die Linux-Icons aus der Geometrie des
Android-Adaptive-Icons (core/designsystem/res/drawable/c0re_logo_*): Verlauf #0B3D91 -> #3D8BFF,
"0"-Ring mit Kern und ausgespartem Play-Dreieck. Benoetigt Pillow. Aufruf: python3 scripts/make-desktop-icon.py"""
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw

S = 1024            # Arbeitsgroesse (Supersampling)
K = S / 108.0       # 108-dp-Leinwand des Adaptive Icons
Z = 1.45            # Motiv groesser als im Adaptive Icon (Kachel braucht keine Safe-Zone)


def P(v):
    """Logo-Koordinate (108er-Raster) -> Pixel, um die Mitte skaliert."""
    return (54 + (v - 54) * Z) * K


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def background() -> Image.Image:
    start, end = (0x0B, 0x3D, 0x91), (0x3D, 0x8B, 0xFF)
    grad = Image.new("RGB", (S, S))
    px = grad.load()
    for y in range(S):
        for x in range(S):
            px[x, y] = lerp(start, end, (x + y) / (2 * (S - 1)))
    # weicher Lichtfleck oben links
    glow = Image.new("L", (S, S), 0)
    gd = ImageDraw.Draw(glow)
    cx, cy, r = 32 * K, 24 * K, 72 * K
    for i in range(60, 0, -1):
        rr = r * i / 60
        gd.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), fill=int(56 * (1 - i / 60)))
    grad = Image.composite(Image.new("RGB", (S, S), (255, 255, 255)), grad, glow)
    # abgerundetes Quadrat (Windows-Kachel)
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, S - 1, S - 1), radius=int(S * 0.22), fill=255)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(grad, (0, 0), mask)
    return out


def ellipse(rx, ry, cx=54, cy=54):
    m = Image.new("L", (S, S), 0)
    ImageDraw.Draw(m).ellipse((P(cx - rx), P(cy - ry), P(cx + rx), P(cy + ry)), fill=255)
    return m


def logo_mask() -> Image.Image:
    ring = ImageChops.subtract(ellipse(22, 26), ellipse(16.5, 20.5))
    core = ellipse(12, 16)
    tri = Image.new("L", (S, S), 0)
    ImageDraw.Draw(tri).polygon([(P(50.5), P(46.5)), (P(61.5), P(54)), (P(50.5), P(61.5))], fill=255)
    core = ImageChops.subtract(core, tri)
    return ImageChops.lighter(ring, core)


def main() -> int:
    root = Path(__file__).resolve().parent.parent / "app-desktop" / "icons"
    root.mkdir(parents=True, exist_ok=True)
    img = background()
    mask = logo_mask()
    shadow = Image.new("RGBA", (S, S), (5, 20, 60, 70))
    img.paste(shadow, (0, int(1.2 * K)), mask)
    img.paste(Image.new("RGBA", (S, S), (255, 255, 255, 255)), (0, 0), mask)
    zoom = img
    big = zoom.resize((512, 512), Image.LANCZOS)
    big.save(root.parent / "src" / "main" / "resources" / "c0replayer.png")
    zoom.save(root / "c0replayer.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    # Linux (hicolor-Icon-Theme, App-ID pw.c0re.C0rePlayer)
    linux = Path(__file__).resolve().parent.parent / "packaging" / "linux" / "icons"
    for n in (48, 64, 128, 256, 512):
        d = linux / f"{n}x{n}"
        d.mkdir(parents=True, exist_ok=True)
        zoom.resize((n, n), Image.LANCZOS).save(d / "pw.c0re.C0rePlayer.png", optimize=True)
    print("icons ->", root)
    return 0


if __name__ == "__main__":
    sys.exit(main())
