"""`recovery.py` reads TV_HOST the way the other tools do: spaces or a newline around the address are
not part of it.

The record is one file per TV and list, named after the address the TV was reached at, and tv.py
strips TV_HOST before it connects (pad/space/newline included). `--commands` did not: a TV_HOST
copied with a trailing space or newline named a record no save() writes -
`recovery-_192.168.1.50_-<digest>.json` - so the run found no record and printed the fallback batch
that enables every listed package, advising the owner to move the real record to that padded name
(which would leave two records for one TV and list). A TV_HOST of only spaces was not refused as
missing either: it passed the no-address check and named a record `recovery-___-<digest>.json`.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
RECOVERY = ROOT / "tools" / "recovery.py"
ADDRESS = "192.168.1.50"


def digest(list_path):
    return hashlib.sha1(str(Path(list_path).resolve()).encode()).hexdigest()[:8]


def record_for(list_path, host):
    return {
        "version": 1,
        "created": "2026-10-30T10:00:00+0800",
        "host": host,
        "list": str(Path(list_path).resolve()),
        "home": "com.google.android.tvlauncher/.MainActivity",
        "settings": {"window_animation_scale": "0.5",
                     "transition_animation_scale": "null",
                     "animator_duration_scale": "1.0"},
        "packages": {"com.example.enabled": "enabled",
                     "com.example.already_off": "disabled"},
    }


class PaddedTVHostTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name)
        self.home = self.base / "home"
        self.home.mkdir()
        self.list_path = self.base / "debloat.txt"
        self.list_path.write_text("# My TV\ncom.example.enabled\ncom.example.already_off\n")
        self.records = self.home / ".cleanyourtv"
        self.records.mkdir()
        path = self.records / f"recovery-{ADDRESS}-{digest(self.list_path)}.json"
        path.write_text(json.dumps(record_for(self.list_path, ADDRESS)))

    def env(self, host):
        env = {key: value for key, value in os.environ.items()
               if key not in ("TV_HOST", "TV_PORT")}
        env["HOME"] = str(self.home)
        # Path.home() reads USERPROFILE on Windows, not HOME: without it the record lands in the real ~.
        if os.name == "nt":
            env["USERPROFILE"] = env["HOME"]
        env["TV_HOST"] = host
        return env

    def run_recovery(self, host, *args):
        return subprocess.run(
            [sys.executable, "-I", str(RECOVERY), "--commands", str(self.list_path), *args],
            env=self.env(host), capture_output=True, text=True, timeout=120,
        )

    def test_a_padded_address_finds_the_recorded_plan(self):
        """A trailing space, tab or newline is not part of the address, as tv.py reads it."""
        for host in (f" {ADDRESS}", f"{ADDRESS} ", f"\t{ADDRESS}\n"):
            with self.subTest(host=host):
                result = self.run_recovery(host)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(result.stdout.splitlines(), [
                    "pm enable com.example.enabled",
                    "cmd package set-home-activity --user 0 "
                    "com.google.android.tvlauncher/.MainActivity",
                    "settings put global window_animation_scale 0.5",
                    "settings delete global transition_animation_scale",
                    "settings put global animator_duration_scale 1.0",
                    "pm list packages -d",
                ])
                self.assertNotIn("no recovery record", result.stderr)
                self.assertNotIn("pm enable com.example.already_off", result.stdout)

    def test_an_address_with_a_port_is_still_named_by_its_ip(self):
        """TV_HOST=" 192.168.1.50:5555 " is the same TV's record, as the unpadded form already was."""
        result = self.run_recovery(f" {ADDRESS}:5555\n")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("pm enable com.example.enabled", result.stdout)
        self.assertNotIn("no recovery record", result.stderr)

    def test_a_tv_host_of_only_spaces_is_refused_as_no_address(self):
        """Whitespace is no address: no record looked up, no fallback batch printed, exit 2."""
        for host in ("   ", "\t\n"):
            with self.subTest(host=host):
                result = self.run_recovery(host)
                self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
                self.assertEqual(result.stdout, "", "a plan was printed for a run with no address")
                self.assertIn("Set TV_HOST to your TV's IP address", result.stderr)
                self.assertIn("Nothing was sent to the TV.", result.stderr)
                self.assertNotIn("no recovery record", result.stderr)
                self.assertNotIn("pm enable", result.stderr + result.stdout)
                self.assertNotIn("___", result.stderr)


if __name__ == "__main__":
    unittest.main()
