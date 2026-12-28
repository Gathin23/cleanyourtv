"""tools/gen_tables.py refuses a path it cannot read instead of dying in a traceback, the way it refuses a font.

Exit 1 is what main's "README tables" job reads as "the tables are out of date", so the run that never read a
byte must not come back as 1: `--root` on a folder that is not a checkout, and `--adopt` on a patch that is not
there, both ended in a FileNotFoundError traceback - exit 1 - before, which is the same answer a stale README.md
gives. The script's own docstring names 2 for "what it was given cannot be read", and `--font` on a path that is
not there already exits 2 through ap.error, so this is one rule applied to its other two paths.

Path checks run the real script in a subprocess, since the exit status and the line on stderr are what a
maintainer sees. Metadata read failures are injected at the file read so they work across platforms; the trees
come from tests/test_gen_tables.py, so a valid checkout is built the same way there.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import contextlib
import errno
import io
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tests"))
sys.path.insert(0, str(ROOT / "tools"))
from test_gen_tables import add, tree, tv  # noqa: E402  (the small checkout the other gen_tables tests use)
import gen_tables  # noqa: E402

SCRIPT = ROOT / "tools" / "gen_tables.py"


def run(*args, cwd=None):
    """(exit status, stdout, stderr) of the real script."""
    done = subprocess.run([sys.executable, str(SCRIPT), *args], cwd=cwd, capture_output=True, text=True)
    return done.returncode, done.stdout, done.stderr


def valid(tmp):
    """The small checkout tests/test_gen_tables.py builds: examples/ with two folders and the three files."""
    return tree(tmp, [("tcl-a", tv("TCL A", "TCL")), ("sony-b", tv("Sony B", "Sony"))])


class FontTest(unittest.TestCase):
    def test_an_empty_font_is_refused_before_writing_tables_or_adopting_metadata(self):
        # An unset shell variable in --font "$FONT" is an explicit unusable path, not an omitted option.
        for mode in ("rewrite", "check", "adopt"):
            with self.subTest(mode=mode), tempfile.TemporaryDirectory() as tmp:
                root = valid(tmp)
                args = ["--root", str(root), "--font", ""]
                if mode == "adopt":
                    add(root, "tcl-d", None)
                    patch = root / "pr.diff"
                    patch.write_text("| `tcl-d/` | TCL D | Android TV 11 | ads off |\n", encoding="utf-8")
                    args += ["--adopt", str(patch)]
                else:
                    add(root, "tcl-c", tv("TCL C", "TCL"))
                    if mode == "check":
                        args += ["--check"]
                before = {p: p.read_bytes() for p in root.rglob("*") if p.is_file()}
                code, out, err = run(*args, cwd=root)
                after = {p: p.read_bytes() for p in root.rglob("*") if p.is_file()}
                self.assertEqual(after, before, "a refused font must not publish tables or metadata")
                self.assertEqual(code, 2, err)
                self.assertEqual(out, "")
                self.assertIn("font", err)
                self.assertIn("''", err)
                self.assertNotIn("Traceback", err)


class RootTest(unittest.TestCase):
    def test_a_root_that_is_not_a_folder_exits_2(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "nope"
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 2, err)
            self.assertIn("not a folder", err)
            self.assertIn(str(root), err)
            self.assertNotIn("Traceback", err)
            self.assertEqual(out, "")

    def test_a_root_that_is_a_file_exits_2(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "README.md"
            path.write_text("# not a checkout\n", encoding="utf-8")
            code, out, err = run("--root", str(path), "--check")
            self.assertEqual(code, 2, err)
            self.assertIn("not a folder", err)
            self.assertEqual(out, "")

    def test_the_root_it_could_not_read_is_quoted(self):
        # Quoted, so the line shows the path it was handed even when that token is empty or has spaces in it.
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "no such checkout"
            code, _, err = run("--root", str(root), "--check")
            self.assertEqual(code, 2, err)
            self.assertIn(f"--root '{root}'", err)

    def test_a_root_the_filesystem_refuses_to_stat_is_the_not_read_exit(self):
        # A --root whose name is longer than NAME_MAX - or one under a folder this user may not
        # traverse - used to end the run in an OSError as a traceback, exit 1: the answer the
        # README-tables job reads as "the tables are out of date", over a run that read nothing at all.
        # It is a stat this run asks for itself (stat_folder), not `Path.is_dir()`, which on Python
        # 3.14 answers False for this name instead of raising: the case holds on every version.
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / ("a" * 300)
            try:
                os.stat(root)
            except OSError:
                pass
            else:
                self.skipTest("this filesystem stats a 300-character name")
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 2, err)
            self.assertIn(f"--root '{root}'", err)
            self.assertIn("cannot be looked at", err)
            self.assertIn("Nothing was read or written", err)
            self.assertNotIn("Traceback", err)
            self.assertEqual(out, "")

    def test_an_os_error_from_the_root_check_is_the_same_reason(self):
        # The same branch without a filesystem that refuses one: a root this user may not look at, on
        # any platform, in-process - the shape MetadataReadTest injects for the same reason. The stat
        # is what read_inputs asks (stat_folder), not `Path.is_dir()`, which on Python 3.14 answers
        # False for this error instead of raising it.
        refused = PermissionError(errno.EACCES, "Permission denied")
        root = Path("/somebody elses checkout")
        with mock.patch.object(Path, "stat", side_effect=refused):
            patch, reason = gen_tables.read_inputs(root, None)
        self.assertIsNone(patch)
        self.assertIn(str(root), reason)
        self.assertIn("Permission denied", reason)
        self.assertIn("Nothing was read or written", reason)

    def test_a_folder_that_is_not_a_checkout_names_what_is_missing(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "empty"
            root.mkdir()
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 2, err)
            for name in ("examples/", "README.md", "examples/README.md", "tools/readme_stats.py"):
                with self.subTest(missing=name):
                    self.assertIn(name, err)
            self.assertEqual(out, "")

    def test_one_missing_file_is_named_and_the_others_are_not(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            (root / "tools" / "readme_stats.py").unlink()
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 2, err)
            self.assertIn("no tools/readme_stats.py in it", err)
            # The other four paths must not be named as missing: pin the phrase, not a bare "examples/",
            # since the line also carries the root, whose path a runner could one day spell with it.
            self.assertNotIn("no examples/", err)

    def test_a_refused_root_is_never_the_out_of_date_exit(self):
        # The one thing a weekly job and the README-tables job both read as a real finding.
        with tempfile.TemporaryDirectory() as tmp:
            (Path(tmp) / "repo").mkdir()
            code, _, err = run("--root", str(Path(tmp) / "repo"), "--check")
            self.assertNotEqual(code, 1, err)
            self.assertEqual(code, 2)

    def test_a_refused_root_writes_nothing(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            # A tree whose tables are stale: a run that got as far as render() would rewrite README.md.
            add(root, "tcl-c", tv("TCL C", "TCL"))
            before = (root / "README.md").read_bytes()
            (root / "examples" / "README.md").unlink()
            code, _, err = run("--root", str(root))
            self.assertEqual(code, 2, err)
            self.assertEqual((root / "README.md").read_bytes(), before)


class AdoptTest(unittest.TestCase):
    def test_a_patch_that_is_not_there_exits_2(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            patch = Path(tmp) / "pr.diff"
            code, out, err = run("--root", str(root), "--adopt", str(patch))
            self.assertEqual(code, 2, err)
            self.assertIn(str(patch), err)
            self.assertIn("No such file or directory", err)
            self.assertIn("Nothing was written", err)
            self.assertNotIn("Traceback", err)
            self.assertEqual(out, "")

    def test_a_patch_that_is_a_folder_exits_2(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            code, out, err = run("--root", str(root), "--adopt", tmp)
            self.assertEqual(code, 2, err)
            # Windows refuses to open a folder with "Permission denied" where POSIX says "Is a directory".
            self.assertIn("Permission denied" if sys.platform == "win32" else "Is a directory", err)
            self.assertIn("Nothing was written", err)
            self.assertEqual(out, "")

    def test_an_empty_patch_path_is_still_named_in_the_line(self):
        # `--adopt ''` (or a stray pair of quotes) leaves the token empty: quoted, the line still shows what
        # it tried to read instead of "cannot read : No such file or directory".
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            code, out, err = run("--root", str(root), "--adopt", "")
            self.assertEqual(code, 2, err)
            self.assertIn("cannot read ''", err)
            self.assertIn("Nothing was written", err)
            self.assertEqual(out, "")

    ROW = "| `tcl-x/` | TCL X | Android TV 11 | notes |"

    def adopted(self, tmp, payload):
        """(exit status, stdout, stderr, tv.json path, README.md bytes before) of --adopt on a patch holding these bytes."""
        root = valid(tmp)
        add(root, "tcl-x", None)
        before = (root / "README.md").read_bytes()
        patch = Path(tmp) / "pr.diff"
        patch.write_bytes(payload)
        code, out, err = run("--root", str(root), "--adopt", str(patch))
        return code, out, err, root / "examples" / "tcl-x" / "tv.json", before

    def test_a_utf16_patch_is_adopted_like_a_utf8_one(self):
        # Windows PowerShell 5.1 `gh pr diff N > pr.diff` writes UTF-16LE with a BOM.
        diff = f"diff --git a/examples/README.md b/examples/README.md\n@@ -1,1 +1,2 @@\n+{self.ROW}\n"
        for name, payload in (("utf-16-le", diff.encode("utf-16")), ("utf-16-be", b"\xfe\xff" + diff.encode("utf-16-be"))):
            with self.subTest(name), tempfile.TemporaryDirectory() as tmp:
                code, out, err, tv_json, _ = self.adopted(tmp, payload)
                self.assertEqual(code, 0, err + out)
                self.assertEqual(json.loads(tv_json.read_text(encoding="utf-8"))["tv"], "TCL X")

    def test_a_utf8_bom_does_not_drop_the_first_row(self):
        with tempfile.TemporaryDirectory() as tmp:
            code, out, err, tv_json, _ = self.adopted(tmp, b"\xef\xbb\xbf" + f"+{self.ROW}\n".encode("utf-8"))
            self.assertEqual(code, 0, err + out)
            self.assertEqual(json.loads(tv_json.read_text(encoding="utf-8"))["tv"], "TCL X")

    def test_a_patch_that_is_not_text_exits_2_and_writes_nothing(self):
        for payload in (b"\x80\x81", b"\xff\x00\xd8"):
            with self.subTest(payload=payload), tempfile.TemporaryDirectory() as tmp:
                code, out, err, tv_json, before = self.adopted(tmp, payload)
                self.assertEqual(code, 2, err)
                self.assertIn("is not UTF-8 or UTF-16 text. Nothing was written.", err)
                self.assertNotIn("Traceback", err)
                self.assertEqual(out, "")
                self.assertFalse(tv_json.exists())
                self.assertEqual((Path(tmp) / "README.md").read_bytes(), before)

    def test_the_root_is_judged_before_the_patch_is_applied(self):
        # A readable patch and a root with nothing of the repository in it: no tv.json may appear.
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            add(root, "tcl-d", None)  # a folder with a list and no tv.json: what --adopt exists to write
            patch = Path(tmp) / "pr.diff"
            patch.write_text("| `tcl-d/` | TCL D | Android TV 11 | ads off |\n", encoding="utf-8")
            (root / "README.md").unlink()
            code, out, err = run("--root", str(root), "--adopt", str(patch))
            self.assertEqual(code, 2, err)
            self.assertIn("README.md", err)
            self.assertFalse((root / "examples" / "tcl-d" / "tv.json").exists(), "the patch was applied anyway")
            self.assertEqual(out, "")


class CheckAdoptTest(unittest.TestCase):
    def assert_conflict(self, code, out, err):
        self.assertEqual(code, 2, err)
        self.assertEqual(out, "")
        self.assertIn("usage:", err)
        error = err.splitlines()[-1]
        self.assertIn("--check", error)
        self.assertIn("--adopt", error)

    def test_existing_metadata_is_not_changed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            metadata = root / "examples" / "tcl-a" / "tv.json"
            before = metadata.read_bytes()
            patch = root / "pr.diff"
            patch.write_text("-| `tcl-a/` | TCL A | Android TV 11 | ads off |\n"
                             "+| `tcl-a/` | TCL A | Android TV 11 | updated notes |\n", encoding="utf-8")
            result = run("--root", str(root), "--check", "--adopt", str(patch), cwd=root)
            self.assertEqual(metadata.read_bytes(), before)
            self.assert_conflict(*result)

    def test_missing_metadata_is_not_created(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            add(root, "tcl-d", None)
            metadata = root / "examples" / "tcl-d" / "tv.json"
            patch = root / "pr.diff"
            patch.write_text("| `tcl-d/` | TCL D | Android TV 11 | ads off |\n", encoding="utf-8")
            result = run("--root", str(root), "--adopt", str(patch), "--check", cwd=root)
            self.assertFalse(metadata.exists())
            self.assert_conflict(*result)

    def test_conflict_is_reported_before_inputs_are_checked(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "missing-checkout"
            patch = Path(tmp) / "missing.diff"
            self.assert_conflict(*run("--root", str(root), "--check", "--adopt", str(patch), cwd=tmp))
            self.assertFalse(root.exists())

    def test_an_empty_adopt_argument_still_conflicts(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            self.assert_conflict(*run("--root", str(root), "--check", "--adopt", "", cwd=root))


class MetadataReadTest(unittest.TestCase):
    def assert_unreadable_metadata(self, mode):
        for error in (PermissionError(errno.EACCES, "metadata access denied"),
                      OSError(errno.EIO, "metadata read failed")):
            with self.subTest(mode=mode, error=error.errno), tempfile.TemporaryDirectory() as tmp:
                root = valid(tmp)
                metadata = root / "examples" / "tcl-a" / "tv.json"
                patch = Path(tmp) / "pr.diff"
                patch.write_text("| `tcl-d/` | TCL D | Android TV 11 | ads off |\n", encoding="utf-8")
                add(root, "tcl-d", None if mode == "adopt" else tv("TCL D", "TCL"))
                # A normal rewrite would change the stale tables, and --adopt would create this tv.json.
                before = {p: p.read_bytes() for p in root.rglob("*") if p.is_file()}
                read_text = Path.read_text

                def read(path, *args, **kwargs):
                    if path == metadata:
                        raise error
                    return read_text(path, *args, **kwargs)

                argv = ["--root", str(root)]
                if mode == "adopt":
                    argv += ["--adopt", str(patch)]
                elif mode == "check":
                    argv += ["--check"]
                with mock.patch.object(Path, "read_text", read), \
                        contextlib.redirect_stdout(io.StringIO()) as out, \
                        contextlib.redirect_stderr(io.StringIO()) as err:
                    code = gen_tables.main(argv)
                self.assertEqual(code, 2, err.getvalue())
                self.assertEqual(out.getvalue(), "")
                self.assertIn("examples/tcl-a/tv.json", err.getvalue())
                self.assertIn(error.strerror, err.getvalue())
                self.assertNotIn("not valid JSON", err.getvalue())
                self.assertNotIn("Traceback", err.getvalue())
                self.assertEqual({p: p.read_bytes() for p in root.rglob("*") if p.is_file()}, before)
                if mode == "adopt":
                    self.assertFalse((root / "examples" / "tcl-d" / "tv.json").exists())

    def test_check_refuses_unreadable_metadata_without_reporting_stale_tables(self):
        self.assert_unreadable_metadata("check")

    def test_adopt_refuses_unreadable_metadata_before_creating_any(self):
        self.assert_unreadable_metadata("adopt")

    def test_rewrite_refuses_unreadable_metadata_before_changing_tables(self):
        self.assert_unreadable_metadata("rewrite")


class UnchangedTest(unittest.TestCase):
    def test_a_checkout_exits_0_and_a_stale_one_still_1(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            code, out, err = run("--root", str(root))
            self.assertEqual(code, 0, err)
            metadata = root / "examples" / "tcl-a" / "tv.json"
            before = metadata.read_bytes()
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 0, err)
            self.assertEqual(metadata.read_bytes(), before)
            add(root, "tcl-c", tv("TCL C", "TCL"))
            code, out, err = run("--root", str(root), "--check")
            self.assertEqual(code, 1, err)
            self.assertIn("Out of date", out)
            self.assertEqual(metadata.read_bytes(), before)

    def test_a_tv_json_with_a_utf8_bom_is_read(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            metadata = root / "examples" / "tcl-a" / "tv.json"
            metadata.write_bytes(b"\xef\xbb\xbf" + metadata.read_bytes())
            code, out, err = run("--root", str(root))
            self.assertEqual(code, 0, err)
            self.assertNotIn("not valid JSON", out + err)

    def test_a_readable_patch_is_still_applied(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = valid(tmp)
            add(root, "tcl-d", None)
            patch = Path(tmp) / "pr.diff"
            patch.write_text("| `tcl-d/` | TCL D | Android TV 11 | ads off |\n", encoding="utf-8")
            code, out, err = run("--root", str(root), "--adopt", str(patch))
            self.assertEqual(code, 0, err)
            self.assertIn("examples/tcl-d/tv.json", out)
            self.assertTrue((root / "examples" / "tcl-d" / "tv.json").is_file())
            self.assertEqual(json.loads((root / "examples" / "tcl-d" / "tv.json").read_text(encoding="utf-8")),
                             tv("TCL D", "TCL"))


if __name__ == "__main__":
    unittest.main()
