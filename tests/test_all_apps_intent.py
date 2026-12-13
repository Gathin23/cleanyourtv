"""MainActivity handles android.intent.action.ALL_APPS.

PatchWall and other OEM launchers send ALL_APPS to open the full app list. With the stock
launcher disabled, nothing handles it and the tile does nothing (#3508). The fix adds an
ALL_APPS intent-filter to MainActivity so the launcher receives it.

Run from the repository root: python3 -m unittest tests.test_all_apps_intent -v
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "launcher" / "app" / "src" / "main" / "AndroidManifest.xml"

ALL_APPS = "android.intent.action.ALL_APPS"
DEFAULT = "android.intent.category.DEFAULT"
HOME = "android.intent.category.HOME"

FILTER = re.compile(r"<intent-filter\b[^>]*>(.*?)</intent-filter>", re.S)
ACTION = re.compile(r'<action\s+android:name="([^"]+)"')
CATEGORY = re.compile(r'<category\s+android:name="([^"]+)"')


def main_activity_block(text):
    """The <activity android:name=".MainActivity"> block from the manifest."""
    start = text.find('<activity\n            android:name=".MainActivity"')
    if start < 0:
        start = text.find('<activity android:name=".MainActivity"')
    if start < 0:
        return ""
    end = text.find("</activity>", start)
    return text[start:end + len("</activity>")] if end > 0 else text[start:]


def intent_filters(block):
    """List of (actions, categories) tuples for every intent-filter in block."""
    result = []
    for body in FILTER.findall(block):
        actions = ACTION.findall(body)
        categories = CATEGORY.findall(body)
        result.append((actions, categories))
    return result


class AllAppsIntentTest(unittest.TestCase):
    def setUp(self):
        self.block = main_activity_block(MANIFEST.read_text(encoding="utf-8"))
        self.filters = intent_filters(self.block)

    def test_manifest_has_main_activity_block(self):
        self.assertTrue(self.block, "Could not find .MainActivity block in AndroidManifest.xml")

    def test_all_apps_filter_exists(self):
        all_apps_filters = [
            (actions, cats) for actions, cats in self.filters
            if ALL_APPS in actions
        ]
        self.assertTrue(
            all_apps_filters,
            f"MainActivity has no intent-filter for {ALL_APPS} — PatchWall's '...' tile does nothing (#3508)"
        )

    def test_all_apps_filter_has_default_category(self):
        for actions, cats in self.filters:
            if ALL_APPS in actions:
                self.assertIn(
                    DEFAULT, cats,
                    f"The {ALL_APPS} filter must include {DEFAULT} so the system can resolve it"
                )
                return
        self.fail(f"No {ALL_APPS} filter found")

    def test_all_apps_filter_is_separate_from_home_filter(self):
        for actions, cats in self.filters:
            if ALL_APPS in actions:
                self.assertNotIn(
                    HOME, cats,
                    f"The {ALL_APPS} filter must not declare HOME — that would affect Home resolution"
                )
                return
        self.fail(f"No {ALL_APPS} filter found")

    def test_home_filter_still_present(self):
        home_filters = [
            (actions, cats) for actions, cats in self.filters
            if HOME in cats
        ]
        self.assertTrue(home_filters, "MainActivity HOME filter missing — the launcher would not be Home")


class FilterReaderTest(unittest.TestCase):
    """The reader, against XML written here."""

    def test_reads_action_and_category_from_a_filter(self):
        xml = """<activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.ALL_APPS" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>"""
        block = main_activity_block(xml)
        filters = intent_filters(block)
        self.assertEqual(len(filters), 1)
        actions, cats = filters[0]
        self.assertIn("android.intent.action.ALL_APPS", actions)
        self.assertIn("android.intent.category.DEFAULT", cats)

    def test_two_filters_are_read_independently(self):
        xml = """<activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.HOME" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.ALL_APPS" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>"""
        block = main_activity_block(xml)
        filters = intent_filters(block)
        self.assertEqual(len(filters), 2)
        all_actions = [a for actions, _ in filters for a in actions]
        self.assertIn("android.intent.action.MAIN", all_actions)
        self.assertIn("android.intent.action.ALL_APPS", all_actions)
