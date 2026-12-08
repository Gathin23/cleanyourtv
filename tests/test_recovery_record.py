"""Run tools/recovery.py and the shell that calls it against a simulated TV (#239).

The property worth testing is the one no TV reproduces on demand: what undo does to a package the
owner had already disabled before cleanup, and whether the record survives a retry. tools/tv.py is
replaced by a fake that answers the queries from a JSON file, so the real recovery.py logic runs and
only the ADB transport is simulated.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
STOCK_HOME = "com.google.android.tvlauncher/.MainActivity"

# Stands in for tools/tv.py: answers the queries recovery.py makes, and records what a batch sends.
FAKE_TV = r'''
import json
import os
import sys

STATE_PATH = os.environ["FAKE_TV_STATE"]


def load():
    with open(STATE_PATH) as f:
        return json.load(f)


state = load()


def save():
    with open(STATE_PATH, "w") as f:
        json.dump(state, f)


def answer(command):
    if command == "pm list packages":
        return "".join(f"package:{name}\n" for name in state["installed"])
    if command == "pm list packages -d":
        return "".join(f"package:{name}\n" for name in state["disabled"])
    if "resolve-activity" in command:
        return (state["home"] or "") + "\n"
    if command.startswith("settings get global "):
        key = command.split()[-1]
        return str(state["settings"].get(key, "null")) + "\n"
    return ""


class Device:
    def shell(self, command, read_timeout_s=None):
        return answer(command)

    def close(self):
        pass


def connect():
    if state.get("unreachable"):
        raise ConnectionError("could not connect to 192.168.1.50:5555")
    return Device()


def connect_error(error):
    # tools/tv.py words the failures it knows; the fake says the same for the one it raises.
    return "192.168.1.50:5555 refused the connection: nothing listens for ADB there."


def main():
    args = sys.argv[1:]
    if "--batch" in args:
        for line in sys.stdin:
            line = line.strip()
            if line and not line.startswith("#"):
                state["commands"].append(line)
        save()
    return 0


if __name__ == "__main__":
    sys.exit(main())
'''


class RecoveryRecordTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name)
        self.repo = self.base / "repo"
        tools = self.repo / "tools"
        tools.mkdir(parents=True)
        for name in ("disable.sh", "restore.sh", "recovery.py"):
            shutil.copy2(ROOT / "tools" / name, tools / name)
        (tools / "tv.py").write_text(FAKE_TV)
        # The scripts call tools/venv/bin/python; run the real interpreter, which imports the fake
        # tv.py for the transport and the real recovery.py for the logic.
        client = tools / "venv" / "bin" / "python"
        client.parent.mkdir(parents=True)
        client.write_text(f'#!/bin/sh\nexec "{sys.executable}" "$@"\n')
        client.chmod(0o755)

        self.home = self.base / "home"
        self.home.mkdir()
        self.state_path = self.base / "tv-state.json"
        self.list_path = self.base / "debloat.txt"
        self.write_list(["com.example.enabled", "com.example.already_off", "com.example.absent"])

    def write_list(self, names):
        self.list_path.write_text("# My TV\n" + "".join(f"{name}\n" for name in names))

    def tv(self, **overrides):
        state = {
            "installed": ["com.example.enabled", "com.example.already_off",
                          "com.google.android.tvlauncher"],
            "disabled": ["com.example.already_off"],
            "home": STOCK_HOME,
            "settings": {"window_animation_scale": "0.5",
                         "transition_animation_scale": "null",
                         "animator_duration_scale": "1.0"},
            "commands": [],
            "unreachable": False,
        }
        state.update(overrides)
        self.state_path.write_text(json.dumps(state))

    def run_script(self, script, *args):
        if os.name != "posix" or not shutil.which("bash"):
            raise unittest.SkipTest(f"{script} is a POSIX script; it needs bash")
        env = dict(os.environ, TV_HOST="192.168.1.50", HOME=str(self.home),
                   FAKE_TV_STATE=str(self.state_path))
        return subprocess.run(
            ["bash", str(self.repo / "tools" / script), *args],
            cwd=self.repo, env=env, capture_output=True, text=True, timeout=120,
        )

    def record(self):
        files = list((self.home / ".cleanyourtv").glob("recovery-*.json"))
        self.assertLessEqual(len(files), 1, "one record per TV and list")
        return json.loads(files[0].read_text()) if files else None

    def sent(self):
        with open(self.state_path) as f:
            return json.load(f)["commands"]

    def test_save_records_the_state_undo_needs(self):
        self.tv()
        result = self.run_script("disable.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        record = self.record()
        self.assertIsNotNone(record)
        self.assertEqual(record["packages"], {
            "com.example.enabled": "enabled",
            "com.example.already_off": "disabled",
            "com.example.absent": "absent",
            # Home's package is recorded even though the list does not mention it: undo has to put it
            # back if the list disabled it.
            "com.google.android.tvlauncher": "enabled",
        })
        self.assertEqual(record["home"], STOCK_HOME)
        self.assertEqual(record["settings"]["window_animation_scale"], "0.5")
        # The list itself still reaches the TV, after the record is on disk.
        self.assertEqual(self.sent()[:3], [
            "pm disable-user --user 0 com.example.enabled",
            "pm disable-user --user 0 com.example.already_off",
            "pm disable-user --user 0 com.example.absent",
        ])

    def test_retry_keeps_the_original_record(self):
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        first = self.record()
        # A second run happens on a TV where the list has already been applied: enabled is now off.
        self.tv(installed=["com.example.already_off", "com.google.android.tvlauncher"],
                disabled=["com.example.enabled", "com.example.already_off"])
        result = self.run_script("disable.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("keeping the recovery record", result.stdout)
        self.assertEqual(self.record()["packages"], first["packages"])

    def test_failed_save_disables_nothing(self):
        self.tv(unreachable=True)
        result = self.run_script("disable.sh", str(self.list_path))
        # 2, not 1: nothing was asked of the TV, so this is not a save that ran and failed (tools/
        # recovery.py's reach(), and tests/test_recovery_unreached_tv.py).
        self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
        self.assertIn("Nothing was recorded and nothing was sent to the TV.", result.stderr)
        self.assertEqual(self.sent(), [], "a failed record must not be followed by a mutation")
        self.assertIsNone(self.record())

    def test_corrupt_record_is_not_overwritten(self):
        self.tv()
        folder = self.home / ".cleanyourtv"
        # Take a record, then damage it the way an interrupted copy would.
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        path = next(folder.glob("recovery-*.json"))
        path.write_text("{not json")
        with open(self.state_path) as f:
            state = json.load(f)
        state["commands"] = []
        self.state_path.write_text(json.dumps(state))

        result = self.run_script("disable.sh", str(self.list_path))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("not a usable recovery record", result.stderr)
        self.assertEqual(path.read_text(), "{not json", "the original file is left for inspection")
        self.assertEqual(self.sent(), [], "nothing was disabled")

    def test_restore_replays_recorded_states(self):
        self.tv(settings={"window_animation_scale": "0.5",
                          "transition_animation_scale": "null",
                          "animator_duration_scale": "3.0"})
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        with open(self.state_path) as f:
            state = json.load(f)
        state["commands"] = []
        self.state_path.write_text(json.dumps(state))

        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        sent = self.sent()
        self.assertIn("pm enable com.example.enabled", sent)
        self.assertNotIn("pm enable com.example.already_off",
                         sent, "a package that was already disabled stays disabled")
        self.assertNotIn("pm enable com.example.absent", sent)
        # Home is the component that owned it, not a package name resolved on the fly.
        self.assertIn(f"cmd package set-home-activity --user 0 {STOCK_HOME}", sent)
        # Settings go back to the recorded values, including the one that was unset before.
        self.assertIn("settings put global window_animation_scale 0.5", sent)
        self.assertIn("settings delete global transition_animation_scale", sent)
        self.assertIn("settings put global animator_duration_scale 3.0", sent)
        self.assertEqual(sent[-1], "pm list packages -d")
        self.assertIn("leaving com.example.already_off alone", result.stderr)

    def test_restore_without_a_record_says_so_and_falls_back(self):
        self.tv()
        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        sent = self.sent()
        self.assertIn("no recovery record", result.stderr)
        self.assertEqual(sent[:3], [
            "pm enable com.example.enabled",
            "pm enable com.example.already_off",
            "pm enable com.example.absent",
        ])
        self.assertIn("pm enable com.google.android.tvlauncher", sent)
        self.assertIn("settings put global window_animation_scale 1.0", sent)

    def other_path_to_the_list(self, how):
        """The list reached by another path: a hard link stands in for another spelling (macOS letter
        case), a copy is another file."""
        other = self.base / "elsewhere" / "debloat.txt"
        other.parent.mkdir()
        how(self.list_path, other)
        return other

    def test_record_is_found_through_another_path_to_the_same_file(self):
        self.tv(settings={"window_animation_scale": "0.5",
                          "transition_animation_scale": "null",
                          "animator_duration_scale": "0.6"})
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        other = self.other_path_to_the_list(os.link)
        self.clear_sent()

        result = self.run_script("restore.sh", str(other))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("no recovery record", result.stderr)
        self.assertIn("another spelling of its path", result.stderr)
        self.assertIn("settings put global animator_duration_scale 0.6", self.sent())

    def test_save_through_another_path_to_the_same_file_writes_no_second_record(self):
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        first = self.record()
        other = self.other_path_to_the_list(os.link)
        # The TV now shows the applied list; recording it again would make it "the original".
        self.tv(installed=["com.example.already_off", "com.google.android.tvlauncher"],
                disabled=["com.example.enabled", "com.example.already_off"])

        result = self.run_script("disable.sh", str(other))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("keeping the recovery record", result.stdout)
        self.assertEqual(self.record(), first)  # record() fails if a second file appeared

    def test_a_copy_of_the_list_still_gets_its_own_record(self):
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        copy = self.other_path_to_the_list(shutil.copy)

        result = self.run_script("restore.sh", str(copy))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("no recovery record", result.stderr)

    def spelling_record_name(self, list_path):
        """The record file one spelling of the list is given: recovery.py's list_digest hashes the path
        as typed, so the fixture can write the record a second spelling wrote before the same-file
        lookup existed. 192.168.1.50 is the address the harness runs at."""
        digest = hashlib.sha1(str(Path(list_path).resolve()).encode()).hexdigest()[:8]
        return self.home / ".cleanyourtv" / f"recovery-192.168.1.50-{digest}.json"

    def test_two_records_for_one_file_under_two_spellings_stop_before_the_tv(self):
        """A list reached by two paths wrote a record under each digest before the same-file lookup
        existed, and the two can disagree about what was on before cleanup. Reading the first sorted
        match printed a batch from whichever record that happened to be, with no mention of the other."""
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        taken = next((self.home / ".cleanyourtv").glob("recovery-*.json"))
        second_read = json.loads(taken.read_text())
        # The same file at two other spellings: a hard link stands in for the case-insensitive disk,
        # and the run below comes from a third path so no exact-name record answers for it.
        second = self.other_path_to_the_list(os.link)
        third = self.base / "third" / "debloat.txt"
        third.parent.mkdir()
        os.link(self.list_path, third)
        second_read["list"] = str(second.resolve())
        second_read["packages"]["com.example.enabled"] = "disabled"
        also_taken = self.spelling_record_name(second)
        also_taken.write_text(json.dumps(second_read))

        for script in ("restore.sh", "disable.sh"):
            with self.subTest(script=script):
                self.clear_sent()
                result = self.run_script(script, str(third))
                self.assertNotEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertIn("two recovery records", result.stderr)
                for path in (taken, also_taken):
                    self.assertIn(str(path), result.stderr, "both records are named, neither is chosen")
                self.assertEqual(self.sent(), [], "nothing is changed on the TV")

    def test_edited_list_leaves_new_names_alone(self):
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        self.write_list(["com.example.enabled", "com.example.added_later"])
        with open(self.state_path) as f:
            state = json.load(f)
        state["commands"] = []
        self.state_path.write_text(json.dumps(state))

        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("pm enable com.example.added_later", self.sent())
        self.assertIn("not in the record, leaving alone: com.example.added_later", result.stderr)

    def clear_sent(self):
        with open(self.state_path) as f:
            state = json.load(f)
        state["commands"] = []
        self.state_path.write_text(json.dumps(state))

    def test_rerun_with_edited_list_records_the_new_names(self):
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        first = self.record()
        # The list gains a name; the second run happens on a TV where the first list is applied.
        self.write_list(["com.example.enabled", "com.example.already_off", "com.example.absent",
                         "com.example.added_later"])
        self.tv(installed=["com.example.enabled", "com.example.already_off",
                           "com.example.added_later", "com.google.android.tvlauncher"],
                disabled=["com.example.enabled", "com.example.already_off"])
        result = self.run_script("disable.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        packages = self.record()["packages"]
        self.assertEqual(packages["com.example.added_later"], "enabled")
        # Entries from the first run keep the state from before it, not the half-applied one.
        for name, state in first["packages"].items():
            self.assertEqual(packages[name], state, name)
        self.assertEqual(self.record()["created"], first["created"])

        self.clear_sent()
        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        sent = self.sent()
        self.assertIn("pm enable com.example.added_later", sent,
                      "a name added to the list later is not left disabled forever")
        self.assertIn("pm enable com.example.enabled", sent)
        self.assertNotIn("pm enable com.example.already_off", sent)

    def test_custom_launcher_home_restores_the_stock_launcher(self):
        custom = "com.gathin.tvhome/.MainActivity"
        self.tv(installed=["com.example.enabled", "com.example.already_off",
                           "com.google.android.tvlauncher", "com.gathin.tvhome"],
                home=custom)
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        self.assertEqual(self.record()["home"], custom)
        self.clear_sent()

        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        sent = self.sent()
        self.assertIn("pm enable com.google.android.tvlauncher", sent)
        self.assertNotIn(f"cmd package set-home-activity --user 0 {custom}", sent)
        home = [c for c in sent if c.startswith("cmd package set-home-activity")]
        self.assertEqual(len(home), 1, sent)
        self.assertIn("resolve-activity", home[0])
        self.assertIn("com.google.android.tvlauncher", home[0])
        self.assertLess(sent.index("pm enable com.google.android.tvlauncher"), sent.index(home[0]))

    def test_stock_launcher_disabled_before_cleanup_stays_disabled(self):
        custom = "com.gathin.tvhome/.MainActivity"
        self.write_list(["com.example.enabled", "com.google.android.tvlauncher"])
        self.tv(installed=["com.example.enabled", "com.google.android.tvlauncher",
                           "com.gathin.tvhome"],
                disabled=["com.google.android.tvlauncher"], home=custom)
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        self.assertEqual(self.record()["packages"]["com.google.android.tvlauncher"], "disabled")
        self.clear_sent()

        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("pm enable com.google.android.tvlauncher", self.sent())

    def test_stock_launcher_enabled_once_when_it_owned_home(self):
        # The usual case: Home's package is recorded as enabled, so it is enabled exactly once.
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        self.clear_sent()
        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        sent = self.sent()
        self.assertEqual(sent.count("pm enable com.google.android.tvlauncher"), 1)
        self.assertIn(f"cmd package set-home-activity --user 0 {STOCK_HOME}", sent)

    def test_list_that_is_not_package_names_is_refused(self):
        self.tv()
        self.list_path.write_text("com.example.good\ncom.example.evil;settings put global adb_enabled 0\n")
        for script in ("disable.sh", "restore.sh"):
            with self.subTest(script=script):
                result = self.run_script(script, str(self.list_path))
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("not a package name", result.stderr)
                self.assertIn("com.example.evil;settings", result.stderr)
                self.assertEqual(self.sent(), [])

    def test_valid_record_restores_the_same_batch(self):
        # The whole batch for the usual case, so the checks on the record cannot change it.
        self.tv()
        self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
        self.clear_sent()
        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.sent(), [
            "pm enable com.example.enabled",
            "pm enable com.google.android.tvlauncher",
            f"cmd package set-home-activity --user 0 {STOCK_HOME}",
            "settings put global window_animation_scale 0.5",
            "settings delete global transition_animation_scale",
            "settings put global animator_duration_scale 1.0",
            "pm list packages -d",
        ])

    def test_edited_record_is_refused_and_left_alone(self):
        # The record is replayed on the TV's shell, so a hand-edited one gets the same checks the list
        # does: nothing reaches the TV and the file stays as it was for inspection.
        edits = {
            "package name": lambda r: r["packages"].update(
                {"com.example.x; settings put global adb_enabled 0 #": "enabled"}),
            "package state": lambda r: r["packages"].update({"com.example.enabled": "on"}),
            "home": lambda r: r.update(home=f"{STOCK_HOME}; settings put global adb_enabled 0"),
            "settings": lambda r: r.update(settings=["window_animation_scale", "0.5"]),
        }
        for field, edit in edits.items():
            for script in ("restore.sh", "disable.sh"):
                with self.subTest(field=field, script=script):
                    shutil.rmtree(self.home / ".cleanyourtv", ignore_errors=True)
                    self.tv()
                    self.assertEqual(self.run_script("disable.sh", str(self.list_path)).returncode, 0)
                    path = next((self.home / ".cleanyourtv").glob("recovery-*.json"))
                    record = json.loads(path.read_text())
                    edit(record)
                    path.write_text(json.dumps(record))
                    before = path.read_bytes()
                    self.clear_sent()

                    result = self.run_script(script, str(self.list_path))
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn(str(path), result.stderr)
                    self.assertIn("not a usable recovery record", result.stderr)
                    self.assertEqual(self.sent(), [], "nothing reached the TV")
                    self.assertEqual(path.read_bytes(), before, "the file is left for inspection")

    # ---- a list that cannot be read at all, rather than one with a bad line in it
    #
    # Every refusal read_list already made (a name that is not a package, a list with no names) is one
    # line naming the list. A path that cannot be opened was not one of them: Path.read_text raised
    # straight out of read_list, so the undo printed a 17-line traceback through pathlib instead of
    # saying what was wrong - while tools/disable.sh, which checks the list itself before calling
    # recovery.py, already answered the same typo with "cannot read the list: <path>".

    def run_recovery(self, *args):
        env = dict(os.environ, TV_HOST="192.168.1.50", HOME=str(self.home),
                   FAKE_TV_STATE=str(self.state_path))
        # Path.home() reads USERPROFILE on Windows, not HOME: without it the record lands in the real ~.
        if os.name == "nt":
            env["USERPROFILE"] = env["HOME"]
        return subprocess.run(
            [sys.executable, str(ROOT / "tools" / "recovery.py"), *args],
            cwd=self.repo, env=env, capture_output=True, text=True, timeout=120,
        )

    def test_a_list_that_is_not_there_is_named_not_a_traceback(self):
        self.tv()
        missing = self.base / "no-such-list.txt"
        result = self.run_script("restore.sh", str(missing))
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"could not read {missing}", result.stderr)
        self.assertIn("No such file or directory", result.stderr)
        self.assertIn("examples/<your tv>/debloat.txt", result.stderr)
        self.assertNotIn("Traceback", result.stderr)
        self.assertEqual(result.stdout, "")
        self.assertEqual(self.sent(), [], "a refused list sends nothing")

    def test_a_list_that_is_a_folder_is_named_too(self):
        self.tv()
        folder = self.base / "debloat.txt.d"
        folder.mkdir()
        result = self.run_script("restore.sh", str(folder))
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"could not read {folder}", result.stderr)
        self.assertIn("Is a directory", result.stderr)
        self.assertNotIn("Traceback", result.stderr)
        self.assertEqual(self.sent(), [])
        # A path that runs through a file is caught one step earlier by restore.sh's own cd, so the
        # recovery.py message is what the other entry points have to answer; this pins it.
        through_a_file = self.base / "debloat.txt" / "list.txt"
        result = self.run_recovery("--commands", str(through_a_file))
        self.assertEqual(result.returncode, 1)
        self.assertIn(f"could not read {through_a_file}", result.stderr)
        self.assertIn("Not a directory", result.stderr)
        self.assertNotIn("Traceback", result.stderr)

    def test_recovery_py_says_it_too_without_the_shell(self):
        # restore.sh is the way in, but the guard belongs where the read is: both of recovery.py's
        # entry points read a list, and neither may answer a typo with a traceback.
        self.tv()
        missing = self.base / "no-such-list.txt"
        for args in (("--commands", str(missing)), ("--save", str(missing))):
            with self.subTest(args=args[0]):
                result = self.run_recovery(*args)
                self.assertEqual(result.returncode, 1)
                self.assertIn(f"could not read {missing}", result.stderr)
                self.assertNotIn("Traceback", result.stderr)
                self.assertEqual(result.stdout, "", "no part of a plan is printed")
        self.assertIsNone(self.record(), "a list that could not be read records nothing")

    def test_the_read_is_guarded_in_the_source(self):
        # A refactor that drops the try/except leaves the shell path above green only by luck, so pin
        # where the read happens: read_list is the one place a list is read. Bytes, not text: a UTF-16
        # list is recognised by its BOM before the decode (test_debloat_paths, test_windows_unicode...).
        source = (ROOT / "tools" / "recovery.py").read_text(encoding="utf-8")
        self.assertIn("def read_list(", source)
        body = source.split("def read_list(", 1)[1].split("\ndef ", 1)[0]
        self.assertRegex(body, r"try:\s*\n\s*data = Path\(path\)\.read_bytes\(\)\s*\n\s*except OSError")
        self.assertIn('data.decode("utf-8-sig", errors="replace")', body)

    def test_a_list_with_bad_names_is_still_refused_by_read_list(self):
        # The new except OSError must not be the answer to these two: they were one-liners already.
        self.tv()
        self.list_path.write_text("com.example.good\ncom.example.evil;pm uninstall com.example.good\n")
        result = self.run_script("restore.sh", str(self.list_path))
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("not a package name", result.stderr)
        self.assertNotIn("could not read", result.stderr)
        empty = self.base / "empty.txt"
        empty.write_text("# nothing here\n")
        result = self.run_script("restore.sh", str(empty))
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("no package names in this list", result.stderr)
        self.assertNotIn("could not read", result.stderr)


class RecordShapeTest(unittest.TestCase):
    def test_a_record_that_is_json_but_not_an_object_is_named_not_a_traceback(self):
        sys.path.insert(0, str(ROOT / "tools"))
        self.addCleanup(sys.path.remove, str(ROOT / "tools"))
        import recovery
        for text in ("[]", "null", '"x"', "7"):
            with self.subTest(record=text), tempfile.TemporaryDirectory() as tmp:
                path = Path(tmp) / "recovery-192.168.1.50-cafab3f3.json"
                path.write_text(text)
                with self.assertRaises(SystemExit) as caught:
                    recovery.load_record(str(path))
                self.assertIn("unknown recovery record format", str(caught.exception))
                self.assertEqual(path.read_text(), text, "the file is left for inspection")


if __name__ == "__main__":
    unittest.main()
