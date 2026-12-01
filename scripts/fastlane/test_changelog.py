import tempfile
import unittest
from pathlib import Path

import changelog

SAMPLE = """# Changelog

## 2.0.0 - 2026-01-01 Titel
### Neu
- Eins mit `code` und [Link](https://x.example.invalid)
- Zwei

## 1.0.0
- Alt
"""


class ChangelogTest(unittest.TestCase):
    def test_extract_and_plain(self):
        out = changelog.build(SAMPLE, "2.0.0")
        self.assertIn("• Eins mit code und Link", out)
        self.assertNotIn("Alt", out)
        self.assertNotIn("#", out)

    def test_missing_version(self):
        with self.assertRaises(ValueError):
            changelog.build(SAMPLE, "9.9.9")

    def test_limit(self):
        big = "## 3.0.0\n" + "\n".join("- " + "wort " * 30 for _ in range(20)) + "\n"
        out = changelog.build(big, "3.0.0")
        self.assertLessEqual(len(out.rstrip("\n")), changelog.MAX_LEN)

    def test_main_writes(self):
        with tempfile.TemporaryDirectory() as d:
            src = Path(d) / "C.md"
            src.write_text(SAMPLE, encoding="utf-8")
            out = Path(d) / "out"
            changelog.main(["2.0.0", "3", "--changelog", str(src), "--out", str(out)])
            self.assertTrue((out / "3.txt").exists())


if __name__ == "__main__":
    unittest.main()
