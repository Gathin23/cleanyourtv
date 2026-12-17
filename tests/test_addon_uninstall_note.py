"""addons/README.md counts the add-ons whose `--uninstall` puts something back, and missed `overhead`.

The page tells a reader how to take an add-on off: `manage.py remove <add-on>` sends `pm uninstall` and
nothing else, so the settings the add-on left behind keep pointing at the app that is gone, and the
add-ons that put those settings back first are named in one sentence:

    six add-ons put something back first - the screensaver the TV had before it was installed (`haunted`,
    `koi-pond`, `news-screensaver`, `photo-screensaver`, `tatami`) or the service it added to the
    accessibility list (`sleep-timer`).

`addons/overhead/build-and-install.sh --uninstall` runs `setup.sh --off` before `pm uninstall`, and
`setup.sh --off` puts back both the screensaver and the screen-off timeout the TV had before the first
run (`addons/overhead/README.md` says so). It was the seventh add-on putting something back and the
sentence did not name it, so a reader who trusted the note took overhead for a plain uninstaller and a
`manage.py remove overhead` left the TV's screensaver pointing at the removed app.

The tests read the scripts rather than a list kept here: every `addons/<name>/*.sh` is scanned for its
`--uninstall` branch, a branch that sends a setting back (a `--off` helper of its own, or `settings put` /
`settings delete`, as sleep-timer's accessibility list does) counts as putting something back, and the
sentence has to name exactly those add-ons and count them. The three plain uninstallers the page names
after the code block are held to being the rest, so an add-on that gains or loses a restore branch has to
move in the sentence with it.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ADDONS = ROOT / "addons"
NOTE = ADDONS / "README.md"

# What a restore branch sends before `pm uninstall`: a helper's own --off, which reads the saved settings
# back (`overhead/setup.sh`, `news-screensaver/setup.sh`, `photo-screensaver/sync.sh`), or the settings
# commands a branch runs inline (haunted, koi-pond, tatami, sleep-timer's accessibility list).
RESTORE = ("--off", "settings put", "settings delete", "enabled_accessibility_services")
NUMBERS = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8,
           "nine": 9, "ten": 10, "eleven": 11, "twelve": 12}


def addons(root=None):
    tree = root or ADDONS
    return sorted(p.name for p in tree.iterdir() if p.is_dir())


def uninstall_branches(text):
    """The `--uninstall` branches of one script, each up to its `exit 0`.

    Comment lines are dropped first: a header's `#   ... --uninstall` is not a branch. A line that only
    prints a usage string is dropped too, so `case ... --uninstall) echo usage` does not stand in for the
    branch below it.
    """
    lines = [line for line in text.splitlines() if not line.lstrip().startswith("#")]
    found = []
    for index, line in enumerate(lines):
        if "--uninstall" not in line or "echo" in line:
            continue
        chunk = "\n".join(lines[index:])
        stop = chunk.find("exit 0")
        if stop != -1:
            found.append(chunk[:stop + len("exit 0")])
    return found


def script_branches(root=None):
    """{add-on: [branch text]} for every add-on that ships an --uninstall branch."""
    tree = root or ADDONS
    found = {}
    for name in addons(tree):
        branches = []
        for script in sorted((tree / name).glob("*.sh")):
            branches += uninstall_branches(script.read_text(encoding="utf-8"))
        if branches:
            found[name] = branches
    return found


def restores(branch):
    return any(word in branch for word in RESTORE)


def note_text():
    return NOTE.read_text(encoding="utf-8")


def paragraph(text, needle):
    """The text from `needle` to the end of its paragraph or code fence.

    The page sets the `tv-static`, `wake-app`, `startup-branding` sentence right under a fenced block with
    no blank line between them, so a split on blank lines alone would take in the `--uninstall` sentence
    above it. A fence or a blank line ends the slice.
    """
    start = text.find(needle)
    if start == -1:
        return ""
    tail = text[start:]
    stops = [index for index in (tail.find("\n\n"), tail.find("```")) if index != -1]
    return tail[:min(stops)] if stops else tail


def line_containing(text, needle):
    for line in text.splitlines():
        if needle in line:
            return line
    return ""


def named_addons(slice_text):
    """The add-on folder names written in code spans of `slice_text`."""
    known = set(addons())
    return {word for word in re.findall(r"`([^`]+)`", slice_text) if word in known}


class UninstallNoteTest(unittest.TestCase):
    def test_every_addon_that_puts_something_back_is_named(self):
        restoring = {name for name, branches in script_branches().items() if any(map(restores, branches))}
        named = named_addons(paragraph(note_text(), "put something back first"))
        self.assertTrue(restoring, "no add-on with a restoring --uninstall branch was found")
        self.assertEqual(
            restoring, named,
            "addons/README.md's --uninstall sentence names "
            f"{sorted(named)} and the scripts that put a setting back first are {sorted(restoring)}")

    def test_the_count_in_the_sentence_is_the_number_of_addons(self):
        match = re.search(r"(\w[\w-]*) add-ons? put something back", note_text())
        if match is None:
            self.fail("addons/README.md lost its 'N add-ons put something back' sentence")
        word = match.group(1)
        count = NUMBERS.get(word.lower())
        if count is None:
            count = int(word) if word.isdigit() else None
        self.assertIsNotNone(count, f"addons/README.md counts the add-ons as {word!r}, which the test cannot read")
        named = named_addons(paragraph(note_text(), "put something back first"))
        self.assertEqual(count, len(named),
                         f"addons/README.md says {word} add-ons put something back and names {len(named)}: "
                         f"{sorted(named)}")

    def test_the_plain_uninstallers_are_the_remaining_ones(self):
        branches = script_branches()
        plain = {name for name, found in branches.items() if not any(map(restores, found))}
        named = named_addons(line_containing(note_text(), "theirs is that same"))
        self.assertTrue(plain, "no add-on with a plain --uninstall branch was found")
        self.assertEqual(plain, named,
                         "addons/README.md names "
                         f"{sorted(named)} as the plain pm uninstallers and the scripts without a restore "
                         f"branch are {sorted(plain)}")

    def test_a_restoring_addon_is_not_called_a_plain_uninstaller(self):
        branches = script_branches()
        restoring = {name for name, found in branches.items() if any(map(restores, found))}
        plain_named = named_addons(line_containing(note_text(), "theirs is that same"))
        self.assertEqual(set(), restoring & plain_named,
                         "addons/README.md calls an add-on a plain pm uninstaller while its --uninstall "
                         "puts a setting back first")


if __name__ == "__main__":
    unittest.main()
