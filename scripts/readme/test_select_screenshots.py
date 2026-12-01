import tempfile
import unittest
from pathlib import Path

import select_screenshots as s


def paths(*names):
    return [Path("x") / n for n in names]


class SelectTest(unittest.TestCase):
    def test_matches_plain_and_qualified(self):
        self.assertTrue(s.matches("home_home_phone_dark", "home_home", "phone", "dark"))
        self.assertTrue(s.matches("home_home_w411dp-h891dp-xxhdpi_dark", "home_home", "phone", "dark"))
        self.assertFalse(s.matches("home_home_tablet_dark", "home_home", "phone", "dark"))
        self.assertFalse(s.matches("home_home_phone_light", "home_home", "phone", "dark"))

    def test_prefix_is_exact(self):
        self.assertFalse(s.matches("livetv_epg2_phone_dark", "livetv_epg", "phone", "dark"))

    def test_deviceless(self):
        self.assertTrue(s.matches("gallery_glass_dark", "gallery_glass", None, "dark"))
        self.assertFalse(s.matches("gallery_glass_phone_dark", "gallery_glass", None, "dark"))

    def test_select_reports_missing(self):
        found, missing = s.select(paths("home_home_phone_dark.png", "gallery_glass_light.png"))
        self.assertEqual(found["phone-home-dark"].name, "home_home_phone_dark.png")
        self.assertIn("gallery_glass_light.png", found["design-glass-light"].name)
        self.assertIn("phone-vod", missing)
        self.assertNotIn("phone-home-dark", missing)

    def test_widths(self):
        self.assertEqual(s.max_width("phone-home-dark"), 720)
        self.assertEqual(s.max_width("tv-home"), 1280)
        self.assertEqual(s.max_width("design-glass-dark"), 1280)

    def test_main_without_files_fails(self):
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(s.main(["--screenshots", d, "--out", d + "/o"]), 1)


if __name__ == "__main__":
    unittest.main()
