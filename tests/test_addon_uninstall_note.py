"""Compare the two lists in the uninstall note with the add-ons' own uninstall branches."""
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


def uninstall_notes():
    """Read the two paragraphs around the uninstall example, allowing line wrapping."""
    text = NOTE.read_text(encoding="utf-8")
    before, after = re.split(r"^```bash\n[^`]*--uninstall[^`]*^```", text, maxsplit=1, flags=re.M)
    return before.strip().rsplit("\n\n", 1)[-1], after.strip().split("\n\n", 1)[0]


def named_addons(slice_text):
    """The add-on folder names written in code spans of `slice_text`."""
    known = set(addons())
    return {word for word in re.findall(r"`([^`]+)`", slice_text) if word in known}


class UninstallNoteTest(unittest.TestCase):
    def test_every_addon_that_puts_something_back_is_named(self):
        restoring = {name for name, branches in script_branches().items() if any(map(restores, branches))}
        named = named_addons(uninstall_notes()[0])
        self.assertTrue(restoring, "no add-on with a restoring --uninstall branch was found")
        self.assertEqual(
            restoring, named,
            "addons/README.md's --uninstall sentence names "
            f"{sorted(named)} and the scripts that put a setting back first are {sorted(restoring)}")

    def test_the_count_in_the_sentence_is_the_number_of_addons(self):
        note, _ = uninstall_notes()
        numbers = "|".join(NUMBERS)
        match = re.search(rf"\b(\d+|{numbers})\s+add-ons?\b", note, re.I)
        self.assertIsNotNone(match, "addons/README.md is missing the restoring add-on count")
        word = match.group(1).lower()
        count = int(word) if word.isdigit() else NUMBERS[word]
        named = named_addons(note)
        self.assertEqual(count, len(named),
                         f"addons/README.md says {word} add-ons put something back and names {len(named)}: "
                         f"{sorted(named)}")

    def test_the_plain_uninstallers_are_the_remaining_ones(self):
        branches = script_branches()
        plain = {name for name, found in branches.items() if not any(map(restores, found))}
        named = named_addons(uninstall_notes()[1])
        self.assertTrue(plain, "no add-on with a plain --uninstall branch was found")
        self.assertEqual(plain, named,
                         "addons/README.md names "
                         f"{sorted(named)} as the plain pm uninstallers and the scripts without a restore "
                         f"branch are {sorted(plain)}")


if __name__ == "__main__":
    unittest.main()
