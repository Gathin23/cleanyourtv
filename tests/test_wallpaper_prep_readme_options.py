"""README's option line for tools/wallpaper_prep.py names every flag the script takes.

The How-to step is where a person prepares a theme's photos, and its "Options:" line is the only
place they see what can be changed without running `--help`. --quality (the starting JPEG quality,
84 by default, 30 to 95) was added to the script and never to that line, so the one flag that trades
file size for sharpness was invisible to the reader the page is written for.

The flags and their defaults are read from the script's own parser, so a new option or a changed
default fails here until the line follows. Only the flags the parser defines are checked: the two
positional folders are shown in the command above the line, not in it.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import ast
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools" / "wallpaper_prep.py"
README = ROOT / "README.md"
OPTION = re.compile(r"`(--[a-z][a-z-]*) ([^`]+)`")


def parser_options():
    """{flag: default as README would print it} for every add_argument with a long flag."""
    tree = ast.parse(SCRIPT.read_text(encoding="utf-8"))
    found = {}
    for node in ast.walk(tree):
        if not (isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute)
                and node.func.attr == "add_argument"):
            continue
        flags = [a.value for a in node.args if isinstance(a, ast.Constant) and isinstance(a.value, str)]
        long = [f for f in flags if f.startswith("--")]
        if not long:
            continue
        default = None
        for kw in node.keywords:
            if kw.arg == "default":
                default = ast.literal_eval(kw.value)
        if isinstance(default, tuple):
            default = "x".join(str(v) for v in default)
        found[long[0]] = str(default)
    return found


def options_line():
    """The text of the "Options:" paragraph under "Prepare the photos"."""
    lines = README.read_text(encoding="utf-8").split("\n")
    start = next(i for i, line in enumerate(lines) if "Options: `--brightness" in line)
    collected = []
    for line in lines[start:]:
        collected.append(line)
        if not line.rstrip().endswith(",") and "Options:" not in line:
            break
    return "\n".join(collected)


class WallpaperPrepReadmeOptionsTest(unittest.TestCase):
    def test_every_flag_the_script_takes_is_on_the_options_line(self):
        listed = {flag for flag, _ in OPTION.findall(options_line())}
        self.assertTrue(listed, "README's Options line no longer lists any --flag")
        for flag in parser_options():
            with self.subTest(flag=flag):
                self.assertIn(flag, listed, f"README's Options line does not name {flag}")

    def test_each_flag_shows_the_default_the_script_uses(self):
        listed = dict(OPTION.findall(options_line()))
        for flag, default in parser_options().items():
            with self.subTest(flag=flag):
                self.assertIn(flag, listed)
                self.assertEqual(listed[flag], default,
                                 f"README gives {flag} a different default than tools/wallpaper_prep.py")

    def test_it_reads_the_script_it_guards(self):
        # A parser walk that matched nothing would pass the checks above for any README line.
        options = parser_options()
        self.assertIn("--quality", options)
        self.assertEqual(options["--quality"], "84")
        self.assertEqual(options["--size"], "1280x720")


if __name__ == "__main__":
    unittest.main()
