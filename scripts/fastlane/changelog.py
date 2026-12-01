#!/usr/bin/env python3
"""Erzeugt fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt aus CHANGELOG.md.

Aufruf: changelog.py <versionName> <versionCode> [--changelog CHANGELOG.md] [--out DIR ...]
Der Text wird auf MAX_LEN Zeichen gekuerzt (an Zeilen-/Wortgrenze, mit Auslassungszeichen).
"""
import argparse
import re
import sys
from pathlib import Path

MAX_LEN = 500


def extract_section(text, version):
    """Gibt den Rumpf des Abschnitts '## <version> ...' zurueck (ohne Ueberschrift) oder None."""
    pattern = re.compile(r"^## " + re.escape(version) + r"(?:\s.*)?$", re.MULTILINE)
    m = pattern.search(text)
    if not m:
        return None
    rest = text[m.end():]
    nxt = re.search(r"^## ", rest, re.MULTILINE)
    return rest[: nxt.start()] if nxt else rest


def to_plain(section):
    """Markdown -> schlichte Liste: Unterueberschriften und Leerzeilen entfallen, Code-Ticks/Links weg."""
    lines = []
    for raw in section.splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        line = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", line)
        line = line.replace("`", "").replace("**", "")
        if line.startswith("- "):
            line = "• " + line[2:]
        lines.append(line)
    return lines


def shorten(lines, limit=MAX_LEN):
    """Fuegt ganze Zeilen hinzu, solange sie passen; ueberlange Zeile wird an Wortgrenze gekuerzt."""
    out = ""
    for line in lines:
        candidate = line if not out else out + "\n" + line
        if len(candidate) <= limit:
            out = candidate
            continue
        room = limit - (len(out) + 1 if out else 0)
        if room > 20:
            cut = line[: room - 1].rsplit(" ", 1)[0].rstrip(" ,;:.-")
            out = (out + "\n" if out else "") + cut + "…"
        break
    return out[:limit]


def build(text, version):
    section = extract_section(text, version)
    if section is None:
        raise ValueError("Version %s nicht in CHANGELOG gefunden" % version)
    result = shorten(to_plain(section))
    if not result:
        raise ValueError("Leerer Abschnitt fuer %s" % version)
    return result + "\n"


def main(argv=None):
    p = argparse.ArgumentParser()
    p.add_argument("version")
    p.add_argument("code", type=int)
    p.add_argument("--changelog", default="CHANGELOG.md")
    p.add_argument("--out", action="append",
                   help="Zielverzeichnisse (default: de-DE und en-US changelogs)")
    a = p.parse_args(argv)
    text = Path(a.changelog).read_text(encoding="utf-8")
    body = build(text, a.version)
    outs = a.out or ["fastlane/metadata/android/de-DE/changelogs",
                     "fastlane/metadata/android/en-US/changelogs"]
    for d in outs:
        Path(d).mkdir(parents=True, exist_ok=True)
        (Path(d) / ("%d.txt" % a.code)).write_text(body, encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
