"""ProbeActivity must use an opaque theme and close after a delay, not right away.

stock_home_redirect's boot probe (HomeKeyService.probeAtBoot) only works when ProbeActivity hides
the stock launcher. A translucent probe never obscures the stock launcher's window, so its resume
fires no TYPE_WINDOW_STATE_CHANGED and the redirect never fires on firmware where launcherx stays
on screen (TCL G10, Google TV 12, #1546).

Run from the repository root: python3 -m unittest discover -s tests -v
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "launcher" / "app" / "src" / "main" / "AndroidManifest.xml"


def probe_activity_block(text):
    """Return the lines of the ProbeActivity <activity> element."""
    lines = text.splitlines()
    start = next((i for i, l in enumerate(lines) if ".ProbeActivity" in l), None)
    if start is None:
        return ""
    end = next((i for i in range(start, len(lines)) if lines[i].rstrip().endswith("/>")), start)
    return "\n".join(lines[start:end + 1])


class ProbeActivityThemeTest(unittest.TestCase):
    def setUp(self):
        self.text = MANIFEST.read_text(encoding="utf-8")
        self.block = probe_activity_block(self.text)

    def test_probe_activity_exists_in_manifest(self):
        self.assertIn(".ProbeActivity", self.text)

    def test_probe_activity_is_not_translucent(self):
        # A translucent theme does not hide the stock launcher's window, so the resume event never
        # fires on firmware like TCL G10 (Google TV 12) where launcherx stays visible (#1546).
        self.assertNotIn("Translucent", self.block,
                         "ProbeActivity must not use a translucent theme: it won't hide the stock "
                         "launcher on all firmware, so TYPE_WINDOW_STATE_CHANGED never fires")

    def test_probe_activity_is_opaque(self):
        self.assertIn("NoTitleBar.Fullscreen", self.block,
                      "ProbeActivity must use an opaque fullscreen theme so Android hides the stock "
                      "launcher before the probe closes and fires a window event (#1546)")

    def test_probe_activity_excludes_from_recents(self):
        self.assertIn('android:excludeFromRecents="true"', self.block)

    def test_probe_activity_has_no_history(self):
        self.assertIn('android:noHistory="true"', self.block)


class ProbeActivityDelayTest(unittest.TestCase):
    """ProbeActivity.java must schedule close via postDelayed, not post (immediate)."""

    def setUp(self):
        self.src = (ROOT / "launcher" / "app" / "src" / "main" / "java" /
                    "com" / "gathin" / "tvhome" / "ProbeActivity.java").read_text(encoding="utf-8")

    def test_uses_post_delayed_not_post(self):
        self.assertIn("postDelayed", self.src,
                      "ProbeActivity must use postDelayed to give Android time to hide the stock "
                      "launcher before closing (#1546)")
        self.assertNotIn("getDecorView().post(", self.src,
                         "ProbeActivity must not use an immediate post: Android has not hidden the "
                         "stock launcher yet when the callback fires (#1546)")

    def test_close_delay_constant_is_defined(self):
        self.assertIn("CLOSE_DELAY_MS", self.src)

    def test_close_delay_is_at_least_500ms(self):
        # Find the constant value. The reporter tested 600 ms on TCL G10.
        import re
        m = re.search(r"CLOSE_DELAY_MS\s*=\s*(\d+)", self.src)
        self.assertIsNotNone(m, "CLOSE_DELAY_MS must be defined as an integer constant")
        self.assertGreaterEqual(int(m.group(1)), 500,
                                "CLOSE_DELAY_MS should be at least 500 ms; reporter confirmed 600 ms "
                                "works on TCL G10 (#1546)")


if __name__ == "__main__":
    unittest.main()
