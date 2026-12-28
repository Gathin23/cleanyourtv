"""`tools/manage.py set locale` refuses a language tag the launcher would drop.

themes/README.md gives `locale` as a language tag (`"vi"`, `"pt-BR"`, `"ar-EG-u-nu-latn"`), empty by default to
follow the TV, and the reader is LauncherLocale.parse():

    private static final Pattern TAG = Pattern.compile("[a-z]{2,3}(-[A-Za-z0-9]{1,8})*");
    if (tag == null || !TAG.matcher(tag.trim()).matches()) return null;

and wrap() leaves the TV's own language when parse() answers null. So `set locale VI` (a capitalised language),
`set locale vi_VN` (an underscore) or `set locale English` printed `locale = "VI"`, wrote the theme and pushed
it, while the launcher showed the TV's language: the string type check in value_as lets any text through, and
the key has no closed set of values, so nothing held the tag to the pattern the launcher reads.

The pattern is LauncherLocale.java's own (quoted above), which manage.LOCALE_TAG carries: the tests below hold
locale_problem() to it. Nothing here opens the Java file; the test that read TAG out of it was dropped on merge.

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

# Tags parse() keeps: it reads a lowercase language of two or three letters and 1-8 character subtags, and trims
# the value first.
GOOD = ("vi", "en", "pt-BR", "sr-Latn", "zh-Hans", "ar-EG-u-nu-latn", "  vi  ", "", "   ")

# Tags parse() answers null for - the value stays in config.json and the TV's language stays on screen.
BAD = ("VI", "Vi", "English", "vi_VN", "vi-", "-vi", "a", "abcd", "pt-BR-123456789", "pt--BR", "vi-VN-",
       "vi vi", "vi.", " viet", "vi\u00a0")


class SetLocaleTagTest(unittest.TestCase):
    """A theme folder of its own, and `set` driven the way main() does before anything reaches the TV."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.theme = Path(self.tmp.name) / "my-theme"
        self.theme.mkdir()
        self.config = self.theme / "config.json"
        patcher = mock.patch.object(manage, "run")
        self.push = patcher.start()
        self.push.return_value = 0
        self.addCleanup(patcher.stop)

    def set_key(self, key, value):
        """Runs set the way main() does; returns the refusal text, or None when the value was written."""
        try:
            with mock.patch("sys.stdout"):
                manage.cmd_set(key, value, str(self.theme))
        except SystemExit as stop:
            return str(stop.code)
        return None

    def written(self):
        return json.loads(self.config.read_text(encoding="utf-8")) if self.config.is_file() else None

    def test_a_tag_parse_answers_null_for_refuses_the_whole_edit(self):
        for value in BAD:
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.push.reset_mock()
                refusal = self.set_key("locale", value)
                self.assertIsNotNone(refusal, f"locale took {value!r}, which LauncherLocale.parse() answers null for")
                self.assertIn("locale", refusal)
                self.assertIn(repr(value), refusal, "the refusal should quote what was passed")
                self.assertIn("LauncherLocale.parse()", refusal)
                self.assertIn("Nothing was written or pushed", refusal)
                self.assertIsNone(self.written(), "a refused tag must not touch the theme")
                self.push.assert_not_called()

    def test_the_tags_parse_keeps_are_written_as_typed(self):
        for value in GOOD:
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key("locale", value), f"{value!r} is a tag parse() keeps")
                self.assertEqual(self.written(), {"locale": value})

    def test_the_refusal_names_the_shape_it_takes(self):
        refusal = self.set_key("locale", "VI")
        for word in ("language", "lowercase", "pt-BR", "ar-EG-u-nu-latn"):
            with self.subTest(word=word):
                self.assertIn(word, refusal)

    def test_a_lowercase_tag_is_taken_and_a_capitalised_one_refused(self):
        self.assertIsNone(manage.locale_problem("vi"))
        self.assertIsNotNone(manage.locale_problem("VI"))

    def test_every_shipped_locale_stays_writable(self):
        files = sorted(ROOT.glob("themes/*/config.json")) + sorted(ROOT.glob("examples/*/config.json")) \
            + sorted(ROOT.glob("examples/*/theme/config.json"))
        read = carrying = 0
        for path in files:
            try:
                config = json.loads(path.read_text(encoding="utf-8-sig"))
            except ValueError:
                continue
            if not isinstance(config, dict):
                continue
            read += 1
            value = config.get("locale")
            if value is None:
                continue
            carrying += 1
            with self.subTest(path=str(path)):
                self.assertIsNone(manage.locale_problem(value))
        self.assertGreaterEqual(read, 100, "the walk stopped reading the checkout's config.json files")
        self.assertGreaterEqual(carrying, 0)


if __name__ == "__main__":
    unittest.main()
