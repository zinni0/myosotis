#!/usr/bin/env python3
"""Prüft scripts/icon.py und die eingecheckten Grafiken. Läuft als Teil von "make check"."""

import math
import re
import sys
import unittest
from pathlib import Path

sys.dont_write_bytecode = True

import icon  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
PATH_DATA = re.compile(r'android:pathData="([^"]*)"')
RUN = re.compile(r"M(\d+),(\d+)h(\d+)v1")


def covered(svg_paths):
    return {(int(x) + i, int(y)) for data in svg_paths for x, y, length in RUN.findall(data) for i in range(int(length))}


class IconTest(unittest.TestCase):
    def setUp(self):
        self.pixels, self.width, self.height = icon.render()
        self.files = icon.files()

    def content(self, name):
        return next(content for path, content in self.files.items() if path.endswith(name))

    def test_the_committed_files_are_up_to_date(self):
        for path, content in self.files.items():
            self.assertEqual(content, (ROOT / path).read_text(encoding="utf-8"), f"{path} ist veraltet: make icon")

    def test_every_graphic_covers_every_pixel(self):
        for name in ("sprig.xml", "ic_launcher_foreground.xml", "ic_launcher_monochrome.xml"):
            self.assertEqual(set(self.pixels), covered(PATH_DATA.findall(self.content(name))), name)

    def test_no_path_is_longer_than_lint_allows(self):
        for path, content in self.files.items():
            for data in PATH_DATA.findall(content):
                self.assertLessEqual(len(data), icon.PATH_LIMIT, path)

    def test_the_icon_stays_in_the_safe_zone(self):
        scale, x, y = icon.placement(self.pixels)
        for px, py in self.pixels:
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
                distance = math.hypot(x + (px + dx) * scale - 54, y + (py + dy) * scale - 54)
                self.assertLessEqual(distance, 33)

    def test_the_monochrome_icon_has_a_single_color(self):
        colors = set(re.findall(r'fillColor="(#\w+)"', self.content("ic_launcher_monochrome.xml")))
        self.assertEqual({"#FFFFFFFF"}, colors)

    def test_only_the_header_has_a_blue_ring(self):
        ring = '"#FF%02X%02X%02X"' % icon.RING
        self.assertNotIn(ring, self.content("sprig.xml"))
        self.assertIn(ring, self.content("ic_launcher_foreground.xml"))


if __name__ == "__main__":
    unittest.main()
