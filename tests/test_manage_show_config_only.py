"""`manage.py show` never hands out a `set` command for a key `set` refuses.

A switch whose Keys-table type names `config.xml` only - `icon_tiles`, `settings_key_scancodes` and
`settings_fallback_components` - is read by the launcher out of `R.array.*`/`config.xml` and never from a
theme's `config.json`, and tools/manage.py's set refuses it before it writes anything ("... is only read
from config.xml, not from a theme, so a theme push cannot set it", exit 1). show printed the same
`manage.py set <key> <value> --theme <your theme folder>` line for those keys as for every other switch,
so the one command the tool named for them could only end in a refusal. docs/switches.md is where the
reader is told what to do instead: write the list into
`launcher/app/src/main/res/values/config.xml` before the build.

The tests here hold both halves together: every key whose `set` is refused for that reason is shown the
file to write instead of a command, and every key `set` does take still gets the command.

No TV: this is the offline half of tools/manage.py.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import contextlib
import io
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import manage  # noqa: E402

CONFIG_XML = "launcher/app/src/main/res/values/config.xml"


def show(key):
    """What `show <key>` prints, as one string."""
    out = io.StringIO()
    with contextlib.redirect_stdout(out):
        assert manage.main(["show", key]) == 0
    return out.getvalue()


def instruction(text):
    """The one line `show` labels `set`, or "" when it printed none."""
    lines = [line.split(":", 1)[1].strip() for line in text.splitlines()
             if line.strip().startswith("set:")]
    return lines[0] if lines else ""


SAMPLE = {"bool": "true", "list": "[]", "object": "{}", "number": "1", "string": "x", "colour": "#FFFFFF",
          "config-only": "[]"}


class ConfigOnlyShowsTheFileTest(unittest.TestCase):
    def keys_set_refuses(self):
        """The switches whose `set` is refused as config.xml only, read off the tool's own answer.

        Each key is given a value of the type its Keys-table row names, so a refusal here is the config.xml
        one and not a value set would have dropped anyway. The push is mocked out: nothing from this checkout's
        theme scripts runs.
        """
        refused = []
        for item in manage.switches():
            with tempfile.TemporaryDirectory() as tmp:
                (Path(tmp) / "config.json").write_text('{"columns": 4}\n', encoding="utf-8")
                value = SAMPLE.get(manage.declared_kind(item), "x")
                with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()), \
                        mock.patch.object(manage.subprocess, "run",
                                          return_value=subprocess.CompletedProcess([], 0)) as runner:
                    try:
                        manage.main(["set", item["id"], value, "--theme", tmp])
                    except SystemExit as stop:
                        message = str(stop.args[0] if stop.args else "")
                        if "only read from config.xml" not in message:
                            continue  # a value or type set refused before it knew the key: not this test
                        runner.assert_not_called()
                        refused.append(item["id"])
        return refused

    def test_the_keys_set_refuses_are_read_off_the_switches_page(self):
        # A page whose type cell stops saying `config.xml` only would leave this test over nothing, so the
        # keys it is written for are named here too.
        self.assertEqual(sorted(["icon_tiles", "settings_key_scancodes", "settings_fallback_components"]),
                         sorted(self.keys_set_refuses()))

    def test_show_offers_no_set_command_for_a_key_set_refuses(self):
        for key in self.keys_set_refuses():
            with self.subTest(key=key):
                text = show(key)
                self.assertNotIn("manage.py set", text,
                                 f"show offers a set command for `{key}`, which set refuses before writing")
                self.assertIn(CONFIG_XML, instruction(text), f"`{key}` does not name the file it goes in")
                self.assertIn("before the build", instruction(text), f"`{key}` does not say when it is read")

    def test_a_key_set_takes_still_gets_the_command(self):
        for key, value in (("columns", "6"), ("dock_band", "true"), ("app_keys", "[]")):
            with self.subTest(key=key):
                with tempfile.TemporaryDirectory() as tmp:
                    (Path(tmp) / "config.json").write_text('{"columns": 4}\n', encoding="utf-8")
                    with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()), \
                            mock.patch.object(manage.subprocess, "run",
                                              return_value=subprocess.CompletedProcess([], 0)) as runner:
                        manage.main(["set", key, value, "--theme", tmp])
                    self.assertTrue(runner.called, f"set {key} did not reach the theme script")
                self.assertIn(f"manage.py set {key} <value> --theme", show(key))

    def test_the_label_stays_set_so_the_line_reads_as_the_same_column(self):
        self.assertTrue(show("icon_tiles").splitlines()[-1].strip().startswith("set:"),
                        "show's last line for icon_tiles is no longer its set line")


if __name__ == "__main__":
    unittest.main()
