"""`tools/manage.py set` refuses a value holding a lone UTF-16 surrogate instead of a traceback.

A JSON string may spell half a surrogate pair as a `\\uXXXX` escape: `"\\ud800"` is valid JSON and Python's
json.loads() accepts it, returning a str holding the code point U+D800 on its own. The theme's config.json is
written as UTF-8 with ensure_ascii=False, and UTF-8 has no encoding for a lone surrogate, so the value never
reached the file:

    manage.py set greeting_name '"\\ud800"' --theme <folder>
    Traceback (most recent call last):
      ...
      File ".../tools/manage.py", line 1545, in cmd_set
        size = len(text.replace("\\n", os.linesep).encode("utf-8"))
    UnicodeEncodeError: 'utf-8' codec can't encode character '\\ud800' in position ...: surrogates not allowed
    exit 1

and `festival` / `seasonal_skin` crashed one check earlier, in Festival.parse()'s 40-character count:

    java_trim(value).lower().encode("utf-16-le")
    UnicodeEncodeError: 'utf-16-le' codec can't encode character '\\ud800' in position 0: surrogates not allowed

Every other refusal of a value `set` cannot write is one sentence naming the key and `Nothing was written or
pushed.`, and the launcher reads config.json as UTF-8 as well, so there is no byte sequence it could have kept
either. value_as() now refuses a decoded value carrying such a code point - the string itself, or a string in
a list or object, key included - and the UTF-16 length count answers the one unit Java's String.length() would
count for it rather than throwing before the refusal. A paired escape (`"\\ud83d\\ude00"`) decodes to one
astral character and is kept as written, as before.

The tests drive `set` the way main() does and take the blame measure from the code under test: each refused
value must leave the theme folder untouched and call no push.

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

LONE_HIGH = "\ud800"
LONE_LOW = "\udc00"
GRINNING = "\U0001f600"


class ThemeSetCase(unittest.TestCase):
    """A theme folder of its own and `set` driven the way main() does before the push."""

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
        self.assertIsNotNone(refusal, f"{key} {value!r} was written, and config.json cannot hold it")
        for part in expected:
            self.assertIn(part, refusal)
        self.assertIn("Nothing was written or pushed.", refusal)
        self.assertNotIn("Traceback", refusal)
        self.assertEqual({}, self.written(), "a refused value must not touch the theme")
        self.push.assert_not_called()
        return refusal

    def written(self):
        if not self.config.is_file():
            return {}
        return json.loads(self.config.read_text(encoding="utf-8"))


class LoneSurrogateRuleTest(ThemeSetCase):

    def test_the_helper_finds_a_lone_surrogate_anywhere_in_the_value(self):
        for value, expected in ((LONE_HIGH, LONE_HIGH), (LONE_LOW, LONE_LOW),
                                (["a", GRINNING, LONE_HIGH], LONE_HIGH),
                                ({"morning": ["01.jpg", LONE_LOW]}, LONE_LOW),
                                ({LONE_HIGH: []}, LONE_HIGH)):
            with self.subTest(value=value):
                self.assertEqual(expected, manage.lone_surrogate(value))
        for value in ("plain", GRINNING, [GRINNING, "01.jpg"], {"morning": [GRINNING]}, 3, True, None):
            with self.subTest(value=value):
                self.assertIsNone(manage.lone_surrogate(value))

    def test_a_string_value_with_a_lone_surrogate_is_refused(self):
        for key in ("greeting_name", "live_tv_input_id", "input_uri_scheme"):
            for bad, named in ((LONE_HIGH, "U+D800"), (LONE_LOW, "U+DC00")):
                with self.subTest(key=key, bad=named):
                    self.config.unlink(missing_ok=True)
                    self.refused(key, json.dumps(bad), key, "lone surrogate", named,
                                 "config.json is written as UTF-8")

    def test_a_list_or_object_value_with_a_lone_surrogate_is_refused(self):
        for key, value in (("hidden_apps", json.dumps(["com.netflix.ninja", LONE_HIGH])),
                           ("dock_apps", json.dumps([LONE_LOW])),
                           ("wallpaper_moods", json.dumps({"morning": ["01.jpg", LONE_HIGH]})),
                           ("wallpaper_moods", json.dumps({LONE_LOW: ["01.jpg"]}))):
            with self.subTest(key=key, value=value):
                self.config.unlink(missing_ok=True)
                self.refused(key, value, key, "lone surrogate", "Nothing was written or pushed.")

    def test_a_festival_name_with_a_lone_surrogate_is_refused_as_one_not_as_too_long(self):
        # Before this refusal the 40-character count encoded the value as UTF-16 and raised there.
        for key in ("festival", "seasonal_skin"):
            with self.subTest(key=key):
                self.config.unlink(missing_ok=True)
                refusal = self.refused(key, json.dumps(LONE_HIGH), key, "lone surrogate", "U+D800")
                self.assertNotIn("at most 40 characters", refusal)

    def test_a_paired_escape_is_one_character_and_is_kept(self):
        # JSON's own paired escape, and the character itself, are what a theme writes; neither is a lone
        # surrogate, and Festival.parse()'s count sees two UTF-16 units for the one astral character.
        for value in (json.dumps(GRINNING), GRINNING):
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key("greeting_name", value))
                self.assertEqual(GRINNING, self.written()["greeting_name"])
                self.assertIsNone(self.set_key("festival", value))
                self.assertEqual(GRINNING, self.written()["festival"])
                self.config.read_text(encoding="utf-8")   # the file is UTF-8, as the launcher reads it

    def test_a_lone_surrogate_in_an_existing_config_is_refused(self):
        # A valid edit can still leave an unencodable string from an earlier manual edit.
        for original in (b'{"greeting_name":"\\ud800"}\n',
                         b'{"app_labels":["com.example.app=\\udc00"]}\n',
                         b'{"unknown":{"\\ud800":1}}\n'):
            with self.subTest(original=original):
                self.config.write_bytes(original)
                refusal = self.set_key("dock_apps", '["com.example.player"]')
                self.assertIn(str(self.config), refusal)
                self.assertIn("lone surrogate", refusal)
                self.assertIn("Nothing was written or pushed.", refusal)
                self.assertEqual(original, self.config.read_bytes())
                self.push.assert_not_called()

    def test_a_valid_replacement_can_repair_the_existing_config(self):
        self.config.write_bytes(b'{"greeting_name":"\\ud800","columns":4}\n')
        self.assertIsNone(self.set_key("greeting_name", "Hello"))
        self.assertEqual({"greeting_name": "Hello", "columns": 4}, self.written())
        self.push.assert_called_once()

    def test_an_existing_paired_escape_is_preserved(self):
        self.config.write_bytes(b'{"greeting_name":"\\ud83d\\ude00"}\n')
        self.assertIsNone(self.set_key("dock_apps", '["com.example.player"]'))
        self.assertEqual({"greeting_name": GRINNING, "dock_apps": ["com.example.player"]}, self.written())
        self.push.assert_called_once()

    def test_a_festival_name_of_forty_astral_characters_is_still_too_long(self):
        # 40 grinning faces are 80 UTF-16 units, the count Festival.parse()'s length() makes.
        refusal = self.set_key("festival", json.dumps(GRINNING * 40))
        self.assertIsNotNone(refusal)
        self.assertIn("at most 40 characters", refusal)
        self.assertIsNone(self.set_key("festival", json.dumps(GRINNING * 20)))
        self.assertEqual(GRINNING * 20, self.written()["festival"])


if __name__ == "__main__":
    unittest.main()
