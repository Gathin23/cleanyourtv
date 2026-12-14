"""live_tv_component must be declared in config.xml so themes can override it.

On KTC m7332 boards (MStar, Android 9, hotel mode) the physical remote sends no keys after
boot until com.ktc.tvplayer/.activity.RootActivity has run once. live_tv_component lets a
theme set an explicit activity when live_tv_package has no leanback entry and no action (#3287).

Run from the repository root: python3 -m unittest discover -s tests -v
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CONFIG_XML = ROOT / "launcher" / "app" / "src" / "main" / "res" / "values" / "config.xml"
THEMES_README = ROOT / "themes" / "README.md"


class LiveTvComponentConfigTest(unittest.TestCase):
    def setUp(self):
        self.xml = CONFIG_XML.read_text(encoding="utf-8")

    def test_live_tv_component_key_in_config_xml(self):
        self.assertIn('name="live_tv_component"', self.xml,
                      "config.xml must declare <string name=\"live_tv_component\"> so themes can "
                      "override it with live_tv_component (KTC m7332 fix, #3287)")

    def test_live_tv_component_default_is_empty(self):
        import re
        m = re.search(r'name="live_tv_component"[^>]*>(.*?)</string>', self.xml)
        self.assertIsNotNone(m, "live_tv_component entry not found in config.xml")
        self.assertEqual("", m.group(1).strip(),
                         "live_tv_component default must be empty (off by default)")

    def test_live_tv_component_is_not_translatable(self):
        import re
        m = re.search(r'(<string[^>]*name="live_tv_component"[^>]*>)', self.xml)
        self.assertIsNotNone(m)
        tag = m.group(1)
        self.assertIn('translatable="false"', tag,
                      "live_tv_component must be translatable=\"false\" like other live_tv_* strings")


class LiveTvComponentThemeReadmeTest(unittest.TestCase):
    def setUp(self):
        self.readme = THEMES_README.read_text(encoding="utf-8")

    def test_live_tv_component_in_themes_readme(self):
        self.assertIn("live_tv_component", self.readme,
                      "themes/README.md must document the live_tv_component key")

    def test_live_tv_component_row_mentions_package_constraint(self):
        # The package-must-match constraint is load-bearing: a misconfigured component should be
        # silently ignored, not crash.
        import re
        # Find the live_tv_component row in the README table.
        m = re.search(r'\|\s*`live_tv_component`.*', self.readme)
        self.assertIsNotNone(m, "live_tv_component row not found in themes/README.md")
        row = m.group(0)
        self.assertIn("live_tv_package", row,
                      "themes/README.md live_tv_component row must mention the live_tv_package "
                      "constraint so contributors know mismatched packages are ignored")


if __name__ == "__main__":
    unittest.main()
