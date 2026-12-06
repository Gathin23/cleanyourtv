"""The installers enable a key helper by its full component, not by a service name another app also has.

Under an allowlisted applicationId a second copy of the launcher can keep its own HomeKeyService or
InputKeyService in enabled_accessibility_services. build-and-install.sh and .ps1 used to take that entry
as "already enabled" and never listed the requested package's component. Both installers' command is run
here against a fake `settings`, with the list holding the short or expanded component, another package's
helper, or nothing.

Run from the repository root: python3 -m unittest discover -s tests -v
The PowerShell cases need `pwsh` on PATH and skip without it; CI's Ubuntu runner has it.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
SH = ROOT / "launcher" / "build-and-install.sh"
PS1 = ROOT / "launcher" / "build-and-install.ps1"
PWSH = shutil.which("pwsh")
BASH = shutil.which("bash") if os.name != "nt" or os.environ.get("MSYSTEM") else None
NAMESPACE = "com.gathin.tvhome"
OTHER = "com.old.copy"

SETTINGS = r'''#!/bin/sh
case "$1 $2" in
  "get secure") cat "$STATE/$3" 2>/dev/null || echo null ;;
  "put secure") printf %s "$4" > "$STATE/$3"; echo "$3=$4" >> "$STATE/log" ;;
esac
'''
NOOP = "#!/bin/sh\nexit 0\n"
# Stands in for tools/tv.py: runs the command it is given the way the TV's shell would.
TV = '#!/bin/sh\nexec bash -c "$3"\n'


def block(path, first, last):
    lines = path.read_text(encoding="utf-8").splitlines()
    start = next(i for i, line in enumerate(lines) if line.startswith(first))
    end = next(i for i in range(start, len(lines)) if lines[i] == last)
    return "\n".join(lines[start:end + 1])


def final_list(command, before, work):
    """The enabled_accessibility_services value after the TV runs `command` with `before` in it."""
    bin_dir = work / "bin"
    state = work / "state"
    bin_dir.mkdir(exist_ok=True)
    state.mkdir(exist_ok=True)
    for name, body in (("settings", SETTINGS), ("cmd", NOOP), ("appops", NOOP), ("sleep", NOOP)):
        (bin_dir / name).write_text(body, newline="\n")
        (bin_dir / name).chmod(0o755)
    if before is not None:
        (state / "enabled_accessibility_services").write_text(before, newline="\n")
    env = dict(os.environ, PATH=f"{bin_dir.as_posix()}:{os.environ['PATH']}", STATE=state.as_posix())
    subprocess.run([BASH, "-c", command], env=env, check=True, capture_output=True, text=True, timeout=30)
    return (state / "enabled_accessibility_services").read_text()


def sh_command(app_id, name, work):
    tv = work / "tv.sh"
    tv.write_text(TV, newline="\n")
    tv.chmod(0o755)
    class_pkg = NAMESPACE
    prefix = "." if app_id == class_pkg else f"{class_pkg}."
    script = (f'APP_ID={app_id}\nAPP_CLASS_PKG={class_pkg}\nAPP_CLASS_PREFIX={prefix}\nPY={tv.as_posix()}\n'
              + block(SH, "enable_service() {", "}") + f"\nenable_service {name}\n")
    return script


def cases(app_id, name):
    short = f"{app_id}/.{name}"
    expanded = f"{app_id}/{NAMESPACE}.{name}"
    own = short if app_id == NAMESPACE else expanded
    other = f"{OTHER}/{NAMESPACE}.{name}"
    return [
        ("none", None, own),
        ("another package's helper", other, f"{other}:{own}"),
        ("another package's helper plus a service", f"x.y/.Z:{other}", f"x.y/.Z:{other}:{own}"),
        ("own helper, expanded", expanded, expanded),
        ("own helper in a list", f"x.y/.Z:{expanded}:q.r/.S", f"x.y/.Z:{expanded}:q.r/.S"),
    ] + ([("own helper, short", short, short)] if app_id == NAMESPACE else [])


class HelperComponentTest(unittest.TestCase):
    def check(self, make_command):
        for app_id in (NAMESPACE, "com.ts.launcher"):
            for name in ("HomeKeyService", "InputKeyService"):
                for label, before, expected in cases(app_id, name):
                    with self.subTest(app_id=app_id, name=name, case=label), \
                            tempfile.TemporaryDirectory() as tmp:
                        work = Path(tmp)
                        self.assertEqual(final_list(make_command(app_id, name, work), before, work), expected)

    def test_bash_matches_the_whole_component(self):
        if not BASH:
            raise unittest.SkipTest("needs bash, which Windows does not ship")
        self.check(sh_command)

    def test_powershell_matches_the_whole_component(self):
        if not PWSH or not BASH:
            raise unittest.SkipTest("needs pwsh and bash on PATH")

        def command(app_id, name, work):
            out = work / "sent.txt"
            prefix = "." if app_id == NAMESPACE else f"{NAMESPACE}."
            script = (f"$appId = '{app_id}'\n$gradleNamespace = '{NAMESPACE}'\n$appClassPrefix = '{prefix}'\n"
                      f"$py = {{ $input | Out-File -Encoding ascii -FilePath '{out}'; $global:LASTEXITCODE = 0 }}\n"
                      + block(PS1, "function Enable-Service", "}") + f"\nEnable-Service '{name}'\n")
            subprocess.run([PWSH, "-NoProfile", "-Command", script], check=True, capture_output=True,
                           text=True, timeout=60)
            return out.read_text().strip()

        self.check(command)


if __name__ == "__main__":
    unittest.main()
