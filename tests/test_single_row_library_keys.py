"""In single_row mode the App library pill is the row's end: Left (Right in RTL) returns to the last tile, Up leaves for the top bar (#5425)."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "launcher/app/src/main/java/com/gathin/tvhome"


class SingleRowLibraryKeysTest(unittest.TestCase):
    def setUp(self):
        self.adapter = (JAVA / "AppAdapter.java").read_text()
        self.activity = (JAVA / "MainActivity.java").read_text()

    def test_library_pill_passes_left_and_right_to_the_listener(self):
        listener = self.adapter.split("void onLibraryUp();", 1)[1].split("}", 1)[0]
        self.assertIn("void onLibrarySideways(int keyCode);", listener)
        pill = self.adapter.split("btnLibrary", 1)[1]
        self.assertIn("listener.onLibrarySideways(key)", pill)
        self.assertIn("key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT", pill)

    def test_single_row_backward_key_focuses_the_last_tile(self):
        method = self.activity.split("@Override public void onLibrarySideways(int keyCode)", 1)[1].split("\n    }", 1)[0]
        self.assertIn("if (!singleRow || adapter.appCount() == 0) return;", method)
        self.assertIn("rtlAppGrid ? keyCode == KeyEvent.KEYCODE_DPAD_LEFT : keyCode == KeyEvent.KEYCODE_DPAD_RIGHT", method)
        self.assertIn("if (!forward) focusTile(adapter.appCount() - 1);", method)

    def test_single_row_up_leaves_for_the_top_bar(self):
        method = self.activity.split("@Override public void onLibraryUp()", 1)[1].split("\n    }", 1)[0]
        self.assertIn("if (adapter.appCount() == 0 || singleRow) { firstTopButton().requestFocus(); return; }", method)
        self.assertLess(method.index("singleRow"), method.index("lastRow"))


if __name__ == "__main__":
    unittest.main()
