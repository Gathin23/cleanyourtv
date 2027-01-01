"""disable.ps1 and theme.ps1 read a list and a theme as UTF-8, whatever code page Windows is set to.

Get-Content in Windows PowerShell 5.1 reads a file without a byte-order mark in the ANSI code page. In the
Chinese, Japanese and Korean ones a letter is two bytes, so the last byte of a UTF-8 comment could take the
line break after it along. The package on the next line became part of the comment: `com.tencent.qqmusictv` in
examples/xgimi-z9x-china was never disabled, and nothing said so. In a theme the closing quote went the same way,
and a good config.json was "not valid JSON". disable.sh, theme.sh and recovery.py read the same files as UTF-8.

pwsh reads UTF-8 by default, so the cases give Get-Content the other code page as its default, as 5.1 does.
They need `pwsh` on PATH and skip without it.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_home_guard as home_guard  # noqa: E402  (its fake TV, not its tests)

ROOT = home_guard.ROOT
PWSH = home_guard.PWSH
# The ANSI code pages of Japanese, Chinese (simplified), Korean and Chinese (traditional) Windows, and Western.
CODE_PAGES = (932, 936, 949, 950, 1252)
# An odd number of UTF-8 bytes that ends on a lead byte in each of the four.
NAME = "たろう"

RUN = ("& { $PSDefaultParameterValues = @{ 'Get-Content:Encoding' = [int]$env:CODE_PAGE }; "
       "& $env:SCRIPT -TvHost 192.168.1.50 $env:TARGET; exit $LASTEXITCODE }")
RECORDER = r'''
import json
import os
import sys

with open(os.environ["FAKE_TV_STATE"], "a") as log:
    log.write(json.dumps(sys.argv[1:]) + "\n")
'''


class Ps1ReadsUtf8Test(unittest.TestCase):
    home_guard_setup = home_guard.HomeGuardTest.setUp
    write_list = home_guard.HomeGuardTest.write_list
    tv = home_guard.HomeGuardTest.tv

    def setUp(self):
        if not PWSH:
            raise unittest.SkipTest("the PowerShell scripts need pwsh on PATH")
        self.home_guard_setup()

    def run_script(self, script, target, code_page):
        env = dict(os.environ, HOME=str(self.home), USERPROFILE=str(self.home), FAKE_TV_STATE=str(self.state_path),
                   SCRIPT=str(self.tools / script), TARGET=str(target), CODE_PAGE=str(code_page))
        return subprocess.run([PWSH, "-NoProfile", "-Command", RUN], cwd=self.repo, env=env, capture_output=True,
                              text=True, encoding="utf-8", errors="replace", timeout=180)

    def test_the_package_after_a_comment_in_another_script_is_disabled(self):
        self.list_path.write_text(f"com.example.before  # {NAME}\ncom.example.after\n", encoding="utf-8")
        for code_page in CODE_PAGES:
            with self.subTest(code_page=code_page):
                self.tv()
                result = self.run_script("disable.ps1", self.list_path, code_page)
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                sent = json.loads(self.state_path.read_text())["commands"]
                self.assertEqual([c for c in sent if c.startswith("pm disable-user")],
                                 ["pm disable-user --user 0 com.example.before",
                                  "pm disable-user --user 0 com.example.after"])

    def test_a_theme_with_a_name_in_another_script_is_pushed(self):
        shutil.copy2(ROOT / "tools" / "theme.ps1", self.tools / "theme.ps1")
        for name in ("tv.py", "theme_restart.py"):
            (self.tools / name).write_text(RECORDER)
        theme = self.base / "my-theme"
        theme.mkdir()
        (theme / "config.json").write_text(f'{{"greeting_name": "{NAME}"}}\n', encoding="utf-8")
        for code_page in CODE_PAGES:
            with self.subTest(code_page=code_page):
                self.state_path.write_text("")
                result = self.run_script("theme.ps1", theme, code_page)
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertIn('"--push"', self.state_path.read_text())


if __name__ == "__main__":
    unittest.main()
