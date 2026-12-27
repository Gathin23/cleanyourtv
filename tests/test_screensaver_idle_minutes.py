"""IDLE_MINUTES with a leading zero (08, 09) is a number of minutes, not a bash octal error."""
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
SCRIPTS = ["addons/photo-screensaver/sync.sh", "addons/news-screensaver/setup.sh",
           "addons/overhead/setup.sh"]
# Each shell script throws the same message from its PowerShell twin.
PS1_TWINS = [s[:-3] + ".ps1" for s in SCRIPTS]
RANGE_MESSAGE = "takes 0 to 1440 (0 keeps the TV's own idle timeout)"


@unittest.skipIf(os.name == "nt", "the screensaver scripts require a POSIX shell")
class IdleMinutesTest(unittest.TestCase):
    def run_script(self, script, idle="08"):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        root = Path(temp.name)
        addon = root / script
        addon.parent.mkdir(parents=True)
        addon.write_text((REPO / script).read_text())
        (addon.parent / "pictures").mkdir()
        tools = root / "tools"
        (tools / "venv/bin").mkdir(parents=True)
        (tools / "venv/bin/python").symlink_to(sys.executable)
        log = root / "tv.log"
        # Every command goes to a log; `pm path` finds the app.
        (tools / "tv.py").write_text(
            "import sys\n"
            f"open({str(log)!r}, 'a').write(sys.argv[1] + '\\n')\n"
            "print('package:/fake.apk')\n")
        result = subprocess.run(["bash", str(addon)], cwd=root, capture_output=True, text=True,
                                env={**os.environ, "TV_HOST": "fake", "IDLE_MINUTES": idle})
        return result, log.read_text() if log.exists() else ""

    def test_leading_zero_is_read_as_decimal(self):
        for script in SCRIPTS:
            with self.subTest(script=script):
                result, commands = self.run_script(script)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertIn("screen_off_timeout 480000", commands)

    def test_refusal_message_covers_the_zero_default(self):
        # 0 is the default and leaves the TV's own timeout alone, so a refusal that says
        # "1 to 1440" sends the reader away from a value the script accepts.
        for script in SCRIPTS:
            with self.subTest(script=script):
                result, _ = self.run_script(script, idle="1441")
                self.assertEqual(result.returncode, 1)
                self.assertIn(RANGE_MESSAGE, result.stderr)

    def test_powershell_twins_carry_the_same_message(self):
        for script in PS1_TWINS:
            with self.subTest(script=script):
                text = (REPO / script).read_text()
                self.assertIn(RANGE_MESSAGE, text)


if __name__ == "__main__":
    unittest.main()
