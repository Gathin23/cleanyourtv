"""A file left in a list folder is one of the kinds a list folder ships, or one a page links.

`AGENTS.md`'s "Stray files" line is the rule: "No files that nothing links to: screenshots belong in the PR
description, not the tree", and `.github/maintainer/MAINTAINER.md` drops them on merge ("Files nothing links
to (screenshots, stray root files, unrelated build changes) are dropped on merge"). The top of `examples/` is
walked (`tests/test_examples_holds_folders.py`, after a 165-line TV report arrived beside the folders), and so
are the pictures inside one (`tests/test_example_pictures_linked.py`, after `examples/tcl-43p615/home.jpg` sat
there unshown since the commit that added the list). What the folder holds besides those was read by nothing:
the list, `tv.json`, the README, the `config.json` and script suffixes all have a reader, so any other file in
the folder - a saved `dumpsys`, a log, a report - was committed, cloned and reviewed by hand or not at all.

PR #4834 is the shape: an independent validation report, 76 lines, added as
`examples/xgimi-mogo-2/independent-validation-2026-12-07.md` in a folder that ships its `debloat.txt` and its
`tv.json` and no `README.md` at all - so the notes step 6 welcomes as the folder's own page arrived as a
fourth kind of file instead. That PR's "Lists, tools and docs" job is green, because a folder's markdown was
only ever read for the three sentences a README is held to (`tests/test_example_readme_paths.py`,
`tests/test_folder_undo_agrees.py`, `tests/test_example_list_count.py`), and a page with another name is
read by none of them.

`docs/workflows/tv-list.md` step 6 is what a folder ships, named file by file: the list (`debloat.txt`, or a
`debloat-*.txt` twin), its `tv.json` row, "a `README.md` for TV-specific notes", "a `config.json` with the
dock", a theme subfolder instead of that `config.json`, and "a picture, while a page shows it". Anything else
has to be something a page links, which is how `examples/xiaomi-mi-box-s-2nd-gen/launcher-config.example.json`
stays: the folder's README names it in a line, because the owner copies it.

A picture is not read here. What counts as a picture, and the `wallpapers/` folder the launcher picks from
without a page naming it, is `tests/test_example_pictures_linked.py`'s rule; this module takes its walk and
its link reader rather than answering the question a second way.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_example_pictures_linked import PICTURE, list_folders, shown  # noqa: E402  the tree's walk

ROOT = Path(__file__).resolve().parents[1]
EXAMPLES = ROOT / "examples"

# The files a folder ships by being one, as step 6 names them: the list, the row the tables are built
# from, the dock a theme is pushed with, and the notes. A picture is shipped the same way and is read
# by `tests/test_example_pictures_linked.py`, so its suffixes count here too and nothing else is added.
SHIPPED = re.compile(r"^(?:debloat.*\.txt|tv\.json|config\.json|README\.md)$")


def shipped(name):
    """Whether `name` is a file a list folder ships without a page having to link it."""
    return bool(SHIPPED.match(name)) or Path(name).suffix.lower() in PICTURE


def folders(examples):
    """The list folders under `examples/`, so a walk that read nothing can be told apart."""
    return list_folders(examples)


def strays(root):
    """`folder/file` for every file in a list folder that is neither a shipped kind nor linked by a page.

    The link reader is the picture test's: every markdown page in the tree, inline links and images,
    reference definitions and `href`/`src`, a fenced code block's path dropped, resolved from the page's
    own folder - so a `docs/devices/` note naming a folder's file counts as much as the folder's README.
    """
    root = Path(root)
    seen = shown(root)
    found = []
    for folder in folders(root / "examples"):
        for path in sorted(folder.rglob("*")):
            if not path.is_file() or shipped(path.name):
                continue
            if path.resolve() in seen:
                continue
            found.append(path.relative_to(root).as_posix())
    return found


class TheTreeTest(unittest.TestCase):
    def test_every_file_in_a_list_folder_is_shipped_or_linked(self):
        found = strays(ROOT)
        self.assertEqual(found, [],
                         "a file in a list folder that is not one of the kinds docs/workflows/tv-list.md "
                         "step 6 names (the list, tv.json, config.json, README.md, a picture) and that no "
                         "page links: AGENTS.md's stray-files rule wants it in the pull request description "
                         "instead of the tree, and MAINTAINER.md drops it on merge. Found: " + ", ".join(found))

    def test_the_walk_reads_every_folder(self):
        # Without this, a walk that stopped finding folders would pass the test above by finding nothing.
        found = folders(EXAMPLES)
        self.assertGreaterEqual(len(found), 350, "expected every list folder under examples/")
        self.assertIn(EXAMPLES / "xgimi-mogo-2", found)

    def test_the_folder_that_carried_a_report_is_a_list_folder(self):
        # The case this rule came from: a report beside a folder that already carried what step 6 names.
        self.assertTrue((EXAMPLES / "xgimi-mogo-2" / "debloat.txt").is_file())
        self.assertTrue((EXAMPLES / "xgimi-mogo-2" / "tv.json").is_file())

    def test_a_file_the_tree_links_is_quiet(self):
        # The one file on main that is neither shipped nor needed by the launcher: a README line hands it
        # to the owner, so it is linked and stays. A rule that refused it would be wrong about the tree.
        found = strays(ROOT)
        self.assertNotIn("examples/xiaomi-mi-box-s-2nd-gen/launcher-config.example.json", found)
        self.assertIn("launcher-config.example.json",
                      (EXAMPLES / "xiaomi-mi-box-s-2nd-gen" / "README.md").read_text(encoding="utf-8"))


class TheWalkTest(unittest.TestCase):
    """The same reader over a tree written here, so a walk that stops reading fails loudly."""

    def tree(self, tmp, files):
        root = Path(tmp)
        for name, text in files.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
        (root / "examples").mkdir(parents=True, exist_ok=True)
        return root

    def test_a_report_beside_the_list_is_reported(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/tv.json": "{}\n",
                "examples/x/README.md": "# TV\n\nUndo: tools/restore.sh examples/x/debloat.txt\n",
                "examples/x/independent-validation.md": "# Validation\n"})
            self.assertEqual(["examples/x/independent-validation.md"], strays(root))

    def test_a_log_in_the_folder_is_reported_too(self):
        # The shape the top-level walk found in `examples/Clean Your TV_.txt`, one level down.
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/dumpsys-package.txt": "Packages:\n"})
            self.assertEqual(["examples/x/dumpsys-package.txt"], strays(root))

    def test_a_file_the_folders_own_readme_links_is_quiet(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/README.md": "# TV\n\nRemote: [`launcher-config.example.json`](launcher-config.example.json).\n",
                "examples/x/launcher-config.example.json": "{}\n"})
            self.assertEqual([], strays(root))

    def test_a_file_a_device_note_links_is_quiet(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "docs/devices/x.md": "# X\n\n[report](../../examples/x/report.json)\n",
                "examples/x/report.json": "{}\n"})
            self.assertEqual([], strays(root))

    def test_a_path_inside_a_code_block_does_not_count(self):
        # A command a reader copies is not a link, the line `tests/test_markdown_links.py` draws.
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/README.md": "# TV\n\n```bash\ntools/venv/bin/python -I tools/tv.py shell dumpsys > report.txt\n```\n",
                "examples/x/report.txt": "Packages:\n"})
            self.assertEqual(["examples/x/report.txt"], strays(root))

    def test_a_folder_carrying_only_what_step_6_names_is_quiet(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/debloat-keep-cast.txt": "# TV\ncom.example.two\n",
                "examples/x/tv.json": "{}\n",
                "examples/x/config.json": "{\"dock_apps\": []}\n",
                "examples/x/README.md": "# TV\n\nUndo: tools/restore.sh examples/x/debloat.txt\n",
                "examples/x/home.jpg": "",
                "examples/x/wallpapers/one.jpg": "",
                "examples/x/theme/config.json": "{\"columns\": 4}\n",
                "examples/x/theme/wallpapers/two.jpg": ""})
            self.assertEqual([], strays(root))

    def test_the_walk_reads_a_file_at_any_depth(self):
        # A folder a list PR builds by hand can put a file anywhere; the rule is about the folder.
        with tempfile.TemporaryDirectory() as tmp:
            root = self.tree(tmp, {
                "examples/x/debloat.txt": "# TV\ncom.example.one\n",
                "examples/x/notes/after-a-week.md": "# A week later\n"})
            self.assertEqual(["examples/x/notes/after-a-week.md"], strays(root))


if __name__ == "__main__":
    unittest.main()
