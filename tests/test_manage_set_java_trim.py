"""`tools/manage.py set` judges padding the way the launcher's readers trim it: java.lang.String.trim().

The launcher trims every value it reads with java.lang.String.trim(), which removes only the characters up to
U+0020. Python's str.strip() also removes U+00A0 and other Unicode spaces, so a half padded with a no-break space
read as trimmed to the validator while the readers kept the padding:

    // Config.moods(JSONObject)
    String name = names.optString(i, "").trim();          // Config.java:888
    if (ThemeFiles.collectionImage(name)) group.add(name);

    // Config.packageMap()
    String pkg = entry.substring(0, eq).trim(), value = entry.substring(eq + 1).trim();   // Config.java:951

    // InputSources.mapped()
    String value = mapping.substring(equals + 1).trim();  // InputSources.java:18
    try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return null; }

    // RemoteKeys.parseAppKeys()
    String key = parts[0].trim();                         // RemoteKeys.java:75

    // MainActivity.openSourcePanel()
    i.putExtra(extra.substring(0, eq).trim(),
            Integer.parseInt(extra.substring(eq + 1).trim()));   // MainActivity.java:3398-3399

so `{"morning": ["01.jpg\u00a0"]}` reached Config.moods() as a name whose picture ThemeFiles.collectionImage()
refuses (its Pattern cannot match the no-break space), `com.netflix.ninja\u00a0=Netflix` was looked up as a
package name no installed app has, `HW5=\u00a023` made Integer.parseInt() throw and the row answer null,
`control_center_command=\u00a0100` sent no extra at all, and `190:\u00a0com.google.android.youtube.tv` left
parseAppKeys() a target it could not open. set reported each value as written and the theme as pushed, and
nothing on the TV said which entry went dead.

Measured on 30b33f18 with a theme folder holding `wallpapers/01.jpg`, before this refusal existed:

    manage.py set wallpaper_moods '{"morning": ["01.jpg\u00a0"]}' --theme <folder>
    wallpaper_moods = {"morning": ["01.jpg\u00a0"]} in <folder>/config.json
    # Config.moods() drops the name: the group is empty and WallpaperMood.select() rotates the whole collection

The characters are not added to the list of refusals: a value padded with ASCII spaces or tabs is still taken and
kept as written, since Java's trim() removes that padding exactly as str.strip() does. The tests below hold both
halves of that line.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import manage  # noqa: E402

JAVA = ROOT / "launcher" / "app" / "src" / "main" / "java" / "com" / "gathin" / "tvhome"
NBSP = "\u00a0"


class ThemeSetCase(unittest.TestCase):
    """A theme folder of its own with one picture, and `set` driven the way main() does before the push."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.theme = Path(self.tmp.name) / "my-theme"
        (self.theme / "wallpapers").mkdir(parents=True)
        (self.theme / "wallpapers" / "01.jpg").write_bytes(b"picture")
        self.config = self.theme / "config.json"
        patcher = mock.patch.object(manage, "run")
        self.push = patcher.start()
        self.push.return_value = 0
        self.addCleanup(patcher.stop)

    def set_key(self, key, value):
        """Runs `set <key>` the way main() does; returns the refusal text, or None when the value was written."""
        try:
            with mock.patch("sys.stdout"):
                manage.cmd_set(key, value, str(self.theme))
        except SystemExit as stop:
            return str(stop.code)
        return None

    def refused(self, key, value, *expected):
        refusal = self.set_key(key, value)
        self.assertIsNotNone(refusal, f"{key} {value!r} was written, and the launcher cannot read it")
        for part in expected:
            self.assertIn(part, refusal)
        self.assertIn("Nothing was written or pushed.", refusal)
        self.assertEqual({}, self.written(), "a refused value must not touch the theme")
        self.push.assert_not_called()
        return refusal

    def written(self):
        if not self.config.is_file():
            return {}
        return json.loads(self.config.read_text(encoding="utf-8"))


class JavaTrimRuleTest(ThemeSetCase):

    def test_java_trim_stops_at_u0020(self):
        # The two halves of the rule: ASCII padding goes, a no-break space stays.
        self.assertEqual("abc", manage.java_trim(" \t\r\nabc "))
        self.assertEqual(NBSP + "abc" + NBSP, manage.java_trim(NBSP + "abc" + NBSP))
        self.assertEqual("", manage.java_trim(" \t"))

    def test_a_wallpaper_name_padded_with_a_no_break_space_is_refused(self):
        # ThemeFiles.collectionImage() matches a [A-Za-z0-9_.-]+ name, so the space Java's trim() keeps makes
        # the name a picture it refuses and the group falls back to the whole collection.
        for name in ("01.jpg" + NBSP, NBSP + "01.jpg"):
            with self.subTest(name=name):
                self.config.unlink(missing_ok=True)
                self.refused("wallpaper_moods", json.dumps({"morning": [name]}),
                             "wallpaper_moods", "01.jpg", "ThemeFiles.collectionImage() refuses")
        self.assertIsNone(self.set_key("wallpaper_moods", json.dumps({"morning": [" 01.jpg "]})))
        self.assertEqual({"morning": [" 01.jpg "]}, self.written()["wallpaper_moods"])

    def test_a_package_half_padded_with_a_no_break_space_is_refused(self):
        for key, entry in (("app_labels", "com.netflix.ninja" + NBSP + "=Netflix"),
                           ("app_banners", "com.netflix.ninja" + NBSP + "=banner_tv"),
                           ("launch_actions", "com.netflix.ninja" + NBSP + "=view:bbox://live")):
            with self.subTest(key=key, entry=entry):
                self.config.unlink(missing_ok=True)
                self.refused(key, json.dumps([entry]), key, "is not a package name")
        self.assertIsNone(self.set_key("app_labels", json.dumps([" com.netflix.ninja = Netflix "])))
        self.assertEqual(["com.netflix.ninja = Netflix"], self.written()["app_labels"])

    def test_a_banner_name_padded_with_a_no_break_space_is_refused(self):
        # bundledBanner() checks startsWith("banner_") on the value packageMap() trimmed, so the kept
        # no-break space makes the name one it answers null for.
        self.refused("app_banners", json.dumps(["com.netflix.ninja=" + NBSP + "banner_tv"]),
                     "app_banners", "does not start with `banner_`")
        self.assertIsNone(self.set_key("app_banners", json.dumps([" com.cvte.tv.setting = banner_tv "])))
        self.assertEqual(["com.cvte.tv.setting = banner_tv"], self.written()["app_banners"])

    def test_an_input_source_padded_with_a_no_break_space_is_refused(self):
        # mapped() trims both halves with Java's rule: the right half throws in Integer.parseInt() and answers
        # null, and the left half equals no input id's last part.
        self.refused("input_sources", json.dumps(["HW5=" + NBSP + "23"]),
                     "input_sources", "answers null", "row is not mapped")
        self.config.unlink(missing_ok=True)
        self.refused("input_sources", json.dumps(["HW5" + NBSP + "=23"]),
                     "input_sources", "matches no input")
        self.assertIsNone(self.set_key("input_sources", json.dumps([" HW5 = 23 "])))
        self.assertEqual(["HW5 = 23"], self.written()["input_sources"])

    def test_a_source_panel_extra_padded_with_a_no_break_space_is_refused(self):
        self.refused("source_panel_extra", "control_center_command=" + NBSP + "100",
                     "source_panel_extra", "sends no extra at all")
        self.config.unlink(missing_ok=True)
        # The name would reach putExtra() with the kept space, so the panel would not find its extra.
        self.refused("source_panel_extra", NBSP + "control_center_command=100",
                     "source_panel_extra", "Java's trim() keeps", "instead of the name written")
        self.assertIsNone(self.set_key("source_panel_extra", " control_center_command = 100 "))
        self.assertEqual(" control_center_command = 100 ", self.written()["source_panel_extra"])

    def test_an_app_key_padded_with_a_no_break_space_is_refused(self):
        # RemoteKeys trims each part with Java's rule; the kept space makes the key unreadable or the target
        # a package no activity answers.
        for entry in ("190:" + NBSP + "com.google.android.youtube.tv",
                      "hold:" + NBSP + "190:com.google.android.youtube.tv",
                      "scan:" + NBSP + "490:com.google.android.youtube.tv"):
            with self.subTest(entry=entry):
                self.config.unlink(missing_ok=True)
                self.refused("app_keys", json.dumps([entry]), "app_keys")
        self.assertIsNone(self.set_key("app_keys", json.dumps([" 190:com.google.android.youtube.tv "])))
        self.assertEqual(["190:com.google.android.youtube.tv"], self.written()["app_keys"])


class ReadersTest(unittest.TestCase):
    """The launcher's readers trim with Java's rule, which is why the padding above is not padding to them."""

    def test_the_readers_trim_with_java_trim(self):
        checks = (
            ("Config.java", 'String name = names.optString(i, "").trim();'),
            ("Config.java", "String pkg = entry.substring(0, eq).trim(), "
                            "value = entry.substring(eq + 1).trim();"),
            ("InputSources.java", "String value = mapping.substring(equals + 1).trim();"),
            ("InputSources.java", "mapping.substring(0, equals).trim().equals(input)"),
            ("RemoteKeys.java", "String key = parts[0].trim();"),
            ("MainActivity.java", "i.putExtra(extra.substring(0, eq).trim(),"),
            ("MainActivity.java", "Integer.parseInt(extra.substring(eq + 1).trim())"),
        )
        for filename, line in checks:
            with self.subTest(file=filename, line=line):
                text = (JAVA / filename).read_text(encoding="utf-8")
                self.assertIn(line, text, f"{filename} no longer trims with Java's rule: {line}")
        self.assertTrue((JAVA / "ThemeFiles.java").is_file())


if __name__ == "__main__":
    unittest.main()
