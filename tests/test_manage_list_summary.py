"""`tools/manage.py list` cuts a description at a word and says so, instead of slicing the word in half.

`themes/README.md` points a theme author at `manage.py list switches` and `addons/README.md` at
`manage.py list addons`, and both commands print one line per entry: the id, then the description that
file carries. The descriptions are table cells, not summaries - the Keys table's `launch_actions` cell
runs to some seven hundred characters - so the line has to be cut somewhere. It used to be
`item["what"][:90]`, which ends a word mid-way and gives no sign that anything was left out:

    fill_dock                Fill the dock slots dock_apps leaves free with the first grid apps (true by default); fals
    coocaa_sources           Coocaa OS (Skyworth, China): list the sources from com.skyworth.tv in the Inputs menu, ahe

110 of the 125 switch lines read that way, and a reader has no way to tell "fals" from the table's own
typo, or from a check this tool ran. The cut is now at the last space before the limit, with a trailing
" ..." to mark it, so a line still fits a wide terminal and every line that stops does so in a word that
stopped on purpose.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import manage  # noqa: E402

# The switch cell that produced the clearest example, from themes/README.md's Keys table.
LONG = ("Fill the dock slots dock_apps leaves free with the first grid apps (true by default); "
        "false leaves them empty")


def body_of(line, item):
    """The description column of a list line, without the mark that follows it."""
    prefix = f"  {item['id']:<24} "
    assert line.startswith(prefix), line
    body = line[len(prefix):]
    for mark in ("  [on the TV]",):
        if body.endswith(mark):
            body = body[: -len(mark)]
    return body


class SummaryTest(unittest.TestCase):
    def test_a_description_inside_the_limit_is_printed_whole(self):
        text = "The dock row, in order; missing apps are skipped"
        self.assertEqual(text, manage.summary(text))

    def test_a_long_one_is_cut_and_marked(self):
        out = manage.summary(LONG)
        self.assertTrue(out.endswith(" ..."), out)
        self.assertLessEqual(len(out), manage.SUMMARY_MAX + len(" ..."))

    def test_the_cut_lands_between_two_words(self):
        out = manage.summary(LONG)
        head = out[: -len(" ...")]
        self.assertTrue(LONG.startswith(head), head)
        # What follows the cut in the description is not a letter or a digit: the word it ended on is
        # whole, and what was dropped starts at the separator beside it.
        self.assertFalse(LONG[len(head)].isalnum(), LONG[len(head) - 20:])
        # Nor does the cut leave the punctuation that led into the dropped clause on the line.
        self.assertFalse(head.endswith((" ", ",", ";", ":", ".")), head)

    def test_a_single_word_longer_than_the_limit_is_still_marked(self):
        out = manage.summary("x" * 200)
        self.assertTrue(out.endswith(" ..."), out)
        self.assertEqual(manage.SUMMARY_MAX, len(out) - len(" ..."))

    def test_no_line_in_the_tree_stops_mid_word(self):
        """Every entry this command can list: the shipped themes, the add-ons and the Keys table."""
        checked = 0
        for items in (manage.addons(), manage.themes(), manage.switches()):
            for item in items:
                checked += 1
                line = manage.show_line(item)
                body = body_of(line, item)
                text = item["what"]
                if len(text) <= manage.SUMMARY_MAX:
                    self.assertEqual(text, body, line)
                    continue
                self.assertTrue(body.endswith(" ..."), line)
                head = body[: -len(" ...")]
                self.assertTrue(text.startswith(head), line)
                self.assertFalse(text[len(head)].isalnum(), line)

    def test_an_add_on_on_the_tv_keeps_its_mark_after_the_summary(self):
        addon = manage.addons()[0]
        line = manage.show_line(addon, installed={addon["package"]})
        self.assertTrue(line.endswith("  [on the TV]"), line)
        self.assertEqual(manage.summary(addon["what"]), body_of(line, addon))


if __name__ == "__main__":
    unittest.main()
