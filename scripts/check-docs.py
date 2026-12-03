#!/usr/bin/env python3
"""Prueft die oeffentliche Dokumentation auf Aktualitaet (laeuft in CI, Job public-hygiene):
- relative Links und Bilder in README.md, README.en.md, CONTRIBUTING.md, SUPPORT.md, SECURITY.md, docs/**/*.md existieren
- jede Release-Datei aus release.yml (APK, MSI, ZIP, DEB, Arch-Paket) ist in beiden READMEs erwaehnt
- CHANGELOG.md hat einen Eintrag fuer versionName aus app-mobile/build.gradle.kts
- README.md (DE) und README.en.md (EN) haben dieselbe Gliederung (Anzahl ## / ### Ueberschriften)
Exitcode 1 mit Liste der Probleme, sonst 0."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
problems = []

docs = [ROOT / f for f in ("README.md", "README.en.md", "CONTRIBUTING.md", "SUPPORT.md", "SECURITY.md", "CHANGELOG.md")]
docs += sorted((ROOT / "docs").rglob("*.md"))
link = re.compile(r'(?:\]\(|src=")([^)"\s#]+)')
for doc in docs:
    if not doc.is_file():
        continue
    for target in link.findall(doc.read_text(encoding="utf-8")):
        if re.match(r"^[a-z][a-z0-9+.-]*:", target) or target.startswith("mailto:"):
            continue
        path = (doc.parent / target).resolve()
        if not path.exists():
            problems.append(f"{doc.relative_to(ROOT)}: Link/Bild fehlt: {target}")

release = (ROOT / ".github/workflows/release.yml").read_text(encoding="utf-8")
assets = sorted(set(re.findall(r"C0rePlayer-(?:android(?:-foss)?\.apk|windows-x64(?:-portable)?\.(?:msi|zip)|linux-[a-z0-9_]+\.(?:deb|pkg\.tar\.zst))", release)))
if not assets:
    problems.append("release.yml: keine Release-Dateien gefunden (Muster pruefen)")
for readme in ("README.md", "README.en.md"):
    text = (ROOT / readme).read_text(encoding="utf-8")
    for asset in assets:
        if asset not in text:
            problems.append(f"{readme}: Release-Datei nicht erklaert: {asset}")

version = re.search(r'versionName\s*=\s*"([0-9.]+)"', (ROOT / "app-mobile/build.gradle.kts").read_text(encoding="utf-8")).group(1)
if not re.search(rf"^## {re.escape(version)} ", (ROOT / "CHANGELOG.md").read_text(encoding="utf-8"), re.M):
    problems.append(f"CHANGELOG.md: kein Eintrag fuer {version}")

def outline(name):
    return [len(m) for m in re.findall(r"^(#{2,3}) ", (ROOT / name).read_text(encoding="utf-8"), re.M)]
de, en = outline("README.md"), outline("README.en.md")
if de != en:
    problems.append(f"README.md/README.en.md: unterschiedliche Gliederung (DE {len(de)} vs. EN {len(en)} Ueberschriften)")

if problems:
    print("Dokumentation nicht aktuell:")
    for p in problems:
        print(" -", p)
    sys.exit(1)
print(f"Dokumentation ok ({len(docs)} Dateien, Release-Dateien: {', '.join(assets)}, Version {version}).")
