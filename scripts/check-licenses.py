#!/usr/bin/env python3
"""Prueft die Lizenzen der aufgeloesten Release-Runtime-Abhaengigkeiten gegen eine Allowlist.

Aufruf: check-licenses.py DEPS_TXT ALLOWLIST OUT_MD [GRADLE_CACHE_DIR]
DEPS_TXT: Ausgabe von `gradlew :app-mobile:dependencies --configuration releaseRuntimeClasspath -q`.
Exit 1 bei nicht erlaubter/unbekannter Lizenz (ohne Ausnahme) oder fehlendem POM.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

COORD = re.compile(r"(?<![\w.:\-])([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+)(?::([^\s>:]+))?(?: -> ([^\s]+))?")

# (Regex auf Name+URL, SPDX-Kennung); Reihenfolge = Prioritaet.
SPDX_RULES = [
    (r"apache.*(2\.0|license, version 2|v2)|apache-2|www\.apache\.org/licenses/license-2\.0", "Apache-2.0"),
    (r"\bmit\b|opensource\.org/licenses/mit", "MIT"),
    (r"0bsd|zero-clause", "0BSD"),
    (r"bsd.*2.clause|simplified bsd|freebsd", "BSD-2-Clause"),
    (r"bsd.*3.clause|new bsd|revised bsd|\bbsd\b|opensource\.org/licenses/bsd", "BSD-3-Clause"),
    (r"eclipse public license.*(v ?|version |)2\.0|epl-2\.0|epl 2\.0|eclipse\.org/legal/epl-2\.0", "EPL-2.0"),
    (r"eclipse public license.*(1\.0)|epl-1\.0|epl 1\.0|eclipse\.org/legal/epl-v10", "EPL-1.0"),
    (r"classpath exception", "GPL-2.0-with-classpath-exception"),
    (r"lesser general public license.*2\.1|lgpl.?2\.1", "LGPL-2.1"),
    (r"mozilla public license.*2|mpl.?2\.0", "MPL-2.0"),
    (r"unicode", "Unicode"),
    (r"cc0|creative commons zero|public domain", "CC0-1.0"),
    (r"general public license|\bgpl", "GPL"),
    (r"proprietary|commercial|android software development kit license", "Proprietary"),
]


def parse_deps(text):
    """Liefert sortierte Menge (group, artifact, version) aus Gradle-Dependency-Baum."""
    result = set()
    for line in text.splitlines():
        if "project :" in line or not line.strip():
            continue
        for m in COORD.finditer(line):
            group, artifact, declared, resolved = m.groups()
            version = resolved or declared
            if not version or version.startswith("{") or version == "FAILED":
                continue
            if not re.match(r"^[0-9A-Za-z]", version):
                continue
            result.add((group, artifact, version))
    return sorted(result)


def _strip(tag):
    return tag.rsplit("}", 1)[-1]


def parse_pom(xml_text):
    """Liefert (lizenzen[(name,url)], parent(group,artifact,version)|None, properties)."""
    root = ET.fromstring(xml_text)
    licenses, parent, props = [], None, {}
    for child in root:
        tag = _strip(child.tag)
        if tag == "licenses":
            for lic in child:
                d = {_strip(c.tag): (c.text or "").strip() for c in lic}
                licenses.append((d.get("name", ""), d.get("url", "")))
        elif tag == "parent":
            d = {_strip(c.tag): (c.text or "").strip() for c in child}
            parent = (d.get("groupId", ""), d.get("artifactId", ""), d.get("version", ""))
        elif tag == "properties":
            props = {_strip(c.tag): (c.text or "").strip() for c in child}
        elif tag in ("groupId", "version"):
            props["project." + tag.replace("groupId", "groupId")] = (child.text or "").strip()
    return licenses, parent, props


def normalize(name, url=""):
    hay = f"{name} {url}".lower().strip()
    if not hay:
        return "Unknown"
    for pattern, spdx in SPDX_RULES:
        if re.search(pattern, hay):
            return spdx
    return "Unknown"


def find_pom(cache, group, artifact, version):
    base = Path(cache) / group / artifact / version
    if not base.is_dir():
        return None
    poms = sorted(base.glob("*/*.pom"))
    return poms[0] if poms else None


def resolve_licenses(cache, group, artifact, version, depth=0):
    """Lizenzen aus POM, bei Fehlen ueber die Parent-Kette. Gibt (spdx_set, status)."""
    pom = find_pom(cache, group, artifact, version)
    if pom is None:
        return None
    licenses, parent, _ = parse_pom(pom.read_text(encoding="utf-8", errors="replace"))
    if licenses:
        return sorted({normalize(n, u) for n, u in licenses})
    if parent and depth < 8 and parent[0] and parent[2]:
        return resolve_licenses(cache, parent[0], parent[1], parent[2], depth + 1)
    return []


def parse_allowlist(text):
    """Abschnitte: Zeilen bis `[exceptions]` = erlaubte SPDX; danach `group:artifact # Begruendung`."""
    allowed, exceptions, in_exc = set(), {}, False
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.lower() == "[exceptions]":
            in_exc = True
            continue
        if in_exc:
            key, _, reason = line.partition("#")
            exceptions[key.strip()] = reason.strip()
        else:
            allowed.add(line.split("#")[0].strip())
    return allowed, exceptions


def evaluate(deps, cache, allowed, exceptions):
    """Liefert (zeilen[(ga, version, lizenz, status)], fehlerzahl)."""
    rows, errors = [], 0
    for group, artifact, version in deps:
        ga = f"{group}:{artifact}"
        lic = resolve_licenses(cache, group, artifact, version)
        if lic is None:
            text, ok = "POM nicht gefunden", False
        elif not lic:
            text, ok = "Unknown", False
        else:
            text = " / ".join(lic)
            # Dual-Lizenz: eine erlaubte Option genuegt.
            ok = any(x in allowed for x in lic)
        if ok:
            status = "ok"
        elif ga in exceptions:
            status = "Ausnahme: " + exceptions[ga]
        else:
            status, errors = "FEHLER", errors + 1
        rows.append((ga, version, text, status))
    return rows, errors


def render(rows, errors):
    out = ["# Lizenzen Release-Runtime-Classpath", "",
           f"{len(rows)} Artefakte, {errors} Verstoesse.", "",
           "| Artefakt | Version | Lizenz | Status |", "|---|---|---|---|"]
    out += [f"| {a} | {v} | {l} | {s} |" for a, v, l, s in rows]
    return "\n".join(out) + "\n"


def main(argv):
    if len(argv) < 4:
        print(__doc__)
        return 2
    deps_txt, allow, out_md = argv[1:4]
    cache = argv[4] if len(argv) > 4 else os.path.join(
        os.environ.get("GRADLE_USER_HOME", os.path.expanduser("~/.gradle")), "caches/modules-2/files-2.1")
    if not Path(cache).is_dir():
        print(f"Warnung: Cache-Verzeichnis nicht vorhanden: {cache}", file=sys.stderr)
    deps = parse_deps(Path(deps_txt).read_text(encoding="utf-8"))
    if not deps:
        print("Keine Abhaengigkeiten erkannt")
        return 1
    allowed, exceptions = parse_allowlist(Path(allow).read_text(encoding="utf-8"))
    rows, errors = evaluate(deps, cache, allowed, exceptions)
    md = render(rows, errors)
    Path(out_md).write_text(md, encoding="utf-8")
    print(md)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
