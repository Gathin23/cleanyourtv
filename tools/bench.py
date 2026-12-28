#!/usr/bin/env python3
"""Measure the launcher's key latency, jank and idle cost on a TV.

The launcher is the app that answers HOME. The script presses a fixed sequence of D-pad keys,
one at a time, and reads the frame timestamps that `dumpsys gfxinfo <pkg> framestats` reports:

  * response  = the first frame that FINISHED after the key was injected
  * movement  = the end of the continuous run of frames that started with it
  * jank      = janky frames / total frames, from the dump's process-wide summary

It also measures the cold start (`am start -W`), the return to Home (HOME key from another app),
the idle CPU of the whole device and the launcher's own PSS. Nothing on the TV is changed.

The TV is reached through tools/tv.py, the client this project already ships: it speaks ADB over
TCP with the adb_shell library, so no adb binary is needed. That matters on macOS, where the
platform tools are not installed by default.

Usage:
    TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/bench.py --keys 36 --series 3
    TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/bench.py --keys 36 --series 3 --out-dir my-results
    TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/bench.py --app org.videolan.vlc/.StartActivity

The venv's Python is the one tools/requirements.txt installs adb_shell into, and the lines above name
it rather than a bare `python`. Started with another Python this script runs again under the venv's
one, which rescues the packages but not the name of the interpreter - `python` on its own is a command
neither a stock Ubuntu 24.04 nor macOS has, so the line it used to print answered `command not found`
(exit 127) before anything was read. docs/workflows/perf-ab.md and the other tools' headers already
name the venv this way.

--frame-time is for a TV that never logs injected keys and is slow to start `input`, where the run would
otherwise measure no key at all: each reacting frame is timed from its own vsync, and the return to Home
by `am start -W`. result.json then says "timing": "frame"; compare such runs only with each other.

--app names the app the cold start and the return to Home leave Home for. Without it, the TV's
Settings, else the first leanback app that is not the launcher.

The output is a summary plus the raw per-key numbers, so a run can be compared with another one or
re-analysed later.

Exit status: 0 the run is measured and written; 2 an --out-dir that cannot be written into, judged
before the TV is opened, a folder that cannot be created, a TV that cannot be reached (tools/tv.py's
sentence says which failure it was), and a run that never got as far as the TV - no --host and no
TV_HOST, a --port (or TV_PORT) tools/tv.py cannot read, a checkout tools/tv.py cannot be loaded from -
nothing was measured, and nothing was written; 1 anything else, including a result.json that could not
be written after the run, whose numbers are then printed and whose folder keeps the result.json that was
already in it.

Why the frame is matched by its completion time and not by its intended vsync: on a launcher
that moves the focus in a single frame (no animation), the frame that reacts to a key is born
from the vsync BEFORE the key and only finishes after it. Matching on the intended vsync drops
most of those keys and leaves a sample too small to say anything.
"""
import argparse
import atexit
import errno
import importlib.util
import json
import os
from pathlib import Path
import re
import shlex
import stat
import statistics
import subprocess
import sys
import time
import uuid

# The sequence the key probe uses: moves inside a row and between rows, including the edges.
DEFAULT_SEQUENCE = (22, 22, 22, 21, 21, 21, 20, 22, 22, 21, 21, 19)

# Android key codes: 19 is UP, 20 is DOWN, 21 is LEFT, 22 is RIGHT.
KEYCODE_NAMES = {19: "KEYCODE_DPAD_UP", 20: "KEYCODE_DPAD_DOWN", 21: "KEYCODE_DPAD_LEFT",
                 22: "KEYCODE_DPAD_RIGHT", 66: "KEYCODE_ENTER", 3: "KEYCODE_HOME",
                 4: "KEYCODE_BACK"}

# An activity as package/activity, e.g. org.videolan.vlc/.StartActivity (the same pattern as tools/trace.py).
COMPONENT = re.compile(r"^[A-Za-z][A-Za-z0-9_.]*/[A-Za-z0-9_.$]+$")


class TV:
    """The TV, reached with tools/tv.py's client over one ADB connection.

    tools/tv.py is the client this project already ships: it speaks ADB over TCP with the
    adb_shell library, so no adb binary is needed. That matters on macOS, where the platform
    tools are not installed by default and the system blocks the ones that are.
    """

    def __init__(self, host, port=5555, binary=None):
        self.host = host
        self.port = port
        self.serial = f"{host}:{port}"
        self.binary = binary
        self.client = None
        self._other_app = None

    def _connect(self):
        """tools/tv.py's ADB connection, opened on first use and kept for the whole run.

        Starting tools/tv.py per command paid a Python start and a fresh ADB handshake each time,
        several per key; through a relay a full run took over 45 minutes.
        """
        if self.client is None:
            here = str(Path(__file__).resolve().parent)
            if here not in sys.path:
                sys.path.insert(0, here)
            # tv.py reads its target from the environment when imported, including CLI overrides here.
            os.environ["TV_HOST"], os.environ["TV_PORT"] = str(self.host), str(self.port)
            try:
                import tv as tv_client  # noqa: E402
            except ModuleNotFoundError as e:
                # A checkout a reader has not built yet: no adb_shell, and no tools/venv beside this
                # file for main() to start again under. Nothing has been measured, so this is the 2 the
                # docstring gives a run that never reached the TV - it used to be a SystemExit carrying
                # this text, which the interpreter answers with 1, the status of a run whose numbers
                # exist and whose result.json could not be written.
                print(f"bench.py needs {e.name}: python3 -m venv tools/venv && "
                      "tools/venv/bin/pip install -r tools/requirements.txt. Nothing was measured, "
                      "and nothing was written.", file=sys.stderr)
                raise SystemExit(2) from e
            except SystemExit as exit_request:
                # tv.py refuses two shapes while it is imported, before it has a connection: a TV_PORT
                # it cannot read ("not a port number: 'abc'", which is also what `--host <ip>:70000`
                # and a TV_PORT of abc get) and, had main() not already stopped there, no TV_HOST.
                # bench.py hands the client its own --host/--port just above, so the second is main()'s
                # line and the first is a port typed wrong. Nothing was asked of the TV either time,
                # and the interpreter answers such a text with 1 - the status a run that measured and
                # could not write its result.json keeps - so a run that never started read as one that
                # did. tv.py's own text is printed here; a module that exits 0 answered the call
                # itself, and that status stands (the branch tools/theme_restart.py keeps).
                if not exit_request.code:
                    raise
                if isinstance(exit_request.code, str):
                    print(exit_request.code, file=sys.stderr)
                print("Nothing was measured, and nothing was written.", file=sys.stderr)
                raise SystemExit(2) from exit_request
            # Read back the target tv.py made of that environment: it splits `host:port` and refuses a
            # port outside 1..65535 there. Overriding these from the arguments (as this did) put the
            # `:port` back into the host, so `--host 192.0.2.20:5877` asked for a machine of that name.
            self.host, self.port = tv_client.HOST, tv_client.PORT
            self.serial = f"{self.host}:{self.port}"
            try:
                self.client = tv_client.connect()
            except Exception as error:
                # tools/tv.py words the failures that mean the TV was not reached: a port that refuses,
                # a Wireless debugging port that asks for TLS, an address nothing answers on, and the
                # macOS Local Network denial that looks like one. The errors it has nothing to add to (a
                # key file it cannot read, a connection reset in the handshake) keep their traceback.
                # Left alone, a refused port here ended the run in a ConnectionRefusedError traceback
                # with exit 1, naming neither the address nor what the run lost, and exit 1 is also what
                # a finished run whose result.json could not be written returns - so a TV that was
                # asleep read as a benchmark that ran. This is the one function both the first connect
                # and the reopen after a dropped connection go through; a run that stops here has
                # written nothing, because result.json comes at the end.
                why = tv_client.connect_error(error)
                if why is None:
                    raise
                print(f"{why}\nNothing was written: result.json is written at the end of a run.",
                      file=sys.stderr)
                raise SystemExit(2) from error
        return self.client

    def shell(self, command, *, retry=False):
        """Run one shell command on the TV and return its output; bytes that aren't UTF-8 become U+FFFD.

        A connection failure before submission is retried once. After a command is attempted,
        only queries explicitly marked retry=True may be replayed: a missing response does not
        mean the TV did not execute the command.
        """
        for attempt in (1, 2):
            command_started = False
            try:
                client = self._connect()
                command_started = True
                out = client.shell(command, read_timeout_s=120.0, decode=False)
                return out.decode("utf-8", "replace") if isinstance(out, bytes) else (out or "")
            except SystemExit:
                raise
            except Exception:
                self.close()
                if attempt == 2 or (command_started and not retry):
                    raise

    def close(self):
        if self.client is not None:
            try:
                self.client.close()
            except Exception:
                pass
            self.client = None

    def shell_ok(self, command):
        return self.shell(command).strip() == ""

    def home_component(self):
        """The component that answers HOME, e.g. com.gathin.tvhome/.MainActivity."""
        out = self.shell(
            "cmd package resolve-activity --brief -a android.intent.action.MAIN "
            "-c android.intent.category.HOME", retry=True)
        lines = [line.strip() for line in out.splitlines() if "/" in line]
        return lines[-1] if lines else None

    def focused_window(self):
        """The window that has the focus, e.g. "u0 br.eddy.tvhome/...MainActivity".

        The dump has several "mCurrentFocus"/"mFocusedApp" lines; only the one that names a
        window counts, and a popup (a menu left open) is a window of its own.
        """
        out = self.shell("dumpsys window", retry=True)
        for line in out.splitlines():
            match = re.search(r"mCurrentFocus=Window\{[^}]*\s(\S+?)\}", line)
            if match:
                return match.group(1)
        return None

    def is_in_front(self, package):
        """Whether the launcher is the focused window.

        A launcher that is not in front renders nothing, so every key would measure zero frames
        and the run would be meaningless. A popup (a menu left open, the recents panel) counts as
        "not in front" too, because the launcher underneath is not drawing.
        """
        focused = self.focused_window() or ""
        return focused.startswith(f"{package}/")

    def package_of(self, component):
        return component.split("/", 1)[0]

    def version_of(self, package):
        out = self.shell(f"dumpsys package {package}", retry=True)
        match = re.search(r"versionName=(\S+)", out)
        return match.group(1) if match else "?"

    def dumpsys(self, what):
        return self.shell(f"dumpsys {what}")


# Keys to read the input log for before deciding this TV doesn't log injected keys.
KEY_LOG_PROBES = 3
VENV_MARKER = "CLEANYOURTV_BENCH_PY_VENV"


def venv_python():
    """tools/venv's interpreter, which has adb_shell, or None."""
    here = Path(__file__).resolve().parent
    for candidate in (here / "venv" / "bin" / "python", here / "venv" / "Scripts" / "python.exe"):
        if candidate.is_file():
            return str(candidate)
    return None


def key_event_time(tv, keycode, binary=None):
    """The uptime (ms) at which the key went down, read from the input log.

    The log line is matched by the key's own name: the buffer holds the keys injected before it,
    and the first line of the buffer is not necessarily the key of this measurement.
    """
    # Some TVs never log injected keys (a TCL C755 on Google TV 14 doesn't), and reading the log costs
    # seconds there: its main buffer holds about 100 MB. After KEY_LOG_PROBES keys without a line, stop
    # reading it; measure_key then times the key from just before it was sent, as it always did when
    # the line was missing. Only the newest lines are read, filtered on the TV.
    state = vars(tv).setdefault("_key_log", {"seen": False, "misses": 0})
    if not state["seen"] and state["misses"] >= KEY_LOG_PROBES:
        return None
    out = tv.shell("logcat -d -b main -t 2000 | grep injectKeyEvent", retry=True)
    name = KEYCODE_NAMES.get(keycode, f"keyCode={keycode}")
    for line in reversed(out.splitlines()):
        if "injectKeyEvent" in line and "action=ACTION_DOWN" in line and name in line:
            match = re.search(r"eventTime=(\d+)", line)
            if match:
                state["seen"] = True
                return int(match.group(1))
    state["misses"] += 1
    return None

def android_uptime(tv, package=None, binary=None):
    """The Android uptime in ms, the clock the frame timestamps use.

    `dumpsys gfxinfo` prints it as "Uptime: <ms> Realtime: <ms>". /proc/uptime is NOT the same
    clock: it counts the time the device spent suspended, so it runs hours ahead of the frames.
    """
    what = f"dumpsys gfxinfo {package}" if package else "dumpsys gfxinfo"
    out = tv.shell(what, retry=True)
    match = re.search(r"^Uptime:\s*(\d+)", out, re.M)
    return int(match.group(1)) if match else None


def measure_key(tv, keycode, binary=None, package=None, frame_time=False):
    """Inject one key and return (response_ms, movement_ms, frames, janky) or None."""
    package = package or tv.package_of(tv.home_component())
    # The reset zeroes the gfxinfo counters. Without it, the previous key's frame would still be
    # in the window and the "first frame after the key" would be the previous key's.
    reset_out = tv.shell(f"dumpsys gfxinfo {package} reset")
    t_before = None
    match = re.search(r"^Uptime:\s*(\d+)", reset_out, re.M)
    if match:
        t_before = int(match.group(1))
    tv.shell(f"input keyevent {keycode}")
    time.sleep(1.0)
    stats = tv.shell(f"dumpsys gfxinfo {package} framestats", retry=True)
    t_after = None
    match = re.search(r"^Uptime:\s*(\d+)", stats, re.M)
    if match:
        t_after = int(match.group(1))
    if frame_time:
        # --frame-time: for a TV that never logs injected keys and where starting `input` takes so long
        # that the time from just before the key is useless (about 480 ms on a Sony BRAVIA UR3). The
        # reacting frame is timed from its own intended vsync: how long the launcher took to produce
        # the answer, without the key's way to the app. Not comparable with the default numbers.
        if t_before is None:
            return None
        rows = sorted(frame_rows(stats), key=lambda row: row[2])
        rows = [row for row in rows if row[0] == 0 and row[2] >= t_before * 1_000_000]
        if not rows:
            return None
        start, last, prev = rows[0][1], rows[0][2], rows[0][1]
        for _, intended, completed in rows[1:]:
            if (intended - prev) / 1e6 > 50:
                break
            last, prev = completed, max(prev, intended)
        return ((rows[0][2] - start) / 1e6, (last - start) / 1e6) + frame_totals(stats)
    t0 = key_event_time(tv, keycode, binary)
    # The log line is only trusted when it falls inside the window between the reset (before the
    # key) and the dump (after it). A line left over from an earlier key is outside the window
    # and would give a latency of seconds.
    if t0 is None or (t_before is not None and t0 < t_before) \
            or (t_after is not None and t0 > t_after):
        t0 = t_before
    if t0 is None:
        return None
    # gfxinfo emits a PROFILEDATA block per window, not one global timeline.
    # Pick the first completion and movement gap in time order across those blocks.
    rows = sorted(frame_rows(stats), key=lambda row: row[2])
    threshold = t0 * 1_000_000
    first = last = prev = None
    for flags, intended, completed in rows:
        if flags != 0 or completed < threshold:
            continue
        if first is None:
            first, last, prev = completed, completed, intended
            continue
        if (intended - prev) / 1e6 > 50:      # a gap: the movement is over
            break
        last, prev = completed, max(prev, intended)
    if first is None:
        return None
    # A key that moves nothing (the end of a row, the focus on the top bar) leaves the next
    # frame, caused by something else, to be measured as its answer. An Android TV answers in
    # 16 to 33 ms, so a first frame that only finishes more than 150 ms after the key is not the
    # answer to it: the key had no visual reaction and is left out of the numbers.
    if (first - threshold) / 1e6 > 150:
        return None
    return ((first - threshold) / 1e6, (last - threshold) / 1e6) + frame_totals(stats)


def frame_totals(stats):
    """(frames, janky frames) of the whole process."""
    # gfxinfo prints process-wide totals before the per-window summaries. Keep those totals,
    # not the last window's counts: a hidden window can have no frames at all.
    frames = re.search(r"^Total frames rendered:\s*(\d+)", stats, re.M)
    janky = re.search(r"^Janky frames:\s*(\d+)", stats, re.M)
    return (int(frames.group(1)) if frames else 0, int(janky.group(1)) if janky else 0)


def clear_log(tv, binary=None):
    tv.shell("logcat -c -b main")


def frame_rows(framestats):
    """The PROFILEDATA rows as (flags, intended_vsync_ns, completed_ns)."""
    rows = []
    inside = False
    columns = None
    for line in framestats.splitlines():
        if "---PROFILEDATA---" in line:
            inside = not inside
            columns = None
            continue
        if not inside:
            continue
        parts = [part.strip() for part in line.split(",")]
        if columns is None:
            # Android versions add fields; the header names stay the same.
            try:
                columns = [parts.index(name) for name in ("Flags", "IntendedVsync", "FrameCompleted")]
            except ValueError:
                pass
            continue
        try:
            rows.append(tuple(int(parts[index]) for index in columns))
        except (ValueError, IndexError):
            continue
    return rows


def other_app(tv):
    """An app to send the TV to, so the launcher really starts cold: --app when given, else the TV's
    Settings, else the first leanback app that isn't the launcher. tools/trace.py picks its own the same way.

    Settings is found by the action it answers, not by a hardcoded activity: the activity name differs
    between manufacturers (com.android.tv.settings/.MainSettings on Google TV, others elsewhere).
    Never the chooser: a plain LAUNCHER lookup resolves to android's ResolverActivity, a dialog, on a
    TCL C755 and a HOTACK L018 projector, and the run then measured against that dialog.
    """
    if tv._other_app:
        return tv._other_app
    launcher = tv.package_of(tv.home_component() or "")
    candidates = tv.shell(
        "cmd package resolve-activity --brief -a android.settings.SETTINGS", retry=True).splitlines()
    candidates += tv.shell("cmd package query-activities --brief -a android.intent.action.MAIN "
                           "-c android.intent.category.LEANBACK_LAUNCHER", retry=True).splitlines()
    for line in candidates:
        line = line.strip()
        if COMPONENT.match(line) and not line.startswith(("android/", launcher + "/")) \
                and "Resolver" not in line:
            tv._other_app = line
            return line
    return None


def accessibility_services(tv, package):
    """The accessibility services enabled for a package, as the setting holds them."""
    out = tv.shell("settings get secure enabled_accessibility_services", retry=True)
    return [part.strip() for part in out.split(":") if part.strip().startswith(package + "/")]


def _norm_component(component):
    """`pkg/pkg.Classe` and `pkg/.Classe` are the same component; normalise so it is not added twice."""
    if "/" not in component:
        return component
    package, cls = component.split("/", 1)
    if cls.startswith(package + "."):
        return package + "/" + cls[len(package):]
    return component


def restore_accessibility(tv, package, services):
    """Put back the accessibility services a force-stop took down.

    `am force-stop` kills the process the service lives in, and on some TVs it also **removes that
    package's services** from `enabled_accessibility_services` — they do not come back when the
    launcher starts again. Reported on a TCL 55C715 (#503) and reproduced on a TCL BeyondTV2
    (Android TV 9): the setting went from one service to empty after a single stop.

    The list is a colon-separated set shared by every app, so this **appends** what is missing
    instead of writing each service on its own: `settings put secure enabled_accessibility_services
    <one service>` replaces the whole list, which would wipe the launcher's other services and any
    other app's.
    """
    if not services:
        return
    current = tv.shell("settings get secure enabled_accessibility_services", retry=True).strip()
    if current == "null":
        current = ""
    merged = [part for part in current.split(":") if part]
    known = {_norm_component(part) for part in merged}
    added = False
    for service in services:
        if _norm_component(service) not in known:
            known.add(_norm_component(service))
            merged.append(service)
            added = True
    if added:
        tv.shell("settings put secure enabled_accessibility_services " + ":".join(merged))
        tv.shell("settings put secure accessibility_enabled 1")
        time.sleep(2)  # the system binds a newly listed service within a second or so
    # Listed is not the same as bound. On a TCL 43C645 (Smart TV Pro, G03_4K_GB, Android 11) the
    # force-stop takes HomeKeyService off the list, the write above puts it back, and the system still
    # does not bind it: the remote's app buttons stayed dead after a run until tools/theme.sh was
    # pushed again. Where accessibility is switched off the helper is not meant to be bound, so that
    # is left alone.
    if tv.shell("settings get secure accessibility_enabled", retry=True).strip() != "1":
        return
    if unbound_helpers(tv, package, services):
        rebind_accessibility(tv, merged)


def unbound_helpers(tv, package, services):
    """The services of `services` that the system has not bound, as Activity Manager reports them.

    tools/theme_restart.py already reads a completed binding out of `dumpsys activity services`,
    by component rather than by the localised label `dumpsys accessibility` prints, so this asks it.
    """
    here = str(Path(__file__).resolve().parent)
    if here not in sys.path:
        sys.path.insert(0, here)
    import theme_restart
    user = tv.shell("am get-current-user", retry=True).strip()
    user = int(user) if user.isdecimal() else 0
    bound = theme_restart.bound_services(
        tv.shell(f"dumpsys activity services {package}", retry=True), user)
    return [service for service in services
            if not theme_restart.components(_norm_component(service)).keys() <= bound]


REBIND_DONE = "__CYT_REBIND_DONE__"


def rebind_accessibility(tv, merged):
    """Make the system bind the listed services again: empty the list, wait, write it back.

    Android binds an accessibility service when the list changes, so the same value written over
    itself does nothing. tools/theme_restart.py does this after every theme push, with the
    two-second gap a TCL G05 needs (#994). It is one command with a trap, so the TV puts the list
    back on its own if the connection drops in the gap: a host-side sleep could leave every
    accessibility service on the set switched off.

    The two writes that put things back are chained with `&&`, the trap is only cleared once both
    went through, and the command ends by printing REBIND_DONE: `tv.shell()` hands back the output
    and not the TV shell's exit status, as theme_restart.py's own marker works around. Without the
    marker the restore did not finish (the trap tries once more on its way out), so this raises
    rather than letting a run end with the key helpers off the list.
    """
    put = "settings put secure"
    restore = (f"{put} enabled_accessibility_services {shlex.quote(':'.join(merged))} && "
               f"{put} accessibility_enabled 1")
    out = tv.shell(f"cyt_restore() {{ {restore}; }}; trap cyt_restore EXIT; "
                   "trap 'cyt_restore; exit 1' HUP INT TERM; "
                   f"{put} enabled_accessibility_services ''; {put} accessibility_enabled 0; sleep 2; "
                   f"cyt_restore && trap - EXIT HUP INT TERM && echo {REBIND_DONE}")
    if REBIND_DONE not in out.split():
        raise RuntimeError(
            "The key helpers could not be put back on the accessibility list after the cold start "
            "(the TV refused the write, or its answer was lost). The remote's app buttons may do "
            "nothing until the theme is pushed again with tools/theme.sh, or the helpers are "
            "switched on in Settings > Accessibility.")


def cold_start(tv, component, repeats):
    """The `am start -W` WaitTime of the launcher, in ms.

    The accessibility services are put back **after** the measurement, not before. Writing that
    setting makes the system bind the service, which starts the launcher's process — the one thing a
    cold start must not have. Restoring first turned every "cold" start into a warm one.
    """
    values = []
    other = other_app(tv)
    if not other:
        print("Could not find another app to switch to; the cold start is not measured.")
        return values
    package = tv.package_of(component)
    # Read once, before the first stop: the force-stop clears the setting on these TVs, so after the
    # first run there would be nothing left to read.
    services = accessibility_services(tv, package)
    try:
        for _ in range(repeats):
            # Reuse Settings even if its task was first opened with ACTION_SETTINGS.
            # A component-only start can otherwise stack another activity on every run.
            tv.shell(f"am start -W --activity-reorder-to-front -n {other}")
            time.sleep(2)
            tv.shell(f"am force-stop {package}")
            time.sleep(3)
            # An explicit component alone creates a regular task. Start the HOME task,
            # so the next Home press cannot create a second launcher instance.
            out = tv.shell(f"am start -W -a android.intent.action.MAIN "
                           f"-c android.intent.category.HOME -n {component}")
            match = re.search(r"WaitTime:\s*(\d+)", out)
            if match:
                values.append(int(match.group(1)))
            time.sleep(3)
    finally:
        restore_accessibility(tv, package, services)
    return values


def return_to_home(tv, component, repeats, frame_time=False):
    """How long the launcher takes to be back in front after the HOME key, in ms.

    With `frame_time` (a TV that does not log injected keys) the HOME intent is timed by `am start -W`
    instead: its TotalTime, until Home's first frame."""
    values = []
    other = other_app(tv)
    if not other:
        print("Could not find another app to switch to; the return to Home is not measured.")
        return values
    # AM/WM resume events identify the activity by its full class name, even when the
    # resolved component abbreviates it as pkg/.Class.
    class_name = component.split("/", 1)[1] if "/" in component else component
    if class_name.startswith("."):
        class_name = component.split("/", 1)[0] + class_name
    for _ in range(repeats):
        tv.shell(f"am start -W --activity-reorder-to-front -n {other}")
        time.sleep(3)
        if frame_time:
            out = tv.shell("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME")
            total = re.search(r"^\s*TotalTime:\s*(\d+)", out, re.M)
            if total:
                values.append(int(total.group(1)))
            time.sleep(2)
            continue
        clear_log(tv)
        tv.shell("input keyevent 3")
        time.sleep(3)
        out = tv.shell("logcat -d -b main -b events -v epoch | grep -e injectKeyEvent "
                       "-e am_on_resume_called -e wm_on_resume_called", retry=True)
        key_at = resume_at = None
        for line in out.splitlines():
            # The log indents its lines, so the timestamp is not at the start of the line.
            # Both timestamps have to come from the same clock: the log's own column is in
            # epoch seconds, while the eventTime inside the KeyEvent is in uptime
            # milliseconds. Mixing them gives a negative or absurd difference.
            stamp = re.search(r"^[\s]*(\d+\.\d+)\s", line)
            if "injectKeyEvent" in line and "KEYCODE_HOME" in line and key_at is None:
                if stamp:
                    key_at = float(stamp.group(1))
            # The LAST resume of the launcher after the key, not the first: the buffer can
            # still hold a resume from before the key was pressed.
            resumed = re.search(r"\b(?:am|wm)_on_resume_called:\s*\[[^,]*,\s*([^,]+),", line)
            if resumed and resumed.group(1).strip() == class_name and stamp and key_at is not None:
                if float(stamp.group(1)) >= key_at:
                    resume_at = float(stamp.group(1))
        if key_at is not None and resume_at is not None:
            values.append(int((resume_at - key_at) * 1000))
    return values


def launcher_pid(tv, package):
    """The pid of the launcher process, or None."""
    out = tv.shell(f"pidof {package}", retry=True).strip()
    if not out:
        return None
    return out.split()[0]


def idle_cpu(tv, package, seconds):
    """The CPU of the whole device and of the launcher, over `seconds`, from /proc/stat."""
    def sample():
        return tv.shell("head -1 /proc/stat; cat /proc/[0-9]*/stat /proc/uptime 2>/dev/null",
                        retry=True).splitlines()

    def uptime(lines):
        # /proc/uptime is the only two-number line: elapsed seconds, then summed CPU idle seconds.
        for line in lines:
            match = re.fullmatch(r"(\d+(?:\.\d+)?)\s+\d+(?:\.\d+)?", line.strip())
            if match:
                return float(match[1])
        return None

    def parse(lines):
        for line in lines:
            if line.startswith("cpu "):
                fields = [int(x) for x in line.split()[1:]]
                # guest and guest_nice are already included in user and nice.
                return (sum(fields[:8]), fields[3] + fields[4])
        return None

    def process_ticks(lines, pid):
        """utime + stime of one pid, in clock ticks."""
        prefix = f"{pid} ("
        for line in lines:
            if line.startswith(prefix):
                # comm is printed verbatim inside parentheses and may itself contain ')'.
                # The last ')' ends it; state and the numeric counters follow.
                parts = line[line.rindex(")") + 2:].split()
                if len(parts) > 12:
                    return int(parts[11]) + int(parts[12])
        return None

    # The ticks are in USER_HZ (100 on Android). The percentage is of ONE core, like `top` shows.
    ticks_per_second = 100
    before = sample()
    pid = launcher_pid(tv, package)
    before_ticks = process_ticks(before, pid) if pid else None
    before_cpu = parse(before)
    time.sleep(seconds)
    after = sample()
    after_cpu = parse(after)
    after_ticks = process_ticks(after, pid) if pid else None
    if not before_cpu or not after_cpu:
        return None, None
    total = after_cpu[0] - before_cpu[0]
    idle = after_cpu[1] - before_cpu[1]
    device = 0.0 if total == 0 else 100 * (1 - idle / total)
    launcher = None
    before_time, after_time = uptime(before), uptime(after)
    # The PID query, ADB round trips and host scheduling also lie between the counter reads.
    # Dividing by the requested sleep alone overstates usage on a slow connection. Use the TV's
    # own elapsed time from the same snapshots; without it the launcher percentage is unknown.
    if (before_ticks is not None and after_ticks is not None
            and before_time is not None and after_time is not None and after_time > before_time):
        launcher = 100 * (after_ticks - before_ticks) / (ticks_per_second * (after_time - before_time))
    return device, launcher


def pss_of(tv, package):
    out = tv.shell(f"dumpsys meminfo {package}", retry=True)
    match = re.search(r"^\s*TOTAL(?: PSS)?:\s+(\d+)\b", out, re.M)
    return int(match.group(1)) // 1024 if match else None


def stats(values):
    if not values:
        return {"p50": None, "p95": None, "p99": None, "max": None, "n": 0}
    ordered = sorted(values)
    def pick(fraction):
        index = min(len(ordered) - 1, int(len(ordered) * fraction + 0.999) - 1)
        return ordered[max(0, index)]
    return {"p50": statistics.median(ordered), "p95": pick(0.95),
            "p99": pick(0.99), "max": ordered[-1], "n": len(ordered)}


def staging_file(folder, name):
    """A new file beside the result, named so no run can collide with another, opened for writing.

    The name is random and created with O_EXCL, not a fixed `result.json.part`: `open()` on a name
    that is already there follows an alias, so a hardlink to the earlier result truncated it before
    the write and a symlink wrote through to whatever it pointed at. O_EXCL refuses a path that
    exists, symlink or not, and the mode is the one `open()` on the result used to leave (0666,
    masked by the umask), so a fresh result keeps the permissions it had.
    """
    for _ in range(8):
        stage = os.path.join(folder, f".{name}.{uuid.uuid4().hex[:8]}.part")
        try:
            fd = os.open(stage, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o666)
        except FileExistsError:
            continue
        return stage, os.fdopen(fd, "w", encoding="utf-8")
    raise OSError(errno.EEXIST, "no free staging name beside the result")


def write_result(path, result):
    """Write result.json, or return the OSError that stopped it and leave the earlier one alone.

    `open(path, "w")` truncates before it writes, so a write that cannot be finished - a disk that
    filled up during the minutes the run takes, which is the failure the caller's message is about -
    took the result.json of the run before with it and left a half file under the name a reader
    opens. The numbers of that earlier run cannot be measured again the same way, so the write goes
    to a staging file this run owns and is renamed into place, the way tools/trace.py's --out and
    tools/recovery.py's record already write theirs: either the new result.json is complete, or the
    one that was there is untouched, with its mode as well as its bytes - a successful write used to
    leave the earlier file's permissions where `open()` found them, and a fresh staging file does not.

    A staging file a killed run left behind is not touched by the next run, which writes its own
    name; it is the only thing an interrupted write can leave in the folder.
    """
    folder, name = os.path.split(path)
    try:
        mode = stat.S_IMODE(os.stat(path).st_mode)
    except OSError:
        mode = None   # no earlier result to match, so the new file takes the usual mode
    stage = None
    try:
        stage, handle = staging_file(folder, name)
        with handle:
            json.dump(result, handle, indent=2)
        if mode is not None:
            os.chmod(stage, mode)
        os.replace(stage, path)
        stage = None
    except OSError as e:
        if stage is not None:
            try:
                os.unlink(stage)
            except OSError:
                pass   # the folder went away with it: nothing to clean
        return e
    return None


def out_dir(value):
    """`--out-dir` as typed, or an argparse error before the TV is opened.

    The folder may not exist yet: bench.py creates it. What it cannot do is write into a file, run
    through a file, or nowhere - os.makedirs() answered those with a traceback after the TV had
    already been asked which component answers HOME and what version it runs, at the start of a run
    that then measured nothing. The same rule as tools/trace.py's --out (docs/workflows/perf-ab.md's
    three tools), and the same reason for judging it in argparse: it costs nothing and it happens
    first.
    """
    if not value:
        raise argparse.ArgumentTypeError("needs a folder to write the results into")
    if os.path.exists(value) and not os.path.isdir(value):
        raise argparse.ArgumentTypeError(f"{value} is a file, not a folder to write the results into")
    # makedirs() creates the whole chain, so the nearest folder that is already there decides whether
    # it can: a file anywhere above the last part is NotADirectoryError whatever follows it.
    existing = os.path.dirname(os.path.abspath(value))
    while existing and not os.path.exists(existing):
        parent = os.path.dirname(existing)
        if parent == existing:
            break
        existing = parent
    if os.path.exists(existing) and not os.path.isdir(existing):
        raise argparse.ArgumentTypeError(
            f"{value} runs through {existing}, which is a file, not a folder")
    return value


def main():
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--host", default=os.environ.get("TV_HOST"),
                        help="TV address, IP or IP:port (or set TV_HOST)")
    # Left as typed: tools/tv.py parses TV_HOST/TV_PORT when TV._connect imports it, refuses a port that
    # is not 1..65535 there, and splits the port out of the address. int() here ran before any of that,
    # so TV_PORT=abc (or an empty TV_PORT, which tools/tv.py reads as 5555) was a ValueError traceback.
    parser.add_argument("--port", default=os.environ.get("TV_PORT") or "5555",
                        help="the TV's ADB port (or set TV_PORT); default 5555")
    parser.add_argument("--keys", type=int, default=36, help="keys per series")
    parser.add_argument("--series", type=int, default=3, help="how many series")
    parser.add_argument("--cold", type=int, default=5, help="cold starts")
    parser.add_argument("--returns", type=int, default=10, help="returns to Home")
    parser.add_argument("--idle", type=int, default=60, help="idle seconds")
    parser.add_argument("--out-dir", type=out_dir, default="bench-results",
                        metavar="DIR", help="where to write the results (default bench-results)")
    parser.add_argument("--frame-time", action="store_true",
                        help="for a TV that does not log injected keys: time the reacting frame from its own "
                             "vsync, and the return to Home with `am start -W` (not comparable with the default)")
    parser.add_argument("--app", metavar="COMPONENT",
                        help="the app to leave Home for, as package/activity (default: found on the TV)")
    args = parser.parse_args()
    if args.app and not COMPONENT.match(args.app):
        parser.error(f"--app needs package/activity, not {args.app!r}")
    # Each of these five is a count of what the run measures, and zero of one measures nothing there
    # while the run still exits 0: --series 0 and --keys 0 wrote a result.json whose key numbers are
    # all null, and --cold 0 / --returns 0 the same for their fields, which in that file cannot be
    # told apart from a TV that does not report them. --idle is worse than silent: idle_cpu() divides
    # by the seconds, so 0 was a ZeroDivisionError and a negative one a ValueError out of time.sleep,
    # both after the keys, the cold starts, the returns and the 20 s settle - a full run's numbers
    # gone, with the traceback and exit 1 that a run which wrote nothing returns. Judged here, before
    # the host is looked at and before the venv re-exec, the way --out-dir and tools/trace.py's --runs
    # are; no run loses a capability, since a TV that cannot do a cold start already reports null.
    for option, unit in (("keys", "keys per series"), ("series", "series"),
                         ("cold", "cold starts"), ("returns", "returns to Home")):
        if getattr(args, option) < 1:
            parser.error(f"--{option} is the number of {unit}: pass at least 1, not {getattr(args, option)}")
    if args.idle < 1:
        parser.error(f"--idle is the number of idle seconds: pass at least 1, not {args.idle}")
    if args.idle > 86400:
        parser.error(f"--idle is the number of idle seconds: pass at most 86400, not {args.idle}")
    if not args.host:
        # Nothing has been measured: a run with no address is the 2 the docstring gives a run that never
        # got as far as the TV, not the 1 a run keeps when its numbers exist and result.json could not be
        # written. The line names both ways to pass the address, the two this run was given.
        print("bench.py needs the TV's address: pass --host <ip> (or set TV_HOST). Nothing was "
              "measured, and nothing was written.", file=sys.stderr)
        raise SystemExit(2)
    venv = venv_python()
    if importlib.util.find_spec("adb_shell") is None and venv and not os.environ.get(VENV_MARKER):
        # Started with a Python that lacks adb_shell: run again once under the project's venv, which has it.
        # Marked in the environment rather than comparing realpaths: tools/venv/bin/python is usually a
        # symlink to the very interpreter that started this run.
        os.environ[VENV_MARKER] = "1"
        cmd = [venv, "-I", os.path.abspath(__file__), *sys.argv[1:]]
        if os.name == "nt":
            # No exec on Windows: os.execv starts a second process, and the shell takes its prompt back.
            sys.exit(subprocess.call(cmd))
        os.execv(venv, cmd)

    tv = TV(args.host, args.port)
    atexit.register(tv.close)
    tv._other_app = args.app
    component = tv.home_component()
    if not component:
        raise SystemExit("no component answers HOME on this TV")
    package = tv.package_of(component)
    version = tv.version_of(package)
    try:
        os.makedirs(args.out_dir, exist_ok=True)
    except OSError as e:
        # --out-dir itself was judged in argparse; a folder that exists but cannot be created into
        # (a read-only checkout, a full disk) is only knowable here. Say it before a run of several
        # minutes measures keys for a folder that will not take the result; the TV was only read.
        print(f"cannot create {args.out_dir}: {e.strerror or e}. Nothing was measured, and nothing "
              "on the TV was changed.", file=sys.stderr)
        return 2

    print(f"Launcher: {component} ({version})")
    print(f"Keys: {args.series} x {args.keys}; writing to {args.out_dir}")

    samples = []
    for series in range(1, args.series + 1):
        print(f"Series {series}/{args.series}")
        tv.shell("input keyevent 3")
        time.sleep(3)
        # Start on the first grid row, not on the top bar: at the end of the top bar a Right
        # moves nothing and renders no frame, and that key cannot be measured.
        tv.shell("input keyevent 20")
        time.sleep(2)
        if not tv.is_in_front(package):
            print("The launcher is not the focused window; the keys would measure nothing.")
            print(f"Focused: {tv.focused_window()}")
            return 1
        for index in range(args.keys):
            keycode = DEFAULT_SEQUENCE[index % len(DEFAULT_SEQUENCE)]
            measured = measure_key(tv, keycode, package=package, frame_time=args.frame_time)
            if measured is None:
                samples.append({"series": series, "key": keycode, "measured": False})
                continue
            response, movement, frames, janky = measured
            samples.append({"series": series, "key": keycode, "measured": True,
                            "response_ms": round(response, 1),
                            "movement_ms": round(movement, 1),
                            "frames": frames, "janky": janky})

    measured = [s for s in samples if s.get("measured")]
    responses = [s["response_ms"] for s in measured]
    movements = [s["movement_ms"] for s in measured]
    frames = sum(s.get("frames", 0) for s in measured)
    janky = sum(s.get("janky", 0) for s in measured)

    print("Cold starts")
    colds = cold_start(tv, component, args.cold)
    print("Returns to Home")
    returns = return_to_home(tv, component, args.returns, frame_time=args.frame_time)
    print(f"Idle {args.idle}s")
    tv.shell("input keyevent 3")
    time.sleep(20)
    device_cpu, launcher_cpu = idle_cpu(tv, package, args.idle)
    pss = pss_of(tv, package)

    result = {
        "launcher": component, "version": version, "package": package,
        "host": args.host,
        "timing": "frame" if args.frame_time else "key",
        "environment": {
            "android_release": tv.shell("getprop ro.build.version.release", retry=True).strip(),
            "sdk": tv.shell("getprop ro.build.version.sdk", retry=True).strip(),
            "model": tv.shell("getprop ro.product.model", retry=True).strip(),
            "fingerprint": tv.shell("getprop ro.build.fingerprint", retry=True).strip(),
        },
        "keys": {"series": args.series, "per_series": args.keys,
                 "measured": len(measured), "lost": len(samples) - len(measured)},
        "response_ms": stats(responses),
        "movement_ms": stats(movements),
        "jank_pct": round(100 * janky / frames, 2) if frames else None,
        "frames": frames, "janky_frames": janky,
        "cold_start_ms": stats(colds),
        "return_to_home_ms": stats(returns),
        "idle_cpu_pct": round(device_cpu, 1) if device_cpu is not None else None,
        "idle_launcher_cpu_pct": round(launcher_cpu, 1) if launcher_cpu is not None else None,
        "pss_mb": pss,
        "samples": samples,
    }
    path = os.path.join(args.out_dir, "result.json")
    summary = {k: v for k, v in result.items() if k != "samples"}
    failed = write_result(path, result)
    if failed is not None:
        # The folder was writable when the run started - it can be removed, or fill up, during the
        # minutes it measures. The numbers were measured on the TV and cannot be measured again the
        # same way, so they are printed: this is the only copy, and exit 1 says the file is not it.
        # The write goes through a part file, so the result.json of an earlier run is still there.
        print(json.dumps(summary, indent=2))
        print(f"cannot write {path}: {failed.strerror or failed}. The result.json that was already "
              "in that folder is left as it was: the numbers above are this run's only copy.",
              file=sys.stderr)
        return 1
    print(json.dumps(summary, indent=2))
    print(f"Written: {path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
