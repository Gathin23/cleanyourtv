"""On Linux and macOS both docker-build twins run the container as the caller, so the build output is theirs.

`tools/docker-build.sh` passes `--user "$(id -u):$(id -g)"` to `docker run` everywhere but Git Bash on
Windows, and `tools/docker-build.md` says so: "On Linux and macOS the container runs as your user, so the build
output is not owned by root." `tools/docker-build.ps1` passed no `--user`, so pwsh on Linux or macOS ran the
container as root, and `launcher/app/build/`, `launcher/.gradle/` and the APK came out owned by root: the next
native build or `git clean` on that checkout stopped on "Permission denied" until the reader ran sudo.

What is pinned here:

  * the PowerShell twin under pwsh, against the stand-in docker from test_docker_build_first_run: its
    `docker run` carries `--user <uid>:<gid>` of the caller. Skipped without pwsh, as the other suites that
    drive the twins are; CI runs it.
  * the shell twin's same run, as the control: it passes on both sides of this change.
  * the PowerShell twin's gate, as source (so it runs without pwsh too): `--user` is asked of `id` only on
    `$IsLinux` or `$IsMacOS`, which Windows PowerShell 5.1 does not define and pwsh on Windows sets false,
    and it goes into the one `docker run`.

No TV, no docker daemon, no JDK: a stand-in on PATH and text.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import os
import re
import shutil
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_docker_build_first_run import run_with_stub  # noqa: E402  the stand-in docker, in one place

ROOT = Path(__file__).resolve().parents[1]
PS1 = ROOT / "tools" / "docker-build.ps1"
SH = ROOT / "tools" / "docker-build.sh"
PWSH = shutil.which("pwsh") or ""
BASH = shutil.which("bash") or ""


def run_user(calls):
    """The value after --user in the one `docker run` call, or None when it has none."""
    runs = [call for call in calls if call[:1] == ["run"]]
    if len(runs) != 1:
        raise AssertionError(f"expected one docker run among the calls: {calls}")
    run = runs[0]
    return run[run.index("--user") + 1] if "--user" in run else None


def caller():
    return f"{os.getuid()}:{os.getgid()}"


@unittest.skipUnless(PWSH and os.name != "nt",
                     "tools/docker-build.ps1 is run under pwsh, with a POSIX stub docker")
class PowerShellRunsAsCallerTest(unittest.TestCase):
    def test_pwsh_on_linux_or_macos_runs_the_container_as_the_caller(self):
        done, calls = run_with_stub(["-File", str(PS1)], PWSH, state="present")
        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual(caller(), run_user(calls),
                         "the container runs as root, so the build output on this computer is root's")


@unittest.skipUnless(BASH and os.name != "nt", "tools/docker-build.sh is a POSIX shell script")
class ShellRunsAsCallerTest(unittest.TestCase):
    def test_the_shell_twin_runs_the_container_as_the_caller(self):
        done, calls = run_with_stub([str(SH)], BASH, state="present")
        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual(caller(), run_user(calls))


class PowerShellGateTest(unittest.TestCase):
    """The PowerShell twin's --user, as source: pwsh is not on every machine that runs the suite."""

    def setUp(self):
        self.text = PS1.read_text(encoding="utf-8")

    def test_the_user_comes_from_id_on_linux_and_macos_only(self):
        gate = re.search(r"^if \(\$IsLinux -or \$IsMacOS\) \{ \$userArgs = @\('--user', \"\$\(id -u\):\$\(id -g\)\"\) \}$",
                         self.text, re.M)
        self.assertIsNotNone(gate, "tools/docker-build.ps1 does not pass --user on Linux and macOS as the shell "
                                   "twin does")

    def test_the_user_goes_into_the_docker_run(self):
        run = re.search(r"^docker run .*$", self.text, re.M)
        self.assertIsNotNone(run, "tools/docker-build.ps1 no longer starts a container")
        self.assertIn("@userArgs", run.group(0))


if __name__ == "__main__":
    unittest.main()
