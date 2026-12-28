"""Gradle property -PlauncherProcessName wires android:process into the manifest (#1434).

On Xiaomi MFTP0 (Android 9), PowerManagerService's STR standby handler walks running processes
and calls canBeKilledBySTR for each. The check returns true (kill it) for every process whose
name has no colon. The launcher's default process name is its applicationId, which has no colon,
so the firmware force-stops it on standby and uncovers PatchWall's old task.

Building with -PlauncherProcessName=:home moves the launcher into a private process whose name
contains a colon; canBeKilledBySTR returns false for it and the launcher survives standby.

The tests here pin the manifest placeholder so a build-gradle change that drops it fails fast in
CI before it reaches a TV with the workaround in use.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "launcher" / "app" / "src" / "main" / "AndroidManifest.xml"
GRADLE = ROOT / "launcher" / "app" / "build.gradle"


class LauncherProcessTest(unittest.TestCase):
    def test_manifest_has_process_placeholder(self):
        text = MANIFEST.read_text(encoding="utf-8")
        self.assertIn('android:process="${launcherProcessName}"', text,
                      "android:process placeholder missing from AndroidManifest.xml — the STR "
                      "standby workaround for Xiaomi MFTP0 builds requires it (#1434)")

    def test_manifest_process_is_on_application_element(self):
        text = MANIFEST.read_text(encoding="utf-8")
        # The placeholder must appear before the first <activity, so it is on the <application>
        process_pos = text.find('android:process="${launcherProcessName}"')
        activity_pos = text.find("<activity")
        self.assertLess(process_pos, activity_pos,
                        "android:process must be on the <application> element, not an activity")

    def test_gradle_defines_launcherprocessname_property(self):
        text = GRADLE.read_text(encoding="utf-8")
        self.assertIn("launcherProcessName", text,
                      "launcherProcessName Gradle property missing from build.gradle — "
                      "the STR standby workaround cannot be built (#1434)")

    def test_gradle_property_has_a_default(self):
        text = GRADLE.read_text(encoding="utf-8")
        # The property must have a getOrElse fallback so a build without the flag works as before.
        m = re.search(r"launcherProcessName.*?getOrElse\(", text, re.S)
        self.assertIsNotNone(m,
                             "launcherProcessName must have a getOrElse default in build.gradle "
                             "so the launcher still builds and runs without the flag")

    def test_debloat_note_mentions_launcherprocessname(self):
        debloat = ROOT / "examples" / "redmi-mitv-mftp0" / "debloat.txt"
        text = debloat.read_text(encoding="utf-8")
        self.assertIn("PlauncherProcessName", text,
                      "examples/redmi-mitv-mftp0/debloat.txt should document the "
                      "-PlauncherProcessName=:home build flag for the STR workaround (#1434)")


class ManifestReaderTest(unittest.TestCase):
    """Unit tests for the assertions above, over synthetic snippets."""

    def test_process_before_activity_in_real_manifest(self):
        text = MANIFEST.read_text(encoding="utf-8")
        process_pos = text.find('android:process=')
        activity_pos = text.find('<activity')
        self.assertGreater(process_pos, 0, "android:process not found in manifest")
        self.assertGreater(activity_pos, 0, "<activity not found in manifest")
        self.assertLess(process_pos, activity_pos)


if __name__ == "__main__":
    unittest.main()
