#!/usr/bin/env python3
"""Automatische Layout-Prüfung gerenderter Compose-Previews (Ausgabe von `android preview render --component-tree`).

Prüft je Preview (JSON-Komponentenbaum + PNG):
  * TEXT_CLIPPED_X  – Text ragt horizontal aus dem Bild (abgeschnitten).
  * TEXT_OVERLAP    – zwei Texte überlappen sich (ohne Vorfahr-/Nachfahr-Beziehung).
  * LOW_CONTRAST    – Kontrast Text/Hintergrund im PNG unter WCAG 4,5:1 (große Schrift 3:1); Heuristik über
                      Hintergrund-Modus und 99.-Perzentil-Vordergrund der Textfläche, daher nur Hinweis.

Nutzung: preview_lint.py <ausgabeverzeichnis> [--strict] [--report <datei.md>]
--strict: Exit 1 bei TEXT_CLIPPED_X/TEXT_OVERLAP. Nur Standardbibliothek + Pillow.
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from pathlib import Path

try:
    from PIL import Image
except ImportError:  # Kontrastprüfung entfällt ohne Pillow
    Image = None

ERRORS = {"TEXT_CLIPPED_X", "TEXT_OVERLAP"}

# Container, die Inhalte per Layer-Offset statt Layout verschieben (2D-EPG mit Viewport-Culling): der
# Komponentenbaum zeigt dort Layout- statt Zeichenpositionen, Überlappungen wären Fehlalarme.
OFFSET_CONTAINERS = {"EpgGrid"}

CONTRAST_TOLERANCE = 0.2


def walk(node, ancestors=(), clip=None, offset=False):
    """Liefert (Knoten, Vorfahren-IDs, sichtbarer Ausschnitt). Der Ausschnitt ist der Schnitt aller Vorfahren mit
    `clip`- oder `scroll`-Modifier: Inhalt außerhalb (z. B. weggescrollte Lazy-Elemente) ist nicht sichtbar."""
    offset = offset or node.get("name") in OFFSET_CONTAINERS
    yield node, ancestors, clip, offset
    mods = node.get("modifiers") or {}
    b = node.get("bounds")
    child_clip = clip
    if b and ("clip" in mods or "scroll" in mods):
        child_clip = intersect(clip, b) if clip else dict(b)
    for child in node.get("children", []) or []:
        yield from walk(child, ancestors + (id(node),), child_clip, offset)


def area(b):
    return max(0, b["right"] - b["left"]) * max(0, b["bottom"] - b["top"])


def intersect(a, b):
    return {
        "left": max(a["left"], b["left"]),
        "top": max(a["top"], b["top"]),
        "right": min(a["right"], b["right"]),
        "bottom": min(a["bottom"], b["bottom"]),
    }


def rel_lum(rgb):
    def ch(c):
        c = c / 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4

    r, g, b = rgb[:3]
    return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)


def contrast(a, b):
    la, lb = sorted((rel_lum(a), rel_lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def text_contrast(img, b):
    box = (max(0, b["left"]), max(0, b["top"]), min(img.width, b["right"]), min(img.height, b["bottom"]))
    if box[2] - box[0] < 4 or box[3] - box[1] < 4:
        return None
    px = list(img.crop(box).convert("RGB").getdata())
    q = Counter((r >> 3 << 3, g >> 3 << 3, bl >> 3 << 3) for r, g, bl in px)
    bg, _ = q.most_common(1)[0]
    # Vordergrund robust gegen Kantenglättung: 99. Perzentil des Kontrasts aller Pixel zum Hintergrund
    # (Textboxen sind oft breiter als die Schrift; Kernpixel decken dennoch > 1 % ab).
    ratios = sorted(contrast(bg, c) for c in px)
    return ratios[min(len(ratios) - 1, int(len(ratios) * 0.99))]


def lint_preview(json_path: Path):
    data = json.loads(json_path.read_text())
    width, height = data["width"], data["height"]
    dp = data.get("densityDpi", 160) / 160
    roots = data.get("components", [])
    texts, findings = [], []
    for root in roots:
        for node, anc, clip, offset in walk(root):
            b = node.get("bounds")
            if not b:
                continue
            sem = node.get("semantics", {}) or {}
            if node.get("name") == "Text" and sem.get("text"):
                visible = intersect(clip, b) if clip else dict(b)
                if area(visible) > 0:  # vollständig weggeclippt/weggescrollt: nicht sichtbar, kein Befund
                    texts.append((node, anc, visible, clip, offset))

    for node, _, _, clip, _ in texts:
        b = node["bounds"]
        # Nur Texte ohne scrollenden/clippenden Vorfahren: dort ist Überstand beabsichtigt (Lazy-Reihen, EPG).
        if clip is None and (b["right"] > width + 1 or b["left"] < -1):
            findings.append(("TEXT_CLIPPED_X", node["semantics"]["text"], b))

    for i, (a, anc_a, vis_a, _, off_a) in enumerate(texts):
        for c, anc_c, vis_c, _, off_c in texts[i + 1:]:
            if off_a or off_c or id(a) in anc_c or id(c) in anc_a:
                continue
            inter = intersect(vis_a, vis_c)
            small = min(area(vis_a), area(vis_c)) or 1
            if area(inter) / small > 0.15 and inter["top"] < height:
                findings.append(("TEXT_OVERLAP", f'{a["semantics"]["text"]} ↔ {c["semantics"]["text"]}', inter))

    # Touch-Ziele werden hier bewusst NICHT geprüft: Der Komponentenbaum der Android CLI liefert innere Bounds
    # (nach Padding, ohne äußere Layout-Modifier wie minimumInteractiveComponentSize) – das ergäbe Fehlalarme.
    # Touch-Ziele sichern Compose-Tests mit assertTouch*IsEqualTo (z. B. core/designsystem TouchTargetTest).

    png = json_path.with_suffix(".png")
    if Image is not None and png.exists():
        img = Image.open(png)
        # Der Renderer verkleinert sehr große Bilder; Bounds auf die tatsächliche PNG-Größe skalieren.
        sx, sy = img.width / width, img.height / height
        for node, _, vb, _, off in texts:
            if off:  # Layer-Offset-Container: Pixelposition ≠ Baumposition
                continue
            b = {"left": vb["left"] * sx, "right": vb["right"] * sx, "top": vb["top"] * sy, "bottom": vb["bottom"] * sy}
            b = {k: int(round(v)) for k, v in b.items()}
            if b["top"] >= img.height:
                continue
            ratio = text_contrast(img, b)
            large = (vb["bottom"] - vb["top"]) / dp / data.get("fontScale", 1.0) >= 28
            limit = 3.0 if large else 4.5
            # Kantenglättung drückt den gemessenen Wert um bis zu ~0,2; erst darunter melden.
            if ratio is not None and ratio < limit - CONTRAST_TOLERANCE:
                findings.append(("LOW_CONTRAST", f'{node["semantics"]["text"]} ({ratio:.2f}:1 < {limit}:1)', b))
    return data, findings


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("directory")
    ap.add_argument("--strict", action="store_true")
    ap.add_argument("--report")
    args = ap.parse_args()
    files = sorted(Path(args.directory).rglob("*.json"))
    if not files:
        print("Keine Komponentenbäume gefunden (render mit --component-tree).", file=sys.stderr)
        return 2
    lines, errors, counts = ["# Preview-Layoutprüfung", ""], 0, Counter()
    for f in files:
        try:
            data, findings = lint_preview(f)
        except (KeyError, ValueError) as exc:
            lines.append(f"- {f.name}: nicht auswertbar ({exc})")
            continue
        for kind, what, _ in findings:
            counts[kind] += 1
            errors += kind in ERRORS
        if findings:
            meta = f'font {data.get("fontScale")} · {data.get("width")}×{data.get("height")} px · uiMode {data.get("uiMode")}'
            lines.append(f"## {f.relative_to(args.directory)} ({meta})")
            lines += [f"- **{k}** {w}" for k, w, _ in findings]
            lines.append("")
    summary = f"{len(files)} Previews geprüft – " + (", ".join(f"{k}: {n}" for k, n in sorted(counts.items())) or "keine Befunde")
    lines.insert(2, summary + "\n")
    out = "\n".join(lines)
    if args.report:
        Path(args.report).write_text(out)
    print(summary)
    return 1 if (args.strict and errors) else 0


if __name__ == "__main__":
    sys.exit(main())
