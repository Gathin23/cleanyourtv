"""The install stops before disabling launcherx on a set where that crashes the TV's key service (#2973).

Skyworth/Coocaa Google TV boards ship a persistent `com.smartdevice.global.service`. When more than one
Android user exists, its app-button handler queries launcherx's LiveTvContentProvider, and with launcherx
disabled that throws on every press until RescueParty resets settings. So with launcherx as the stock
launcher, that service installed and `pm list users` showing a second user, launcher/build-and-install.sh
stops before anything is pushed or disabled and points at stock_home_redirect (STOCK_LAUNCHER=none).

The shell script runs against a fake TV. The PowerShell twin is checked by reading it, as
test_build_install_ps1_order does.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
LAUNCHERX = "com.google.android.apps.tv.launcherx"
KEY_SERVICE = "com.smartdevice.global.service"

FAKE_TV = r'''
import json
import os
import sys

STATE_PATH = os.environ["FAKE_TV_STATE"]
with open(STATE_PATH) as f:
    state = json.load(f)


def run(command):
    if "&&" in command:
        out = ""
        for part in command.split("&&"):
            if state.get("probe") == "pkg_fail" and "pm list packages" in part:
                return out + "java.lang.RuntimeException: android.os.RemoteException\n"
            out += run(part.strip())
            if state.get("probe") == "no_marker" and "pm list users" in part:
                return out
        return out
    if command.startswith("pm list packages"):
        package = command.split()[-1]
        return "".join("package:%s\n" % p for p in state["installed"] if package in p)
    if command.startswith("echo "):
        return command[5:] + "\n"
    if "pm list users" in command:
        return "Users:\n" + "".join("\tUserInfo{%d:%s:c13} running\n" % (i, name)
                                    for i, name in enumerate(state["users"]))
    if "pm install" in command:
        return "Success\n"
    if "pm revoke" in command and "WRITE_SECURE_SETTINGS" in command:
        return "secure-settings-revoked\n"
    if "am start" in command:
        return "Status: ok\nActivity: com.gathin.tvhome/.MainActivity\n"
    if "pm disable-user" in command:
        state["stock_disabled"] = True
        return ""
    if "set-home-activity" in command:
        state["home"] = "com.gathin.tvhome/.MainActivity"
        return ""
    if "resolve-activity" in command:
        return state["home"] + "\n"
    return ""


args = [a for a in sys.argv[1:] if a != "-I"]
if any(a.endswith("b64push.py") for a in args):
    state["pushed"] = True
    commands = []
elif "--batch" in args:
    commands = [line.strip() for line in sys.stdin if line.strip()]
else:
    commands = [args[-1]]
for command in commands:
    state["commands"].append(command)
    if state.get("probe") == "exit" and "pm list users" in command:
        with open(STATE_PATH, "w") as f:
            json.dump(state, f)
        sys.stderr.write("connection dropped\n")
        sys.exit(1)
    sys.stdout.write(run(command))
with open(STATE_PATH, "w") as f:
    json.dump(state, f)
'''


class SecondUserGuardTest(unittest.TestCase):
    def setUp(self):
        if os.name != "posix" or not shutil.which("bash"):
            raise unittest.SkipTest("build-and-install.sh is a POSIX script; it needs bash")
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name)
        self.launcher = self.base / "launcher"
        self.launcher.mkdir()
        shutil.copy2(ROOT / "launcher" / "build-and-install.sh", self.launcher)
        apk = self.launcher / "app" / "build" / "outputs" / "apk" / "release"
        apk.mkdir(parents=True)
        (apk / "app-release.apk").write_text("apk")
        tools = self.base / "tools"
        (tools / "venv" / "bin").mkdir(parents=True)
        fake = self.base / "fake_tv.py"
        fake.write_text(FAKE_TV)
        client = tools / "venv" / "bin" / "python"
        client.write_text(f'#!/bin/sh\nexec "{sys.executable}" "{fake}" "$@"\n')
        client.chmod(0o755)
        self.state_path = self.base / "tv-state.json"

    def install(self, users, installed, probe="", **env_extra):
        self.state_path.write_text(json.dumps({
            "probe": probe,
            "home": LAUNCHERX + "/.MainActivity", "users": users, "installed": installed,
            "stock_disabled": False, "pushed": False, "commands": [],
        }))
        env = {k: v for k, v in os.environ.items()
               if k not in ("STOCK_LAUNCHER", "INPUT_KEY_SERVICE", "HOME_KEY_SERVICE", "RESTORE_KEY_SERVICES")}
        env.update(TV_HOST="192.168.1.50", FAKE_TV_STATE=str(self.state_path), SKIP_BUILD="1",
                   HOME=str(self.base), **env_extra)
        result = subprocess.run(["bash", str(self.launcher / "build-and-install.sh")], cwd=self.launcher,
                                env=env, capture_output=True, text=True, timeout=120)
        return result, json.loads(self.state_path.read_text())

    def test_second_user_with_the_key_service_stops_before_anything_changes(self):
        result, state = self.install(["Owner", "new_user"], [KEY_SERVICE])
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(KEY_SERVICE, result.stderr)
        self.assertIn("STOCK_LAUNCHER=none", result.stderr)
        self.assertIn("stock_home_redirect", result.stderr)
        self.assertFalse(state["pushed"])
        self.assertFalse(state["stock_disabled"])
        self.assertFalse(any("pm install" in c for c in state["commands"]))

    def test_a_single_user_disables_launcherx_as_before(self):
        result, state = self.install(["Owner"], [KEY_SERVICE])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(state["stock_disabled"])

    def test_a_second_user_without_the_key_service_disables_launcherx_as_before(self):
        result, state = self.install(["Owner", "new_user"], [])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(state["stock_disabled"])

    def test_stock_home_redirect_installs_and_keeps_launcherx(self):
        result, state = self.install(["Owner", "new_user"], [KEY_SERVICE], STOCK_LAUNCHER="none")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertFalse(state["stock_disabled"])
        self.assertFalse(any("pm list users" in c for c in state["commands"]))


    def test_a_failed_probe_stops_before_anything_changes(self):
        for probe in ("exit", "no_marker"):
            with self.subTest(probe=probe):
                result, state = self.install(["Owner", "new_user"], [KEY_SERVICE], probe=probe)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("could not check", result.stderr)
                self.assertIn("STOCK_LAUNCHER=none", result.stderr)
                self.assertIn("Nothing was pushed or disabled", result.stderr)
                self.assertFalse(state["pushed"])
                self.assertFalse(state["stock_disabled"])
                self.assertFalse(any("pm install" in c for c in state["commands"]))

    def test_a_failed_package_query_stops_even_when_the_user_list_works(self):
        result, state = self.install(["Owner", "new_user"], [KEY_SERVICE], probe="pkg_fail")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("could not check", result.stderr)
        self.assertFalse(state["pushed"])
        self.assertFalse(state["stock_disabled"])
        self.assertFalse(any("pm install" in c for c in state["commands"]))

    def test_a_similar_package_name_is_not_the_key_service(self):
        result, state = self.install(["Owner", "new_user"], [KEY_SERVICE + "2"])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(state["stock_disabled"])

    def test_a_failed_probe_does_not_block_stock_home_redirect(self):
        result, state = self.install(["Owner", "new_user"], [KEY_SERVICE], probe="exit", STOCK_LAUNCHER="none")
        self.assertEqual(result.returncode, 0, result.stderr)


class SecondUserGuardPs1Test(unittest.TestCase):
    def test_the_powershell_twin_checks_before_the_push(self):
        ps1 = (ROOT / "launcher" / "build-and-install.ps1").read_text(encoding="utf-8")
        code = "\n".join(line for line in ps1.splitlines() if not line.lstrip().startswith("#"))
        self.assertIn("pm list users", code)
        self.assertIn(f"pm list packages --user 0 {KEY_SERVICE} && pm list users", code)
        self.assertRegex(code, r"-StockLauncher none")
        guard = code.index("pm list users")
        self.assertLess(guard, code.index("b64push.py"), "the users are read before the APK is pushed")
        self.assertTrue(re.search(rf"\$StockLauncher -eq '{re.escape(LAUNCHERX)}'", code))


class SecondUserGuardPs1RunTest(unittest.TestCase):
    """Runs the guard block of build-and-install.ps1 against a stand-in for tv.py."""

    def run_guard(self, mode):
        ps = shutil.which("pwsh") or shutil.which("powershell")
        if not ps:
            raise unittest.SkipTest("needs PowerShell")
        ps1 = (ROOT / "launcher" / "build-and-install.ps1").read_text(encoding="utf-8")
        start = ps1.index("if ($StockLauncher -eq 'com.google.android.apps.tv.launcherx') {")
        end = ps1.index("$disableStock = ")
        guard = ps1[start:end]
        with tempfile.TemporaryDirectory() as tmp:
            fake = Path(tmp) / "fake_tv.py"
            fake.write_text(
                "import sys\n"
                "mode = sys.argv[-2]\n"
                "if mode == 'exit':\n"
                "    sys.stderr.write('connection dropped\\n'); sys.exit(1)\n"
                "pkg = 'package:com.smartdevice.global.service' + ('2' if mode == 'similar' else '')\n"
                "if mode == 'pkg_fail':\n"
                "    sys.stdout.write('java.lang.RuntimeException: RemoteException\\nUsers:\\n\\tUserInfo{0:Owner:c13} running\\n\\tUserInfo{10:b:c13} running\\n'); sys.exit(0)\n"
                "sys.stdout.write(pkg + '\\nUsers:\\n\\tUserInfo{0:Owner:c13} running\\n\\tUserInfo{10:b:c13} running\\n')\n"
                "if mode in ('ok', 'similar'):\n"
                "    sys.stdout.write('launcherx-guard-probed\\n')\n")
            script = (f"$ErrorActionPreference = 'Stop'; $py = '{sys.executable}'; $StockLauncher = '{LAUNCHERX}'\n"
                      + guard.replace("& $py -I ..\\tools\\tv.py", f"& $py -I '{fake}' {mode}")
                      + "\nWrite-Output passed")
            return subprocess.run([ps, "-NoProfile", "-Command", script], capture_output=True, text=True,
                                  timeout=120)

    def test_a_failed_probe_throws_before_the_push(self):
        for mode in ("exit", "no_marker", "pkg_fail"):
            with self.subTest(mode=mode):
                result = self.run_guard(mode)
                self.assertNotEqual(result.returncode, 0)
                self.assertNotIn("passed", result.stdout)
                self.assertIn("could not check this TV", result.stderr)

    def test_a_probe_that_answers_reaches_the_user_check(self):
        result = self.run_guard("ok")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("2 Android users", result.stderr)

    def test_a_similar_package_name_is_not_the_key_service(self):
        result = self.run_guard("similar")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("passed", result.stdout)


class SecondUserPromptTest(unittest.TestCase):
    def test_prompt_names_the_check(self):
        prompt = (ROOT / "PROMPT.md").read_text(encoding="utf-8")
        self.assertIn("pm list users", prompt)
        self.assertIn(KEY_SERVICE, prompt)
        self.assertIn("stock_home_redirect", prompt)


if __name__ == "__main__":
    unittest.main()
