import unittest
from pathlib import Path

import render_assets as r


class ClassifyTest(unittest.TestCase):
    def test_phone(self):
        self.assertEqual(r.classify("home_home_w411dp-h891dp-xxhdpi_light.png"),
                         ("phone", "home_home", "light"))

    def test_tv_and_tablet(self):
        self.assertEqual(r.classify("livetv_epg_w960dp-h540dp-television-xhdpi_dark.png")[0], "tv")
        self.assertEqual(r.classify("vod_browser_w1280dp-h800dp-xhdpi_dark.png")[0], "tablet")

    def test_excluded(self):
        self.assertIsNone(r.classify("home_error_w411dp-h891dp-xxhdpi_light.png"))
        self.assertIsNone(r.classify("other_w411dp_light.png"))
        self.assertEqual(r.classify("home_home_phone_dark.png")[0], "phone")
        self.assertEqual(r.classify("livetv_epg_tv_light.png")[0], "tv")
        self.assertEqual(r.classify("vod_browser_tablet_dark.png")[0], "tablet")

    def test_select_limit(self):
        files = [Path("%s_w411dp_%s.png" % (s, t)) for s in r.WANTED for t in ("light", "dark")]
        self.assertLessEqual(len(r.select(files, max_phone=8)["phone"]), 8)


if __name__ == "__main__":
    unittest.main()
