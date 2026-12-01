import importlib.util
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "check_licenses", Path(__file__).resolve().parent.parent / "check-licenses.py")
cl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cl)

POM_APACHE = """<project xmlns="http://maven.apache.org/POM/4.0.0"><licenses><license>
<name>The Apache Software License, Version 2.0</name><url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>
</license></licenses></project>"""
POM_CHILD = """<project><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent></project>"""
POM_UNKNOWN = "<project><name>x</name></project>"

DEPS = """fossReleaseRuntimeClasspath
+--- androidx.core:core-ktx:1.13.0 -> 1.15.0
|    \\--- org.jetbrains.kotlin:kotlin-stdlib:2.0.0 (*)
+--- project :core:model
+--- androidx.compose:compose-bom:2024.01 -> 2025.01
\\--- com.squareup.okhttp3:okhttp -> 4.12.0
"""


def put(cache, g, a, v, xml):
    d = Path(cache) / g / a / v / "hash"
    d.mkdir(parents=True)
    (d / f"{a}-{v}.pom").write_text(xml)


class Tests(unittest.TestCase):
    def test_parse_deps(self):
        deps = cl.parse_deps(DEPS)
        self.assertIn(("androidx.core", "core-ktx", "1.15.0"), deps)
        self.assertIn(("com.squareup.okhttp3", "okhttp", "4.12.0"), deps)
        self.assertIn(("org.jetbrains.kotlin", "kotlin-stdlib", "2.0.0"), deps)
        self.assertFalse(any(g.startswith(":") or g == "project" for g, _, _ in deps))

    def test_normalize(self):
        self.assertEqual(cl.normalize("The Apache Software License, Version 2.0"), "Apache-2.0")
        self.assertEqual(cl.normalize("MIT License"), "MIT")
        self.assertEqual(cl.normalize("Eclipse Public License 1.0"), "EPL-1.0")
        self.assertEqual(cl.normalize("Eclipse Public License v2.0"), "EPL-2.0")
        self.assertEqual(cl.normalize("GNU Lesser General Public License v2.1"), "LGPL-2.1")
        self.assertEqual(cl.normalize("GPL2 w/ CPE", "classpath exception"), "GPL-2.0-with-classpath-exception")
        self.assertEqual(cl.normalize("", ""), "Unknown")

    def test_allowlist(self):
        allowed, exc = cl.parse_allowlist("MIT\n# c\n[exceptions]\na:b # Grund\n")
        self.assertEqual(allowed, {"MIT"})
        self.assertEqual(exc, {"a:b": "Grund"})

    def test_parent_chain_and_evaluate(self):
        with tempfile.TemporaryDirectory() as cache:
            put(cache, "g", "parent", "1", POM_APACHE)
            put(cache, "g", "child", "2", POM_CHILD)
            put(cache, "g", "unk", "1", POM_UNKNOWN)
            deps = [("g", "child", "2"), ("g", "unk", "1"), ("g", "missing", "1")]
            rows, errors = cl.evaluate(deps, cache, {"Apache-2.0"}, {})
            self.assertEqual(rows[0][2], "Apache-2.0")
            self.assertEqual(errors, 2)
            rows, errors = cl.evaluate(deps, cache, {"Apache-2.0"}, {"g:unk": "geprueft", "g:missing": "x"})
            self.assertEqual(errors, 0)


if __name__ == "__main__":
    unittest.main()
