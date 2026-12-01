#!/usr/bin/env python3
"""Hilfsprogramm für Emulator-Journeys: durchsucht einen `uiautomator dump` (XML) nach Knoten.

Nutzung:
  ui_find.py <ui.xml> text <Text>        → Mittelpunkt "x y" des ersten Knotens mit genau/teilweise diesem Text
  ui_find.py <ui.xml> class <Klasse>     → Mittelpunkt des ersten Knotens dieser Klasse
  ui_find.py <ui.xml> lastclass <Klasse> → Mittelpunkt des letzten (untersten) Knotens dieser Klasse
  ui_find.py <ui.xml> focused            → "text|desc|bounds" des fokussierten Knotens (leer, wenn keiner)
  ui_find.py <ui.xml> value <Klasse>     → Text des ersten Knotens dieser Klasse
Exit 1, wenn nichts gefunden wurde. Nur Standardbibliothek.
"""
from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET


def center(bounds: str) -> str:
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
    return f"{(x1 + x2) // 2} {(y1 + y2) // 2}"


def main() -> int:
    path, mode = sys.argv[1], sys.argv[2]
    arg = sys.argv[3] if len(sys.argv) > 3 else ""
    nodes = list(ET.parse(path).getroot().iter("node"))
    if mode == "text":
        for exact in (True, False):
            for n in nodes:
                label = n.get("text", "") or n.get("content-desc", "")
                if (label == arg) if exact else (arg.lower() in label.lower()):
                    print(center(n.get("bounds")))
                    return 0
    elif mode == "class":
        for n in nodes:
            if n.get("class") == arg:
                print(center(n.get("bounds")))
                return 0
    elif mode == "lastclass":
        hits = [n for n in nodes if n.get("class") == arg]
        if hits:
            print(center(hits[-1].get("bounds")))
            return 0
    elif mode == "value":
        for n in nodes:
            if n.get("class") == arg:
                print(n.get("text", ""))
                return 0
    elif mode == "focused":
        for n in nodes:
            if n.get("focused") == "true":
                # Compose legt Beschriftungen oft auf Kindknoten: erste Beschriftung im Teilbaum verwenden.
                label = next((c.get("text") or c.get("content-desc") for c in n.iter("node")
                              if c.get("text") or c.get("content-desc")), "")
                print(f"{label}|{n.get('bounds')}")
                return 0
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
