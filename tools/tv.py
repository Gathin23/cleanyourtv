#!/usr/bin/env python3
"""Minimal ADB-over-TCP client for an Android TV using adb_shell (no adb binary needed).

Set TV_HOST to the TV's IP (or IP:port). Usage:
    tv.py --probe                      connect and print model / Android version
    tv.py <shell command...>           run one shell command
    tv.py --screenshot <local.png> [KEY ...] [--wait SECONDS]
                                       capture the screen on the TV, then pull it; press remote keys first
    tv.py --batch < commands.txt       one command per line, same connection
    tv.py --push <local> <remote>      small files only (see b64push.py for larger ones)
    tv.py --pull <remote> <local>
    tv.py --reboot                     return once the reboot request is accepted; the TV may still be restarting
    tv.py --help                       this text; needs neither the venv nor a TV

Exit status: 0 the command ran (the TV's own answer is in its output), or the reader stopped reading that
answer before it was all out (a pager, `head`: the run printed as far as they read, which is not a
failure), 1 the screenshot came back empty or failed, a pull the TV did not send (the local file is left
as it was), a push the TV refused (what it said, and that the file there may be incomplete), or a
command's answer was lost when the TV dropped the connection,
2 it was refused before anything ran on the TV - a flag it does not have, one of its own with the wrong
number of words, a local path that cannot be used, a port it could not open, or a TV_HOST that is a URL
or a path instead of the TV's address. A flag and its count are
judged before TV_HOST is read, so a typo names the usage instead of the TV's address.
Batch input must be UTF-8 without NUL bytes; the whole list is checked before connecting.

Set TV_ADB_BINARY to the Google adb executable to use an already connected, paired transport
(including encrypted Wireless debugging). See tools/native-adb.md.
"""
import errno
import io
import os
import re
import shutil
import subprocess
import sys
import time


def stopped_reading():
    """What a run answers when the reader closed the pipe before the answer was all out.

    `tv.py <command> | head` or `| less` quits at the first screen, and the answer here is the TV's own
    output, which for dumpsys or logcat is longer than the pipe the two share: the write then fails with
    BrokenPipeError, which used to leave the reader a traceback and exit 1 - the status this docstring
    keeps for a command whose answer was lost, or a screenshot or push that failed, none of which
    happened. The command had already run on the TV and its answer was printed as far as the reader read,
    so this is the 0 the docstring gives a command that ran.

    stdout is pointed at /dev/null before returning, because the interpreter flushes it again at exit and
    would print "Exception ignored in: ... BrokenPipeError" onto the stderr of a run that went fine.
    """
    try:
        os.dup2(os.open(os.devnull, os.O_WRONLY), sys.stdout.fileno())
    except (AttributeError, OSError, ValueError):
        pass
    return 0


WINDOWS = os.name == "nt"


def reader_gone(e):
    """True when e is the reader of stdout having gone: BrokenPipeError, or EINVAL from a pipe on Windows."""
    return isinstance(e, BrokenPipeError) or (WINDOWS and getattr(e, "errno", None) == errno.EINVAL)


# -h/--help before the adb_shell imports and before TV_HOST is read: the usage is the first thing a
# reader types at a script they do not know, and it needs neither the venv nor a TV. The TV_HOST check
# below exits at import time, so a flag handled after it could never print anything but that error.
if sys.argv[1:2] and sys.argv[1] in ("-h", "--help"):
    try:
        print((__doc__ or "").strip())
        sys.stdout.flush()
    except OSError as e:
        if not reader_gone(e):
            raise
        sys.exit(stopped_reading())
    sys.exit(0)

USAGE = """usage:
    tv.py --probe
    tv.py --screenshot <local.png> [KEY ...] [--wait SECONDS]
    tv.py --push <local> <remote>
    tv.py --pull <remote> <local>
    tv.py --batch < commands.txt
    tv.py --reboot
    tv.py --help
    tv.py <shell command...>
"""
# Arguments each known flag takes, the flag included. The shell branch takes anything, so a flag
# with the wrong count listed here is a typo, not a command for the TV.
# --screenshot takes its file and then any number of keys, so it is checked by screenshot_args instead.
ARITY = {"--probe": 1, "--push": 3, "--pull": 3, "--batch": 1, "--reboot": 1}


def usage_error(message):
    sys.stderr.write(f"{message}\n{USAGE}")
    sys.exit(2)


def check_flags(args):
    """A flag tv.py does not have, or one of its own with the wrong number of words, before TV_HOST.

    The TV_HOST check below exits at import time, so a command line that is wrong could only ever be
    answered with the TV's address: `--proob` and `--push only-two.apk` both printed "Set TV_HOST to
    your TV's IP address" and exited 1 - the status this client keeps for a command the TV ran and
    failed, while the docstring's 2 is "refused before anything ran on the TV" - and the reader who
    set the address they were told to set then got the usage. A typo in a flag is answered from the
    usage, which needs neither the venv nor a TV, so it is judged here beside -h/--help.
    """
    if args and args[0] in ARITY and len(args) != ARITY[args[0]]:
        sys.stderr.write(USAGE)
        sys.exit(2)
    if not args or not args[0].startswith("-"):
        return                      # a shell command, or the bare run that is a probe
    if args[0] == "--screenshot":
        if len(args) == 1:
            usage_error("--screenshot needs the file to save to")
        return
    if args[0] not in ARITY:
        usage_error(f"not a flag of tv.py: {args[0]!r}")


if __name__ == "__main__":
    # Only tv.py's own command line: recovery.py, privacy.py, bench.py and the tests import this file,
    # and the words their commands take are not this script's flags.
    check_flags(sys.argv[1:])

# The docs type `tools/tv.py ...`, which starts the first python3 on PATH, and that one seldom has
# adb_shell: the README installs it into tools/venv only. Run that way, tv.py starts again under the
# venv's Python, or says how to make the venv, instead of ending in a ModuleNotFoundError traceback.
# Only when run as a script: recovery.py, privacy.py, bench.py and the tests import this file and
# handle a missing client themselves.
try:
    from adb_shell.adb_device import AdbDeviceTcp
    from adb_shell.auth.keygen import keygen
    from adb_shell.auth.sign_pythonrsa import PythonRSASigner
except ImportError as e:
    if __name__ != "__main__":
        raise
    _dir = os.path.join(os.path.dirname(os.path.abspath(__file__)), "venv")
    _venv = next((p for p in (os.path.join(_dir, "bin", "python"), os.path.join(_dir, "Scripts", "python.exe"))
                  if os.path.isfile(p)), None)
    # Once only, marked in the environment: a venv that lacks adb_shell as well gets the message below
    # rather than another run of itself.
    if _venv and not os.environ.get("CLEANYOURTV_TV_PY_VENV"):
        os.environ["CLEANYOURTV_TV_PY_VENV"] = "1"
        _args = [_venv, "-I", os.path.abspath(__file__), *sys.argv[1:]]
        if os.name == "nt":
            # No exec on Windows: os.execv starts a second process, and the shell takes its prompt back.
            sys.exit(subprocess.call(_args))
        os.execv(_venv, _args)
    _make = (r"python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt"
             if os.name == "nt" else
             "python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt")
    sys.exit(f"tools/tv.py needs the packages in tools/requirements.txt ({e}).\nrun: {_make}")

# Windows consoles often use an old code page (cp1251, cp1252 and others) that cannot print every character
# in dumpsys output. Python then stops with an error in the middle. disable.ps1 reads this output to see if
# setupwraith owns the Wi-Fi network, so print a replacement character instead of stopping.
for _stream in (sys.stdout, sys.stderr):
    try:
        _stream.reconfigure(errors="replace")
    except (AttributeError, ValueError):
        pass

def split_host_port(endpoint):
    """Split host:port or [ipv6]:port into (host, port_or_none)."""
    if endpoint.startswith("["):
        end = endpoint.find("]")
        if end != -1:
            host = endpoint[1:end]
            rest = endpoint[end + 1:]
            if rest.startswith(":"):
                return host, rest[1:]
            return host, None
    elif endpoint.count(":") == 1:
        host, port = endpoint.split(":", 1)
        return host, port
    return endpoint, None


def address_problem(raw):
    """What makes TV_HOST something other than the TV's address, as the sentence to print, or None.

    An address is read out of a browser or copied off a page often enough that the two shapes it is
    never in are worth naming: a reader pastes `http://192.168.1.50`, or `192.168.1.50/` from the tail
    of a URL. split_host_port() then keeps `//192.168.1.50` as the port ("not a port number:
    '//192.168.1.50'") or hands `192.168.1.50/` to the socket, which answers "could not reach
    192.168.1.50/:5555 ([Errno -2] Name or service not known). Is the TV on and on this network?" - a
    mistake in the argument, reported against the TV, the Wi-Fi and the router. Neither a scheme nor a
    path is ever part of an address, in brackets for IPv6 or not.
    """
    if "://" in raw:
        return "that is a URL, not the TV's address"
    if "/" in raw:
        return "that is a path, not the TV's address"
    # A bracketed IPv6 address has to close its bracket, and only `:port` may follow it: split_host_port()
    # let `[fe80::1` go to the lookup as a host name named with the bracket, and dropped an x and the port
    # in `[fe80::1]x:5877`, asking `[fe80::1]` on 5555. Both were mistakes in the argument, reported against
    # the TV and its network. tools/adb-closed.py and tools/philips-api.py name the same two shapes (#4377,
    # #4385).
    if raw.startswith("["):
        end = raw.find("]")
        if end == -1 or (raw[end + 1:] and not raw[end + 1:].startswith(":")):
            return ("that is not the TV's address: an IPv6 address goes in brackets, closed, with only "
                    "a port after them, e.g. TV_HOST=[2001:db8::1]:5555")
    return None


# Stripped: an address copied off a page or out of a file often carries a space or a newline, and the
# socket read "192.168.1.50 " as a host name it could not find, so the TV and its network were blamed.
_raw_host = (os.environ.get("TV_HOST") or "").strip()
if not _raw_host:
    sys.exit("Set TV_HOST to your TV's IP address, e.g.  TV_HOST=192.168.1.50 tools/tv.py --probe\n"
             "(find it under Settings → Network, or look for the TV in `arp -a`)")
_problem = address_problem(_raw_host)
if _problem:
    # 2, like the flag refusals below: nothing reached the TV, and manage.py answers 2 for a run that asked
    # it nothing - a URL read as TV_HOST there would otherwise look like a command the TV refused (1).
    sys.stderr.write(f"TV_HOST={_raw_host!r}: {_problem}. Pass the address alone, e.g.  "
                     f"TV_HOST=192.168.1.50 tools/tv.py --probe\n")
    sys.exit(2)
HOST, _endpoint_port = split_host_port(_raw_host)
if not HOST:
    # `:5555` or `[]:5555`: a port with no address in front of it, which the socket answered as a TV it
    # could not reach.
    sys.stderr.write(f"TV_HOST={_raw_host!r} has no address before the port. Pass the TV's IP, e.g.  "
                     f"TV_HOST=192.168.1.50:5555 tools/tv.py --probe\n")
    sys.exit(2)
_port_str = _endpoint_port or os.environ.get("TV_PORT") or "5555"
try:
    PORT = int(_port_str)
    if not (1 <= PORT <= 65535):
        raise ValueError
except ValueError:
    sys.exit(f"not a port number: {_port_str!r}")
KEYDIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "adbkey")
KEY = os.path.join(KEYDIR, "adbkey")
# Reuse the stock adb key when the TV already trusts it (platform-tools / Android Studio users), so the
# "Allow USB debugging?" prompt doesn't come back a second time for this client. From #105. While
# tools/adbkey has no key, the stock key is the only one; once it has one, connect() offers both.
ADB_KEY = os.path.join(os.path.expanduser("~"), ".android", "adbkey")


def _readable(path):
    """Whether this account can open the file. On Windows, Controlled Folder Access (Windows Security >
    Ransomware protection) can leave tools/adbkey/adbkey under Documents visible but unopenable to an
    unknown python.exe: os.path.exists says yes and open() raises PermissionError, so `exists` alone
    kept the stock key out and get_signer() died opening the client's own."""
    try:
        with open(path):
            return True
    except OSError:
        return False


if not _readable(KEY) and os.path.exists(ADB_KEY) and os.path.exists(ADB_KEY + ".pub"):
    KEY = ADB_KEY


def restrict(path, mode=0o600):
    """Keep a private key, or its folder, to this account. Reported, never fatal: the key still works
    either way. Windows has no POSIX mode bits and ignores this."""
    try:
        os.chmod(path, mode)
    except OSError as e:
        print(f"warning: could not restrict permissions on {path}: {e}", file=sys.stderr)


def get_signer():
    # This key is an ADB credential: anyone who can read it gets a shell on every TV that has
    # accepted it, with no "Allow USB debugging?" prompt. adb_shell's keygen writes it with a plain
    # open(), so it lands at 0666 & ~umask, which is 0644 under the usual umask: readable by every
    # other account on the machine. Google's own adb keeps ~/.android/adbkey at 0600, so match that,
    # on every run, so a key written by an earlier version of this script is repaired too.
    # makedirs leaves a folder that already exists at its old mode (0755 from a tv.py older than
    # #491), so the folder is set to 0700 on every run as well.
    os.makedirs(KEYDIR, mode=0o700, exist_ok=True)
    restrict(KEYDIR, 0o700)
    if not os.path.exists(KEY):
        # Google's adb opens a new key under umask(077), so it is 0600 from the moment it exists, not
        # only after the chmod below. adb_shell writes the .pub in the same call, so that is 0600 as
        # well; only this script reads it.
        old_umask = os.umask(0o077)
        try:
            keygen(KEY)
        finally:
            os.umask(old_umask)
    if KEY != ADB_KEY:   # the stock key belongs to the user's own adb; don't touch its permissions
        restrict(KEY)
    with open(KEY) as f:
        priv = f.read()
    # The .pub is "<base64> <user@host>", and the comment is what os.getlogin() and
    # socket.gethostname() returned at keygen time. On a QNAP NAS that hostname once came
    # back as garbage bytes, and this read died with UnicodeDecodeError before any
    # connection - on a key the TV had already accepted. The blob before the space is ASCII
    # and is all the TV reads, so decode with replacements and keep the key: regenerating
    # the pair would throw away that acceptance and start the "Allow USB debugging?" dance
    # again.
    with open(KEY + ".pub", "rb") as f:
        pub = f.read().decode("utf-8", "replace")
    return PythonRSASigner(pub, priv)


def stock_signer():
    """The stock ~/.android/adbkey, to offer after tools/adbkey's key, or None.

    A tools/adbkey made before the TV approved the stock adb key kept a set that trusts that key
    `unauthorized` until the folder was deleted (#1526). adb_shell signs the TV's token with each key in
    turn, as the stock adb does with its keys, and sends the first key's public half (the "Allow USB
    debugging?" prompt) only when the TV accepts none. So a second key adds no prompt, and the prompt
    still asks for tools/adbkey's key. The stock key is only read, never chmod-ed, and one that cannot
    be read or parsed is left out rather than stopping a connection tools/adbkey's key can make."""
    if KEY == ADB_KEY or not (os.path.exists(ADB_KEY) and os.path.exists(ADB_KEY + ".pub")):
        return None
    try:
        with open(ADB_KEY) as f:
            priv = f.read()
        with open(ADB_KEY + ".pub") as f:
            pub = f.read()
        return PythonRSASigner(pub, priv)
    except Exception:   # unreadable (a `sudo adb` run can leave it root's), or not a key adb_shell parses
        return None


class NativeAdbError(RuntimeError):
    """The selected Google ADB transport is unavailable or an operation failed."""


class NativeAdbDevice:
    """The subset of adb_shell used by the tools, over an existing Google ADB transport.

    Every command selects the same explicit endpoint. Never select the first connected TV,
    change adbd's mode, or disconnect a transport another program may be using.
    """

    # b64push sizes its shell commands from this payload bound. A small value also
    # keeps adb's command-line arguments below Windows' process argument limit.
    max_chunk_size = 4096
    # A shell OPEN also carries the service prefix and its terminating NUL.
    max_shell_command_size = max_chunk_size - len(b"shell:\0")

    def __init__(self, binary, host, port, timeout):
        self.binary = binary
        self.serial = f"[{host}]:{port}" if ":" in host else f"{host}:{port}"
        self.timeout = float(timeout)
        if self._run(["get-state"]).strip() != "device":
            raise NativeAdbError(f"{self.serial} is not an authorized ADB transport; pair and connect it first.")

    def _run(self, args, timeout=None):
        limit = self.timeout if timeout is None else float(timeout)
        try:
            # Android shell text is UTF-8, including when the host uses a Windows code page.
            # `adb shell` forwards the caller's stdin to the TV, so a `while read` loop around tv.py lost its list.
            result = subprocess.run([self.binary, "-s", self.serial, *args], stdin=subprocess.DEVNULL,
                                    capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=limit)
        except subprocess.TimeoutExpired as e:
            raise NativeAdbError(f"Google ADB {args[0]} on {self.serial} timed out after {limit:g}s.") from e
        except OSError as e:
            raise NativeAdbError(f"Could not run Google ADB {self.binary!r}: {e}") from e
        if result.returncode:
            detail = result.stderr.strip() or result.stdout.strip() or f"exit {result.returncode}"
            raise NativeAdbError(f"Google ADB {args[0]} on {self.serial}: {detail}")
        return result.stdout

    def shell(self, command, read_timeout_s=None, **kwargs):
        # -T avoids a PTY; -x matches adb_shell's shell service: remote stderr is in the
        # returned text and a remote exit code is not mistaken for a transport failure.
        # Guards still see remote Error/Failure lines. No local shell interprets command.
        return self._run(["shell", "-T", "-x", command], read_timeout_s)

    def push(self, local, remote, transport_timeout_s=None, read_timeout_s=None, **kwargs):
        self._run(["push", os.fspath(local), os.fspath(remote)],
                  read_timeout_s if read_timeout_s is not None else transport_timeout_s)

    def pull(self, remote, local, transport_timeout_s=None, read_timeout_s=None, **kwargs):
        self._run(["pull", os.fspath(remote), os.fspath(local)],
                  read_timeout_s if read_timeout_s is not None else transport_timeout_s)

    def reboot(self):
        self._run(["reboot"])

    def close(self):
        pass  # Each subprocess is closed; leave the shared ADB server and transport alone.


def connect(timeout=120):
    binary = os.environ.get("TV_ADB_BINARY")
    if binary:
        return NativeAdbDevice(binary, HOST, PORT, timeout)
    dev = AdbDeviceTcp(HOST, PORT, default_transport_timeout_s=float(timeout))
    keys = [get_signer()]   # first, so the prompt asks for the same key as before
    stock = stock_signer()
    if stock is not None:
        keys.append(stock)
    dev.connect(rsa_keys=keys, transport_timeout_s=float(timeout), auth_timeout_s=timeout)
    return dev


def connect_error(e):
    """What to print when connect() raised `e`, or None for an error this has nothing to add to.

    A refused port and a Wireless debugging port used to end tv.py with a traceback, which says nothing
    about the port to use instead (#1578). connect() itself still raises: check.py (through
    recovery.connect()) and privacy.py catch its errors with wording and exit codes of their own, and
    recovery.py --save asks this same function through recovery.reach()."""
    if isinstance(e, NativeAdbError):
        return str(e)
    # Imported here rather than with the client above, so the stub adb_shell in the tests (adb_device
    # and auth only) still loads this file.
    from adb_shell.exceptions import AdbTimeoutError, InvalidCommandError, TcpTimeoutException
    target = f"{HOST}:{PORT}"
    # The way to port 5555 on a TV whose only network ADB is Wireless debugging (docs/TROUBLESHOOTING.md).
    pair = ("pair the TV once with the stock adb (`adb pair`, then `adb connect` to the port its Wireless "
            "debugging screen shows) and run `adb tcpip 5555`")
    reboot = ("Port 5555 usually closes at the next reboot; `adb connect` and `adb tcpip 5555` open it "
              "again, with no new pairing.")
    see = "See docs/TROUBLESHOOTING.md#connecting."
    if isinstance(e, InvalidCommandError) and "STLS" in str(e):
        # Android 11+ answers the handshake on its Wireless debugging port with STLS, a request for TLS.
        # adb_shell 0.4.4 (tools/requirements.txt) has no TLS, so no TV_HOST or TV_PORT gets past it - but
        # Google's own adb does, which is what TV_ADB_BINARY and tools/native-adb.md are for. Sending the
        # reader to `adb tcpip 5555` alone answered a question the repo already has a better answer to:
        # that opens the plaintext port the security section asks them to close.
        return (f"{target} is a Wireless debugging port: it asks for TLS, which tv.py cannot use.\n"
                f"Google's adb can use it: pair and connect with it once, then set TV_ADB_BINARY to that "
                f"adb and keep TV_HOST as it is (the Wireless debugging port) - this same tool then goes "
                f"through that paired connection, with nothing opened on 5555 "
                f"(tools/native-adb.md).\n"
                f"To use port 5555 instead, {pair}, then set TV_HOST to the TV's IP alone and leave TV_PORT "
                f"unset. {reboot} {see}")
    if isinstance(e, ConnectionRefusedError):
        return (f"{target} refused the connection: nothing listens for ADB there, so network ADB is off "
                f"or on another port.\nIf the TV has Wireless debugging, {pair}. {reboot} A firmware that "
                f"runs adbd on a port of its own takes TV_HOST=<tv ip>:<port>.\nNot an Android TV (Samsung, LG, "
                f"Roku)? There's no ADB to connect to; see https://cleanyour.tv/not-android. {see}")
    if isinstance(e, (TcpTimeoutException, AdbTimeoutError)):
        return (f"{target} took the connection, but ADB did not finish the handshake "
                f"({type(e).__name__}: {e}).\nIf the TV shows \"Allow USB debugging?\", accept it and run "
                f"this again; otherwise check that TV_HOST is the TV's address. {see}")
    # Only a socket error means the TV was not reached. get_signer() runs inside connect() too, before any
    # socket opens, and its errors (adbkey.pub missing, a key or folder a `sudo` run left owned by root)
    # carry the file's name, which no socket error does: they keep the traceback, which names the file. A
    # connection reset or broken in the handshake keeps its traceback too, as the port was reached.
    if isinstance(e, OSError) and e.filename is None and not isinstance(e, ConnectionError):
        # macOS Local Network privacy denies a process the local subnet and the kernel reports that as
        # EHOSTUNREACH, the same errno as a TV that is switched off, so "is the TV on?" sends people
        # rebuilding a network that was never broken. The permission belongs to the app that runs this
        # script (Terminal, iTerm2, VS Code), not to python or adb: switching ADB client does not avoid it,
        # and a denial sticks once it happens. ARP and mDNS keep answering while it is denied, so the TV
        # stays discoverable and only unicast fails, which is what makes it read as a network fault. The
        # default gateway kept answering throughout, so it is the one address that tells the two apart.
        if sys.platform == "darwin" and e.errno == errno.EHOSTUNREACH:
            return (f"could not reach {target} ({e}). Is the TV on and on this network?\n"
                    f"On macOS this is also what Local Network privacy looks like. Allow the app that runs "
                    f"tv.py (Terminal, iTerm2, VS Code) under System Settings > Privacy & Security > Local "
                    f"Network, then quit and reopen it; granting it to python or adb does nothing. To tell "
                    f"the two apart, try the default gateway: if it answers while every other address on "
                    f"the subnet gives this error, it is the permission and not the TV. {see}")
        return f"could not reach {target} ({e}). Is the TV on and on this network? {see}"
    return None


def lost_connection(e, command, position=None):
    """What to print when a shell command failed because the TV dropped the connection, or None.

    A TV that resets the TCP connection between two commands of a batch ended tv.py with adb_shell's
    ConnectionResetError traceback (#2663). Under `set -euo pipefail` tools/disable.sh stopped there, and
    the traceback named neither the command that was running nor whether the TV had run it: on the
    SHIELD in that report it had, and only its answer was lost. So the drop is answered in words, with
    the command and, in a batch, its place among the commands sent - comments and blank lines are not
    commands, so the count lines up with the `$ command` headings printed above it.

    The exit status stays 1, which is what a run that reached the TV and failed already answered (the
    traceback exited 1 too). Anything that is not a lost connection keeps its traceback: that is a bug
    in this script or in adb_shell, and a traceback is where it shows.
    """
    # Imported here rather than with the client above, as connect_error does, so a stub adb_shell that
    # answers only adb_device and auth still loads this file.
    from adb_shell.exceptions import AdbConnectionError, AdbTimeoutError, TcpTimeoutException
    if not isinstance(e, (OSError, NativeAdbError, AdbConnectionError, AdbTimeoutError,
                          TcpTimeoutException)):
        return None
    where = f" (command {position} of this batch)" if position else ""
    rest = ("and the commands after it were not sent: look at the TV before running the batch again"
            if position else
            "look at the TV before running it again")
    return (f'the connection to the TV dropped while running "{command}"{where}: '
            f"{type(e).__name__}: {e}\n"
            f"The TV may or may not have run it, {rest} (`tv.py \"pm list packages -d\"` names the "
            f"packages a debloat batch disabled). See docs/TROUBLESHOOTING.md#connecting.")


# screencap writes the PNG on the TV and we pull the file afterwards: adb_shell's shell() decodes
# what comes back as text, which corrupts an image, and `exec-out screencap -p` returns a broken
# PNG on some MediaTek sets (docs/TROUBLESHOOTING.md). /data/local/tmp is writable from shell.
SHOT_REMOTE = "/data/local/tmp/cleanyourtv-shot.png"
PNG = b"\x89PNG\r\n\x1a\n"
# The last 8 bytes of every PNG: the IEND chunk's type and CRC. `screencap -p` writes one, so a file
# that starts with the signature and does not end with this is a picture the pull stopped in the middle
# of - not a screen. The signature alone let that through: the file was announced with its size and
# exit 0, and the reader got half a screenshot that GitHub draws as a picture cut off at the bottom.
PNG_END = b"IEND\xaeB`\x82"
# Key names go into a shell command on the TV, so only plain key names and numeric keycodes get through.
KEY_NAME = re.compile(r"^[A-Z0-9_]+$")
KEY_GAP_S = 0.6   # between two keys, so the UI has finished reacting to the first
# The pause after the last key is there for a screen to settle. The capture's read timeout is 120 s and
# the pull's 300 s, so a pause longer than that is a unit typo rather than a settle: "seconds" typed as
# milliseconds or nanoseconds ("--wait 1000000000") used to hang the run for years instead of returning.
WAIT_MAX_S = 300.0


def check_arity(args):
    """Judge --screenshot's arguments and the two paths of --push/--pull before the TV is opened.

    The flag itself, and how many words it takes, is check_flags() above, which runs before TV_HOST is
    read. What is left here is the file a flag takes: `--screenshot` with its destination missing would
    otherwise fall through to the shell branch and the TV would try to run `--screenshot` as a command.
    """
    check_flags(args)
    if args and args[0] == "--screenshot":
        screenshot_args(args[1:])
    elif args and args[0] in ("--push", "--pull"):
        transfer_args(args)


def transfer_args(args):
    """Judge the two paths of --push/--pull before the TV is opened.

    adb_shell opens the local path itself, so a path typed from the wrong folder was a
    FileNotFoundError traceback that only started once the connection had been made: exit 1, the code
    this script otherwise returns for a screenshot that came back empty, and not a word saying the run
    had sent nothing. --pull writes to the name it is given, so a folder sitting there was
    IsADirectoryError and a name in a folder that does not exist FileNotFoundError, both after the TV
    had already been asked for the file - tools/b64push.py's own local path has been answered this way
    since #1633. All of these are wrong before anything can be sent, so they are answered here, in the
    words b64push.py uses, and the TV is never opened for them.

    The two directions do not share one rule: a folder is a valid --push argument (adb_shell sends the
    files inside it), while --pull needs a file name inside a folder that is there.
    """
    if len(args) != 3:      # check_arity has already answered the count
        return
    push = args[0] == "--push"
    local, remote = (args[1], args[2]) if push else (args[2], args[1])
    if push:
        if not remote:
            usage_error("--push needs the path on the TV to write to")
        if not local:
            usage_error("--push needs the local file to send")
        if os.path.isdir(local):
            return          # adb_shell pushes the files inside it
        try:
            # Opened, not read: adb_shell opens it the same way, and a 500 KB APK is not loaded to
            # find out that it is not there.
            with open(local, "rb"):
                pass
        except OSError as e:
            path_error(f"cannot read {local}: {e.strerror or e}. Nothing was sent to the TV.")
        return
    if not remote:
        usage_error("--pull needs the path on the TV to read")
    if not local:
        usage_error("--pull needs the local file to save to")
    # The three shapes screenshot_target() refuses for the same reason: a blank name was written as a
    # file called "   " and the run said "pulled", and a name ending in a separator, `.` or `..` was only
    # found out by os.replace() after the TV had sent the whole file.
    if not local.strip():
        usage_error(f"--pull's local file is blank ({local!r}): name the file to save to")
    if local.endswith(("/", os.sep)) or os.path.basename(local) in (".", ".."):
        path_error(f"{local} names a folder, and --pull writes the file to the name it is given: give a "
                   f"file name. Nothing was pulled.")
    folder = os.path.dirname(os.path.abspath(local))
    if not os.path.isdir(folder):
        path_error(f"there is no folder {folder} for {local}: create it, or pull into a folder that is "
                   f"there. Nothing was pulled.")
    if os.path.isdir(local):
        path_error(f"{local} is a folder, and --pull writes the file to the name it is given: give a "
                   f"file name. Nothing was pulled.")
    if os.path.exists(local) and not os.access(local, os.W_OK):
        path_error(f"cannot write {local}: permission denied. Nothing was pulled.")


def screenshot_target(local):
    """Judge the file --screenshot saves to, and make the folder it needs, before the TV is opened.

    Every page here hands out `--screenshot shots/01.png` - PROMPT.md, AGENTS.md, CONTRIBUTING.md - and
    the folder that does not exist yet was fixed for them in #364. Two other shapes a destination takes
    were judged nowhere: a folder of that name (`mkdir shots` and then `--screenshot shots`, or a name
    typed with its trailing separator) reached adb_shell's pull, which writes to the name it is given,
    as an IsADirectoryError *after* the TV had run `screencap` - exit 1, the code this client keeps for a
    capture that came back empty, so the run read as a TV with nothing on screen; no PNG; and the
    capture left on the TV, because the cleanup after the pull never ran. A path through a file was the
    same shape one step earlier, out of os.makedirs, and `--screenshot ""` - what
    `--screenshot "$SHOT"` sends when SHOT was never set - was FileNotFoundError: ''. --push and --pull
    have been judged this way since #2039; this is the flag the pages hand out most.

    A folder that is not there is still made rather than refused: that is the one shape the command is
    expected to fix for itself. Three words are not a file name and are refused here: one that is only
    whitespace, which `--screenshot "$SHOT"` sends when SHOT holds a space (the pull wrote a file named
    "   " and the run printed `screenshot     (N bytes)`, exit 0, while the path the reader meant was
    never made), one that ends with a separator while that folder is not there yet - the check below
    only answers a folder that exists, and os.path.abspath() drops the separator, so the folder was made
    and `screencap` ran on the TV before the pull wrote to a name that is a folder - and one whose last
    word is `.` or `..`, which names the folder itself or its parent (`--screenshot newshots/.`): the
    folder is not there, isdir() answers no and abspath() drops the tail as well, so the pull's open() of
    the destination was the first thing to fail.
    """
    if not local:
        usage_error("--screenshot needs the file to save to")
    if not local.strip():
        usage_error(f"--screenshot's file is blank ({local!r}): name the file to save to, such as "
                    f"shots/01-home.png")
    if os.path.isdir(local):
        path_error(f"{local} is a folder, and --screenshot saves the PNG to a file: give a file name, such "
                   f"as {os.path.join(local, '01-home.png')}. Nothing was captured.")
    if local.endswith(("/", os.sep)):
        path_error(f"{local} ends with a separator, so it names a folder, and --screenshot saves the PNG "
                   f"to a file: give a file name such as {os.path.join(local, '01-home.png')}. "
                   f"Nothing was captured.")
    if os.path.basename(local) in (".", ".."):
        # `--screenshot newshots/.` names that folder itself (and `newshots/..` its parent), and the folder
        # is not there yet: os.path.isdir() answers no, the check above sees a dot rather than a separator,
        # and os.path.abspath() drops the tail, so the parent was made, `screencap` ran on the TV, and the
        # pull's open() of the destination - a path with no such folder - was the first thing to fail.
        path_error(f"{local} ends in {os.path.basename(local)!r}, which names a folder rather than a file, "
                   f"and --screenshot saves the PNG to a file: give the file a name such as "
                   f"{os.path.join(local, '01-home.png')}. Nothing was captured.")
    folder = os.path.dirname(os.path.abspath(local))
    if os.path.exists(folder) and not os.path.isdir(folder):
        path_error(f"{folder} is a file, not a folder: --screenshot cannot save {local} inside it. "
                   f"Nothing was captured.")
    try:
        os.makedirs(folder, exist_ok=True)
    except OSError as e:
        path_error(f"cannot create the folder {folder} for {local}: {e.strerror or e}. Nothing was captured.")
    if not os.access(folder, os.W_OK):
        path_error(f"cannot write {local}: {folder} is not writable. Nothing was captured.")
    if os.path.exists(local) and not os.access(local, os.W_OK):
        path_error(f"cannot write {local}: permission denied. Nothing was captured.")


def screenshot_args(rest):
    """`<local.png> [KEY ...] [--wait SECONDS]` into (local, keys, wait), or a usage error before connecting.

    KEY is an Android key name without the KEYCODE_ prefix (HOME, DPAD_RIGHT), a full name (KEYCODE_BACK)
    or a numeric keycode (83). The screenshot is taken --wait seconds after the last key (default 1). With no
    keys, --wait still pauses before the capture, so a screen that is still loading can settle; without it,
    no keys means no pause. The pause is 0 to 300 seconds: a value time.sleep() cannot take, or one that is
    a unit typo, is a usage error here rather than a traceback after the keys have been pressed."""
    local, keys, wait = None, [], None
    i = 0
    while i < len(rest):
        arg = rest[i]
        if arg == "--wait":
            if i + 1 == len(rest):
                usage_error("--wait needs a number of seconds")
            try:
                wait = float(rest[i + 1])
            except ValueError:
                wait = -1
            # Judged here, with the destination and before connect(), because time.sleep() cannot take
            # every float: NaN is a ValueError and an infinity (or 1e18) an OverflowError, both raised in
            # screenshot() *after* the keys have been pressed on the TV - exit 1, the code this client
            # keeps for a capture that came back empty, so a typo in the pause read as a TV with nothing
            # on screen, with no PNG and the capture never taken. A NaN fails both comparisons, so this
            # one test covers it too.
            if not 0 <= wait <= WAIT_MAX_S:
                usage_error(f"--wait needs a number of seconds between 0 and {WAIT_MAX_S:g}, "
                            f"not {rest[i + 1]!r}")
            i += 2
            continue
        if local is None and not arg.startswith("--"):
            local = arg
        elif KEY_NAME.match(arg):
            keys.append(arg)
        else:
            usage_error(f"not a key name: {arg!r} (use names such as HOME or DPAD_RIGHT, in capitals, "
                        "or a numeric keycode)")
        i += 1
    if local is None:
        usage_error("--screenshot needs the file to save to")
    screenshot_target(local)
    if wait is None:
        wait = 1.0 if keys else 0.0
    return local, keys, wait


def path_error(message):
    """Refuse a path that cannot be used, before anything is sent. Exit 2, no usage block.

    The message already says which path and why; the usage block would only repeat two lines the
    caller did type correctly."""
    sys.stderr.write(f"{message}\n")
    sys.exit(2)


def keyevent(name):
    """The `input keyevent` argument for a key name or keycode that already matched KEY_NAME."""
    return name if name.isdigit() or name.startswith("KEYCODE_") else "KEYCODE_" + name


def screenshot(dev, local, keys=(), wait=0.0):
    """Press `keys`, then capture the TV screen into `local`. Returns 0, or 1 when the capture failed or
    came back empty.

    `local` and the folder it needs are judged - and the folder made - by screenshot_target() before the
    TV is opened: agents pass shots/01-home.png before that folder exists (#364), and a destination that
    cannot be written has to be answered before a capture is run for it.

    A picture the TV does not send is pull()'s failure, not an empty screenshot: it answers in words,
    exit 1, and the file that was already there is left as it was."""
    for i, key in enumerate(keys):
        if i:
            time.sleep(KEY_GAP_S)
        dev.shell(f"input keyevent {keyevent(key)}")
    if wait:
        time.sleep(wait)
    # The exit status tells a capture that failed (no file to pull) from one that came back empty: with
    # Netflix in front a TCL C755 exits 1 and leaves a 0-byte file, which is the empty case below.
    said = dev.shell(f"rm -f {SHOT_REMOTE}; screencap -p {SHOT_REMOTE}; echo rc=$?", read_timeout_s=120.0)
    rc = next((int(line.strip()[3:]) for line in said.splitlines() if re.fullmatch(r"rc=-?\d+", line.strip())), None)
    if rc not in (None, 0, 1):
        other = " ".join(line.strip() for line in said.splitlines() if line.strip() and not line.strip().startswith("rc="))
        dev.shell(f"rm -f {SHOT_REMOTE}", read_timeout_s=60.0)
        print(f"screencap failed on the TV (exit status {rc}): {other or 'no output'}", file=sys.stderr)
        return 1
    # The pull is the other half of a capture, and it fails the way --pull's does: adb_shell opens the
    # local path before it asks the TV, so a dropped connection emptied the picture that was already
    # there - the one the reader was about to compare against - and ended in a traceback out of a
    # command PROMPT.md, AGENTS.md and CONTRIBUTING.md all hand out. pull() answers that, and answers
    # it before this run says anything about a picture it did not get.
    if pull(dev, SHOT_REMOTE, local, announce=False) != 0:
        # What usually failed is the transport, so the capture nobody will read is worth one attempt
        # only, and that attempt cannot raise on top of the failure the pull just reported.
        try:
            dev.shell(f"rm -f {SHOT_REMOTE}", read_timeout_s=60.0)
        except Exception:
            pass
        return 1
    dev.shell(f"rm -f {SHOT_REMOTE}", read_timeout_s=60.0)   # leave nothing behind on the TV
    size = os.path.getsize(local) if os.path.exists(local) else 0
    if size == 0:
        # 0 bytes means the input, not the connection: Live TV and HDMI captures come back empty on
        # most sets, and PROMPT.md tells the agent to look at the screen rather than the ADB link.
        print(f"captured 0 bytes into {local}: Live TV and HDMI inputs come back empty on most TVs, as do "
              "some streaming apps (Netflix), so check what is on screen before the ADB connection "
              "(see docs/TROUBLESHOOTING.md)", file=sys.stderr)
        return 1
    with open(local, "rb") as f:
        if f.read(len(PNG)) != PNG:
            print(f"{local} is not a PNG: the pull from the TV came back damaged; try again", file=sys.stderr)
            return 1
        # A PNG that stops before its IEND chunk kept the signature and went through the check above:
        # the run printed "screenshot <file> (N bytes)", returned 0 and left the reader a picture that
        # ends in the middle - a pull that ran out (a transport that dropped, a fill that stopped on
        # the TV) reads as a plain short screenshot, and the docs ask for those to go in a PR
        # description. The end marker is what tells the two apart.
        f.seek(max(0, size - len(PNG_END)))
        if f.read() != PNG_END:
            print(f"{local} is {size} bytes of a PNG that stops before its IEND chunk: the pull from the "
                  "TV ended before the picture did; try again", file=sys.stderr)
            return 1
    print(f"screenshot {local} ({size} bytes)")
    return 0


def pull(dev, remote, local, announce=True):
    """Pull `remote` into `local`, which is replaced only once the whole file has come back. Returns 0,
    or 1 when the TV did not send the file.

    adb_shell opens the local path for writing before it asks the TV for the file, so a path the TV does
    not have, or a connection that dropped halfway, emptied the copy that was there (or left a 0-byte
    file where there was none) and then ended in a traceback. The pull goes into a file of its own in
    the same folder, so the os.replace() that puts it in place stays on one filesystem.

    `announce=False` is for a caller that prints its own line about the file, as a capture does; a
    failure is reported either way, because it is the run's answer rather than a note about it."""
    # open(local, "wb") follows a file symlink. Stage beside its target and replace that target,
    # rather than replacing the link and leaving the file the reader meant unchanged.
    destination = os.path.realpath(local) if os.path.islink(local) else local
    folder, name = os.path.split(os.path.abspath(destination))
    part = os.path.join(folder, f".{name}.{os.getpid()}.part")
    try:
        dev.pull(remote, part, transport_timeout_s=300.0, read_timeout_s=300.0)
        if os.path.exists(destination):
            shutil.copymode(destination, part)
        os.replace(part, destination)
    except Exception as e:
        try:
            os.remove(part)
        except OSError:
            pass
        # Imported here, as lost_connection() does, so a stub adb_shell without exceptions still loads.
        from adb_shell.exceptions import (AdbCommandFailureException, AdbConnectionError, AdbTimeoutError,
                                          TcpTimeoutException)
        if not isinstance(e, (OSError, NativeAdbError, AdbCommandFailureException, AdbConnectionError,
                              AdbTimeoutError, TcpTimeoutException)):
            raise
        kept = "was left as it was" if os.path.exists(local) else "was not written"
        print(f"could not pull {remote}: {type(e).__name__}: {e}\n{local} {kept}.", file=sys.stderr)
        return 1
    if announce:
        print(f"pulled {remote} -> {local}")
    return 0


def push(dev, local, remote):
    """Push `local` to `remote`, answering a transfer the TV refused. Returns 0, or 1 when it failed.

    adb_shell's push() opens the local file, writes it to the TV and closes the sync session in one
    call, so a push the TV would not take ended in a traceback out of main(): PushFailedError carrying
    the TV's own words as bytes ("b'No such file or directory'") for a folder it cannot write - a
    read-only mount, a path that is a folder, a name the shell user does not own - plus
    AdbConnectionError, AdbTimeoutError and TcpTimeoutException for a transport that went, and
    NativeAdbError from the Google ADB backend. Exit 1 was right (this client's code for a transfer
    that failed) but nothing said which file, which path, or what the TV answered, and the reader had
    to parse a stack trace to find out. --pull has answered its failures in words since #3191; --push
    had no such sentence.
    """
    try:
        dev.push(local, remote, transport_timeout_s=300.0, read_timeout_s=300.0)
    except Exception as e:
        # Imported here, as pull() does, so a stub adb_shell without exceptions still loads.
        from adb_shell.exceptions import (AdbCommandFailureException, AdbConnectionError, AdbTimeoutError,
                                          PushFailedError, TcpTimeoutException)
        if not isinstance(e, (OSError, NativeAdbError, AdbCommandFailureException, AdbConnectionError,
                              AdbTimeoutError, PushFailedError, TcpTimeoutException)):
            raise
        # PushFailedError's argument is the TV's answer as bytes; every other one reads as it is.
        said = e.args[0].decode("utf-8", "replace") if e.args and isinstance(e.args[0], bytes) else str(e)
        # Not "was not written": a push that stopped part-way can leave a cut-short file behind, so the
        # sentence says what to look at rather than promising the TV still holds the old one.
        print(f"could not push {local} to {remote}: {type(e).__name__}: {said}\n"
              f"{remote} may be incomplete or missing: look at it on the TV before relying on it.",
              file=sys.stderr)
        return 1
    print(f"pushed {local} -> {remote}")
    return 0


def main():
    # A reader who closed the pipe is not a failed command: _run answers the status the work deserves, and
    # this is the one place that turns the reader going away into the 0 stopped_reading() explains. The
    # flush is here because a short answer stays in the buffer until the interpreter's own last flush,
    # where the same BrokenPipeError arrives as "Exception ignored in: ... BrokenPipeError" and status 120
    # instead of a status this docstring defines. A reader gone at that flush leaves the run's own status.
    try:
        code = _run()
    except BrokenPipeError:
        return stopped_reading()
    try:
        sys.stdout.flush()
    except OSError as e:
        if not reader_gone(e):
            raise
        stopped_reading()
    return code


def _run():
    args = sys.argv[1:]
    check_arity(args)
    batch_lines = None
    if args and args[0] == "--batch":
        # The whole list is decoded before the TV is contacted, so a bad byte refuses the run instead of
        # stopping it half way. utf-8-sig drops the BOM Windows PowerShell may prepend to piped stdin.
        raw = sys.stdin.buffer.read()
        try:
            text = raw.decode("utf-8-sig")
        except UnicodeDecodeError as e:
            # e.start counts from after a BOM; a lone CR ends a line too, as it does in the loop below.
            head = raw[:e.start + (3 if raw.startswith(b"\xef\xbb\xbf") else 0)]
            bad_line = head.replace(b"\r\n", b"\n").replace(b"\r", b"\n").count(b"\n") + 1
            print(f"--batch: line {bad_line} of the list is not UTF-8; nothing was sent to the TV. "
                  f"Save the file as UTF-8 and run it again.", file=sys.stderr)
            return 2
        # NUL is valid UTF-8 but cannot be passed as a command argument to native ADB. In particular,
        # BOM-less UTF-16 made from ASCII commands decodes as UTF-8 with NULs between the letters.
        if "\0" in text:
            head = text.split("\0", 1)[0]
            bad_line = head.replace("\r\n", "\n").replace("\r", "\n").count("\n") + 1
            print(f"--batch: line {bad_line} of the list contains a NUL byte; nothing was sent to the TV. "
                  "Check the file encoding and save it as UTF-8 without NUL bytes.", file=sys.stderr)
            return 2
        batch_lines = io.StringIO(text, newline=None)
    try:
        dev = connect()
    except Exception as e:
        why = connect_error(e)
        if why is None:
            raise
        print(why, file=sys.stderr)
        return 2
    if args == ["--reboot"]:
        # Native reboot waits for ADB's OKAY, not the shell's CLSE that can be lost as adbd stops (#995).
        try:
            dev.reboot()
        finally:
            dev.close()
        print("Reboot request accepted; wait for the TV to restart before reconnecting.")
        return 0
    status = 0
    if not args or args == ["--probe"]:
        for p in ("ro.product.model", "ro.product.device", "ro.build.version.release",
                  "ro.build.version.sdk", "ro.build.display.id", "ro.product.manufacturer",
                  "ro.adb.secure", "service.adb.tcp.port"):
            try:
                got = dev.shell(f'getprop {p}').strip()
            except Exception as e:
                why = lost_connection(e, f"getprop {p}")
                if why is None:
                    raise
                print(why, file=sys.stderr)
                return 1
            print(f"{p} = {got}")
    elif args[0] == "--screenshot":
        local, keys, wait = screenshot_args(args[1:])
        try:
            status = screenshot(dev, local, keys, wait)
        except Exception as e:
            why = lost_connection(e, " ".join(args))
            if why is None:
                raise
            print(why, file=sys.stderr)
            return 1
    elif args[0] == "--push" and len(args) == 3:
        status = push(dev, args[1], args[2])
    elif args[0] == "--pull" and len(args) == 3:
        status = pull(dev, args[1], args[2])
    elif args[0] == "--batch":
        # one shell command per stdin line, each run separately on the same connection.
        sent = 0
        for line in batch_lines:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            sent += 1
            try:
                out = dev.shell(line, read_timeout_s=120.0)
            except Exception as e:
                why = lost_connection(e, line, sent)
                if why is None:
                    raise
                print(why, file=sys.stderr)
                return 1
            try:
                sys.stdout.write(f"$ {line}\n{out}")
                if out and not out.endswith("\n"):
                    sys.stdout.write("\n")
                sys.stdout.flush()
            except OSError as e:
                if not reader_gone(e):
                    raise
                return stopped_reading()
    else:
        line = " ".join(args)
        try:
            out = dev.shell(line, read_timeout_s=120.0)
        except Exception as e:
            why = lost_connection(e, line)
            if why is None:
                raise
            print(why, file=sys.stderr)
            return 1
        try:
            sys.stdout.write(out)
        except OSError as e:
            if not reader_gone(e):
                raise
            return stopped_reading()
    dev.close()
    return status


if __name__ == "__main__":
    sys.exit(main())
