"""tools/tv.py loads its generated adbkey.pub even when the user@host comment is not valid UTF-8.

adb_shell's keygen writes "<base64> <user@host>", taking the comment from os.getlogin() and
socket.gethostname(). On a QNAP NAS the hostname once came back as garbage bytes, and tv.py's
text read of the .pub died with UnicodeDecodeError before any connection - on a key the TV had
already accepted. The blob before the space is ASCII and is all the TV reads, so tv.py decodes
the .pub with replacements and keeps the key: regenerating the pair would throw away the TV's
acceptance and start the "Allow USB debugging?" dance again.

keygen is stubbed here so the test needs no adb_shell and no TV: the stub writes a .pub whose
comment holds a byte that is not valid UTF-8, which is the file tv.py has to survive.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]

# Enough of adb_shell for `import tv` to succeed. keygen writes the .pub the way the real one
# does, with the comment's last bytes not valid UTF-8.
STUB_DEVICE = "class AdbDeviceTcp:\n    def __init__(self, *a, **k):\n        pass\n"
STUB_SIGNER = "class PythonRSASigner:\n    def __init__(self, *a, **k):\n        pass\n"
STUB_KEYGEN = (
    "def keygen(filepath):\n"
    "    # adb_shell/auth/keygen.py's plain open(), with a garbage hostname byte in the\n"
    "    # comment - what one QNAP NAS wrote behind the base64 blob.\n"
    "    with open(filepath, 'wb') as f:\n"
    "        f.write(b'not a real key\\n')\n"
    "    with open(filepath + '.pub', 'wb') as f:\n"
    "        f.write(b'stub pub \\xe0nas\\n')\n"
)


class AdbKeyGarbagePubTest(unittest.TestCase):
    def run_get_signer(self):
        """Run tv.get_signer() against a copy of tools/tv.py in a throwaway tree; return the subprocess result."""
        tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, tmp, ignore_errors=True)

        tools = tmp / "tools"
        tools.mkdir(parents=True)
        shutil.copy2(ROOT / "tools" / "tv.py", tools / "tv.py")

        stub = tmp / "stub" / "adb_shell"
        (stub / "auth").mkdir(parents=True)
        (stub / "__init__.py").write_text("")
        (stub / "adb_device.py").write_text(STUB_DEVICE)
        (stub / "auth" / "__init__.py").write_text("")
        (stub / "auth" / "keygen.py").write_text(STUB_KEYGEN)
        (stub / "auth" / "sign_pythonrsa.py").write_text(STUB_SIGNER)

        # HOME (POSIX) and USERPROFILE (Windows) point at the empty tree, so os.path.expanduser("~")
        # never takes the stock ~/.android/adbkey branch or touches the user's real adb key.
        env = dict(os.environ, TV_HOST="127.0.0.1", HOME=str(tmp), USERPROFILE=str(tmp),
                   PYTHONPATH=os.pathsep.join([str(tmp / "stub"), str(tools)]))
        return subprocess.run(
            [sys.executable, "-c", "import tv; s = tv.get_signer(); print(type(s).__name__)"],
            cwd=tmp, env=env, capture_output=True, text=True, timeout=60), tools

    def test_get_signer_survives_a_garbage_comment(self):
        result, tools = self.run_get_signer()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("PythonRSASigner", result.stdout)

    def test_the_key_is_kept_rather_than_regenerated(self):
        # The TV accepted this key. A regeneration that "fixes" the comment would cost the
        # acceptance and put the "Allow USB debugging?" prompt back.
        result, tools = self.run_get_signer()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(tools.joinpath("adbkey", "adbkey.pub").read_bytes().startswith(b"stub pub \xe0nas\n"),
                        "tv.py rewrote the .pub it could not decode")


if __name__ == "__main__":
    unittest.main()
