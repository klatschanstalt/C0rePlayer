#!/usr/bin/env python3
"""Erzeugt eine CycloneDX-1.6-SBOM aus dem Gradle-Export (scripts/sbom-deps.gradle.kts) und optional den nativen
Bibliotheken eines APK. SPDX entsteht daraus per `syft convert` (scripts/security-scan.sh).

Nutzung: sbom.py --deps <variante>-runtime.json [--apk <app.apk>] --version <app-version> --out <datei.cdx.json>
Desktop (Export-Variante "desktop", Gradle-Task :app-desktop:exportDesktopDependencies):
  sbom.py --deps desktop-runtime.json --version <v> --libmpv-script scripts/fetch-libmpv-windows.sh [--dll libmpv-2.dll] --out <datei>
  Native Komponenten: libmpv (Windows, mit SHA-256 des Archivs bzw. der DLL) und libmpv (Linux, Systemabhängigkeit, extern).
Nur Standardbibliothek; deterministisch (sortiert, Zeitstempel aus SOURCE_DATE_EPOCH falls gesetzt).
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import uuid
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import quote


def purl(group: str, name: str, version: str) -> str:
    return f"pkg:maven/{quote(group)}/{quote(name)}@{quote(version)}"


def native_components(apk: Path, ffmpeg_version: str | None):
    """Native .so-Dateien je ABI mit SHA-256. Herkunft ist im APK nicht maschinenlesbar hinterlegt; bekannte
    Bibliotheken werden über den Dateinamen zugeordnet, alle übrigen als Datei-Komponente mit Hash aufgeführt."""
    comps = []
    with zipfile.ZipFile(apk) as z:
        for info in sorted(z.infolist(), key=lambda i: i.filename):
            m = re.fullmatch(r"lib/([^/]+)/([^/]+\.so)", info.filename)
            if not m:
                continue
            abi, so = m.groups()
            data = z.read(info)
            comp = {
                "type": "file",
                "bom-ref": f"native:{abi}/{so}",
                "name": so,
                "hashes": [{"alg": "SHA-256", "content": hashlib.sha256(data).hexdigest()}],
                "properties": [
                    {"name": "c0re:abi", "value": abi},
                    {"name": "c0re:compressed", "value": str(info.compress_type != zipfile.ZIP_STORED).lower()},
                ],
            }
            if "ffmpeg" in so.lower() and ffmpeg_version:
                comp["description"] = f"FFmpeg-Audiodecoder (Media3-Erweiterung), FFmpeg {ffmpeg_version}, LGPL-2.1+"
                comp["properties"].append({"name": "c0re:upstream", "value": f"pkg:generic/ffmpeg@{ffmpeg_version}"})
            comps.append(comp)
    return comps


def desktop_native_components(script: Path, dll: Path | None):
    """libmpv für die Desktop-Pakete: Windows-Build (Archiv-Prüfsumme aus fetch-libmpv-windows.sh, optional DLL-Hash)
    und Linux als Systemabhängigkeit der Distribution (nicht ausgeliefert, daher ohne Hash)."""
    text = script.read_text(encoding="utf-8")
    file_m = re.search(r'^FILE="([^"]+)"', text, re.M)
    sha_m = re.search(r'^SHA256="([0-9a-f]{64})"', text, re.M)
    if not file_m or not sha_m:
        raise SystemExit(f"FEHLER: FILE/SHA256 nicht in {script} gefunden (Format geändert?)")
    rel_m = re.search(r'^RELEASE="([^"]+)"', text, re.M)
    build = re.search(r"libmpv-windows-lgpl-(v[0-9]+(?:\.[0-9]+)*)-(n[0-9]+(?:\.[0-9]+)*)", file_m.group(1))
    version = f"{build.group(1)}+ffmpeg-{build.group(2)}" if build else file_m.group(1)
    win = {
        "type": "library",
        "bom-ref": f"native:windows/libmpv@{version}",
        "name": "libmpv",
        "version": version,
        "description": "libmpv-2.dll (eigener LGPL-Build: mpv -Dgpl=false, FFmpeg ohne --enable-gpl, statisch gelinkt) "
                       "plus Laufzeit-DLLs, per JNA geladen; Windows-Pakete (MSI, ZIP)",
        "licenses": [{"license": {"id": "LGPL-2.1-or-later"}}],
        "externalReferences": [
            {"type": "vcs", "url": "https://github.com/mpv-player/mpv"},
            {"type": "vcs", "url": "https://git.ffmpeg.org/ffmpeg.git"},
            {"type": "build-meta", "url": "https://github.com/klatschanstalt/C0rePlayer/releases/tag/" + (rel_m.group(1) if rel_m else "")},
        ],
        "hashes": [{"alg": "SHA-256", "content": sha_m.group(1)}],
        "properties": [
            {"name": "c0re:artifact", "value": file_m.group(1)},
            {"name": "c0re:hash-subject", "value": "archive"},
        ],
    }
    comps = [win]
    if dll is not None and dll.is_file():
        comps.append({
            "type": "file",
            "bom-ref": "native:windows/libmpv-2.dll",
            "name": "libmpv-2.dll",
            "hashes": [{"alg": "SHA-256", "content": hashlib.sha256(dll.read_bytes()).hexdigest()}],
            "properties": [{"name": "c0re:upstream", "value": win["bom-ref"]}],
        })
    comps.append({
        "type": "library",
        "bom-ref": "native:linux/libmpv-system",
        "name": "libmpv",
        "description": "Systemabhängigkeit der Linux-Pakete (deb: libmpv2 | libmpv1, Arch: mpv); wird nicht ausgeliefert, Version und Lizenz stammen von der Distribution",
        "properties": [{"name": "c0re:external", "value": "true"}],
    })
    return comps


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--deps", required=True)
    ap.add_argument("--apk")
    ap.add_argument("--version", required=True)
    ap.add_argument("--ffmpeg-version")
    ap.add_argument("--libmpv-script", help="scripts/fetch-libmpv-windows.sh (nur Desktop)")
    ap.add_argument("--dll", help="extrahierte libmpv-2.dll für den Datei-Hash (optional, nur Desktop)")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    data = json.loads(Path(args.deps).read_text())
    variant = data["variant"]
    ref_of = {}
    components = []
    for c in data["components"]:
        if "group" not in c:
            continue
        ref = purl(c["group"], c["name"], c["version"])
        ref_of[c["id"]] = ref
        comp = {
            "type": "library",
            "bom-ref": ref,
            "group": c["group"],
            "name": c["name"],
            "version": c["version"],
            "purl": ref,
        }
        hashes = [{"alg": "SHA-256", "content": a["sha256"]} for a in c.get("artifacts", [])]
        if hashes:
            comp["hashes"] = hashes
            comp["properties"] = [{"name": "c0re:artifact", "value": a["file"]} for a in c["artifacts"]]
        components.append(comp)

    desktop = variant == "desktop"
    if desktop:
        app_ref = f"pkg:generic/c0replayer-desktop@{args.version}"
    else:
        app_ref = f"pkg:android/com.c0replayer.mobile@{args.version}?variant={variant}"
    project_refs = {c["id"] for c in data["components"] if "group" not in c}
    # Projektmodule (:core:*, :feature:*) gehören zur App: ihre Abhängigkeiten hängen am App-Knoten.
    deps_map: dict[str, set[str]] = {app_ref: set()}
    for c in data["components"]:
        src = app_ref if c["id"] in project_refs else ref_of.get(c["id"])
        if src is None:
            continue
        targets = deps_map.setdefault(src, set())
        for d in c["dependsOn"]:
            if d in ref_of:
                targets.add(ref_of[d])

    if desktop:
        if not args.libmpv_script:
            raise SystemExit("FEHLER: --libmpv-script ist für die Desktop-SBOM erforderlich")
        natives = desktop_native_components(Path(args.libmpv_script), Path(args.dll) if args.dll else None)
        components += natives
        deps_map[app_ref].update(n["bom-ref"] for n in natives)
    elif args.apk:
        natives = native_components(Path(args.apk), args.ffmpeg_version)
        components += natives
        deps_map[app_ref].update(n["bom-ref"] for n in natives)

    components.sort(key=lambda c: c["bom-ref"])
    epoch = os.environ.get("SOURCE_DATE_EPOCH")
    ts = datetime.fromtimestamp(int(epoch), timezone.utc) if epoch else datetime.now(timezone.utc).replace(microsecond=0)
    bom = {
        "bomFormat": "CycloneDX",
        "specVersion": "1.6",
        "serialNumber": f"urn:uuid:{uuid.uuid5(uuid.NAMESPACE_URL, app_ref + json.dumps(components, sort_keys=True))}",
        "version": 1,
        "metadata": {
            "timestamp": ts.isoformat().replace("+00:00", "Z"),
            "tools": {"components": [{"type": "application", "name": "c0re-sbom.py"}]},
            "component": {
                "type": "application",
                "bom-ref": app_ref,
                "name": "C0rePlayer",
                "version": args.version,
                "purl": app_ref,
                "properties": [{"name": "c0re:variant", "value": variant}],
            },
        },
        "components": components,
        "dependencies": [{"ref": k, "dependsOn": sorted(v)} for k, v in sorted(deps_map.items())],
    }
    Path(args.out).write_text(json.dumps(bom, indent=2) + "\n")
    libs = sum(1 for c in components if c["type"] == "library")
    print(f"{args.out}: {libs} Bibliotheken, {len(components) - libs} native Dateien ({variant})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
