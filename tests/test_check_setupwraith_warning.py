"""check.py --fix on a TV whose set-home-activity is refused with setupwraith's recovery screen.

When `cmd package set-home-activity` succeeds for the target but `resolve-activity` still returns
setupwraith's `.RecoveryActivity`, check.py used to say "Reboot it and check again". A reboot in
that state has factory-reset two Xiaomi TVs (#3578), so the message is changed: when the refused
handover lands on `com.google.android.tungsten.setupwraith/.RecoveryActivity`, say "Do not reboot"
and point to docs/TROUBLESHOOTING.md instead. Any other refused handover keeps the original message.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_drift_check import FAKE_TV  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
STOCK = "com.google.android.tvlauncher"
CUSTOM = "com.gathin.tvhome"
SETUPWRAITH = "com.google.android.tungsten.setupwraith"
RECOVERY = f"{SETUPWRAITH}/.RecoveryActivity"


class SetupwraithWarningTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        base = Path(tmp.name)
        self.repo = base / "repo"
        tools = self.repo / "tools"
        tools.mkdir(parents=True)
        for name in ("check.py", "recovery.py"):
            shutil.copy2(ROOT / "tools" / name, tools / name)
        (tools / "tv.py").write_text(FAKE_TV)

        self.home_dir = base / "home"
        self.home_dir.mkdir()
        self.state_path = base / "tv-state.json"
        self.list_path = base / "debloat.txt"
        # List that includes both STOCK and SETUPWRAITH so --fix tries to set Home and disable them.
        self.list_path.write_text(
            f"# My TV\n{STOCK}\n{SETUPWRAITH}\n"
        )

    def tv(self, **overrides):
        state = {
            "installed": [STOCK, SETUPWRAITH, CUSTOM],
            "disabled": [],
            "home": RECOVERY,
            "home_activities": [f"{CUSTOM}/.MainActivity", RECOVERY],
            "pinned": [],
            "commands": [],
            "unreachable": False,
            "wifi": "",
            "input_drivers": [],
            # home_locked: set-home-activity command is accepted but the TV ignores it.
            "home_locked": True,
        }
        state.update(overrides)
        self.state_path.write_text(json.dumps(state))

    def run_fix(self, **tv_overrides):
        self.tv(**tv_overrides)
        env = dict(os.environ, HOME=str(self.home_dir), FAKE_TV_STATE=str(self.state_path))
        env.pop("TV_HOST", None)
        env["TV_HOST"] = "192.168.1.50"
        return subprocess.run(
            [sys.executable, str(self.repo / "tools" / "check.py"), "--fix", str(self.list_path)],
            cwd=self.repo, env=env, capture_output=True, text=True, timeout=120,
        )

    def test_recovery_screen_prints_do_not_reboot(self):
        result = self.run_fix()
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn("Do not reboot", result.stdout,
                      "must warn against rebooting when Home is on setupwraith's recovery screen")

    def test_recovery_screen_points_to_troubleshooting(self):
        result = self.run_fix()
        self.assertIn("TROUBLESHOOTING", result.stdout,
                      "must point to docs/TROUBLESHOOTING.md so the owner knows what to do next")

    def test_recovery_screen_does_not_say_reboot_it_and_check_again(self):
        result = self.run_fix()
        self.assertNotIn("Reboot it and check again", result.stdout,
                         "must not say 'Reboot it and check again' on the recovery screen — "
                         "that reboot has factory-reset TVs (#3578)")

    def test_recovery_screen_still_exits_1_and_disables_nothing(self):
        result = self.run_fix()
        self.assertEqual(result.returncode, 1, "a refused handover is always exit 1")
        commands = json.loads(self.state_path.read_text()).get("commands", [])
        self.assertFalse(
            any("pm disable-user" in c for c in commands),
            "nothing must be disabled when set-home-activity was refused",
        )

    def test_other_refused_handover_still_says_reboot_it_and_check_again(self):
        # An ordinary refused handover (some OEM firmware that ignores the switch but Home stays on
        # the stock launcher, not on setupwraith) keeps the original message.
        other_home = f"{STOCK}/.MainActivity"
        result = self.run_fix(home=other_home, home_locked=True)
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn("Reboot it and check again", result.stdout,
                      "ordinary refused handover must keep the original message")
        self.assertNotIn("Do not reboot", result.stdout)

    def test_nothing_refused_still_prints_no_do_not_reboot(self):
        # Normal --fix where the TV accepts set-home-activity: the warning must not appear.
        result = self.run_fix(home=f"{CUSTOM}/.MainActivity", home_locked=False)
        self.assertNotIn("Do not reboot", result.stdout,
                         "the warning must only appear on a refused handover to the recovery screen")


if __name__ == "__main__":
    unittest.main()
