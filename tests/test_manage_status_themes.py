"""An unreadable local theme candidate must not hide a later match in manage.py status."""
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("manage_status_themes", ROOT / "tools" / "manage.py")
manage = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(manage)


class StatusThemesTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.broken = self.root / "themes" / "broken" / "config.json"
        self.working = self.root / "themes" / "working" / "config.json"
        for path in (self.broken, self.working):
            path.parent.mkdir(parents=True)
        self.pushed = json.dumps({"columns": 7, "greeting_name": "Room"})
        self.working.write_text(self.pushed, encoding="utf-8")
        self.broken.write_text("{", encoding="utf-8")

    def status(self, config):
        def fake_tv(command, quiet=False):
            # `status` asks the TV which package answers HOME first, then reads that launcher's config.json.
            return "" if command.startswith("cmd package query-activities") else config

        out = io.StringIO()
        with mock.patch.object(manage, "ROOT", self.root), \
                mock.patch.object(manage, "installed_packages", return_value={manage.LAUNCHER_PKG}), \
                mock.patch.object(manage, "addons", return_value=[]), \
                mock.patch.object(manage, "themes", return_value=[{"id": "broken"}, {"id": "working"}]), \
                mock.patch.object(manage, "tv", side_effect=fake_tv) as tv, \
                contextlib.redirect_stdout(out):
            code = manage.cmd_status()
        tv.assert_any_call(f"cat /sdcard/Android/data/{manage.LAUNCHER_PKG}/files/config.json 2>/dev/null")
        self.assertIn("launcher: installed", out.getvalue())
        return code, out.getvalue()

    def test_a_pushed_example_folder_is_named(self):
        # The examples/ READMEs hand out `tools/theme.sh examples/<tv>`; status called that push "your own".
        example = self.root / "examples" / "acme-tv" / "config.json"
        example.parent.mkdir(parents=True)
        pushed = json.dumps({"dock_apps": ["com.acme.live"]})
        example.write_text(pushed, encoding="utf-8")
        code, out = self.status(pushed)
        self.assertEqual(code, 0)
        self.assertIn("theme: examples/acme-tv", out)

    def test_a_bom_in_the_tv_copy_or_the_candidate_still_matches(self):
        example = self.root / "examples" / "acme-tv" / "config.json"
        example.parent.mkdir(parents=True)
        pushed = json.dumps({"dock_apps": ["com.acme.live"]})
        example.write_bytes(b"\xef\xbb\xbf" + pushed.encode("utf-8"))
        for config in (pushed, "\ufeff" + pushed):
            with self.subTest(config=config):
                code, out = self.status(config)
                self.assertEqual(code, 0)
                self.assertIn("theme: examples/acme-tv", out)

    def test_identical_example_folders_are_all_named(self):
        pushed = json.dumps({"dock_apps": ["com.shared.live"]})
        for tv in ("alpha-tv", "beta-tv"):
            example = self.root / "examples" / tv / "config.json"
            example.parent.mkdir(parents=True)
            example.write_text(pushed, encoding="utf-8")
        code, out = self.status(pushed)
        self.assertEqual(code, 0)
        self.assertIn("theme: examples/alpha-tv or examples/beta-tv", out)

    def test_a_bad_candidate_does_not_hide_a_later_matching_theme(self):
        for contents in (b'{"columns":', b"\xff"):
            with self.subTest(contents=contents):
                self.broken.write_bytes(contents)
                code, out = self.status(self.pushed)
                self.assertEqual(code, 0)
                self.assertIn("theme: working", out)

    def test_a_candidate_read_error_does_not_abort_status(self):
        read_text = Path.read_text

        def read(path, *args, **kwargs):
            if path == self.broken:
                raise PermissionError("candidate is unreadable")
            return read_text(path, *args, **kwargs)

        with mock.patch.object(Path, "read_text", read):
            code, out = self.status(self.pushed)
        self.assertEqual(code, 0)
        self.assertIn("theme: working", out)

    def test_missing_candidates_and_other_tv_config_shapes_keep_their_status(self):
        self.broken.unlink()
        for config, label in ((self.pushed, "working"), ("{}", "your own"),
                              ("{", "your own"), ("", "none (the built-in config.xml)")):
            with self.subTest(config=config):
                code, out = self.status(config)
                self.assertEqual(code, 0)
                self.assertIn("theme: " + label, out)
