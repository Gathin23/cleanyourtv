"""The day the story section says its press numbers were read, against the newest article they count.

Every front page that carries the story paragraph closes its coverage sentence with a parenthetical that
dates the three numbers: "(numbers as of 30 October 2026)" in README.md, "(Stand: 30. Oktober 2026)" in the
German page, "(stand 30 oktober 2026)" in the Dutch one, "(станом на 30 жовтня 2026 року)" in the Ukrainian
one, "(rakamlar 30 Ekim 2026 itibarıyla)" in the Turkish one and "(dados de 30 de outubro de 2026)" in the
Portuguese one. Nothing read any of them: tests/test_press_counts.py reads the three numbers and the totals
beside them, so the date could say anything.

It said a day too early on all six. docs/PRESS.md's intro states 412 articles from 54 countries and 229
videos, and 31 October is when those numbers were counted: 31092430 (30 October, 21:48) left the page at
"351 from 46 countries" and 188 videos, fe9ad320 (31 October, 00:01) took the videos to 229, and 8d5b54dc
(31 October, 13:52) and 57c00a40 (31 October, 14:08) brought the articles to 412 from 49 and then 54
countries. The newest article row in the same page is dated 31 October. A count read on 30 October cannot
hold an article published on the 31st, so each of the six pages offered a reader numbers dated a day older
than the newest article behind them.

The rule is the one the same page already applies to its video table: "views as of 30 Oct" may not be
earlier than the newest video row (tests/test_press_counts.py holds the two together, docs/workflows/press.md
step 3 says so). A page's date is held here the same way, down to 0 >= newest article row, and the clause is
read off every page whose story paragraph carries one - found by the words around it, not by a list of
names, so a translation that copies the sentence is read the day it lands.

A page that carries no such parenthetical is not judged: README.he.md writes its own "נכון ל־30 באוקטובר
2026" about the stars in the paragraph before, and its coverage sentence ends at the press link. Reading
only the parenthetical that follows the link is what keeps that sentence - a statement about a star count,
not about the press numbers - out of this check.

README.uz.md, added with the Uzbek translation (0102a9a9), dates its numbers too - "(raqamlar 2026-yil
31-oktabr holatiga)" - and this check read it as dating nothing: the month is the Uzbek "oktabr", which the
month table did not carry, and the page writes the year before the day rather than after the month, which is
the only place the year was looked for. So the seventh page sat outside a rule the other six are held to,
and a sweep that moved the six and left this one would have stayed green. The month table gains the Uzbek
names and the year is read on either side of the month; the pin and the reader test name the page.

README.fr.md, added with the French translation (d5b8068f), closes the same sentence with "(chiffres au 9
novembre 2026)" and was read the same way - as dating nothing. French writes the month as "novembre", a name
the table did not carry, so the ninth page sat outside the rule: a press sweep that moved the eight and left
this one stayed green, which is what the Uzbek paragraph above describes for the seventh. The month table
gains the French names; the pin and the reader tests name the page.

README.es.md, added with the Spanish translation (673c4723), closes it with "(datos del 9 de noviembre de
2026)" and was read the same way again: "noviembre" is not "novembro", so the Spanish page's date parsed to
nothing and the page sat outside the rule the other eight are held to. The month table gains the Spanish
names; the pin and the reader tests name the page.

README.he.md, added with the Hebrew translation (4af8a7ee), was the one page outside even that: its coverage
sentence ended at the press link with no parenthetical at all, where the pages above close theirs with the day
their numbers were read, so a reader of that page was given 546 articles and 673 videos with no day on them
and a sweep could move the numbers without anything noticing. Its date is also written the way a Hebrew date
writes one - the month carries the ב prefix, "נכון ל־14 בנובמבר 2026" - which the month table did not carry, so
a parenthetical added there alone would still have parsed to nothing. The page closes its coverage sentence
with that parenthetical now, the table gains the prefixed Hebrew month names, and the pin and the reader tests
name the page like the nine above it.

docs/workflows/press.md tells a contributor how many other front pages date their numbers, beside the
Uzbek shape it uses as the example of a language that writes the date its own way, and that count stops
being true the moment a translation lands with a dated sentence: it still read "the other eight" with
twelve pages dating their numbers, so a reader was told to expect a parser that held eight. The recipe now
says eleven, and this file reads the phrase and the dated pages together, so the next translation that
dates its numbers fails here rather than leaving the sentence to count the tree from memory.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import tempfile
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
PRESS = ROOT / "docs" / "PRESS.md"
RECIPE = ROOT / "docs" / "workflows" / "press.md"

# Small counts the recipe writes as words, so a translation that starts dating its numbers makes the
# recipe's own count fail here rather than slipping past a test that re-reads the word by hand.
COUNT_WORDS = {
    "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9,
    "ten": 10, "eleven": 11, "twelve": 12, "thirteen": 13, "fourteen": 14, "fifteen": 15,
    "sixteen": 16, "seventeen": 17, "eighteen": 18, "nineteen": 19, "twenty": 20,
}

# The link every front page uses to point at the press list, in the story paragraph.
PRESS_LINK = re.compile(r"\[docs/PRESS\.md\]\([^)]*\)")
# The parenthetical that follows it, which dates the numbers: "(numbers as of 31 October 2026)".
CLAUSE = re.compile(r"\(([^()]{5,90})\)")
# A row's date cell in docs/PRESS.md is "31&nbsp;Oct"; a month name is spelled out in each translation.
DATE_CELL = re.compile(r"\|\s*(\d{1,2})&nbsp;([A-Za-z]{3})\s*\|")
ARTICLE_MONTHS = {name: number for number, name in enumerate(
    ("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"), 1)}

# The month names a page in each language can date the numbers with, spelled the way a date spells them:
# German "31. Oktober", Ukrainian "31 жовтня" (genitive), Turkish "31 Ekim", Portuguese "31 de outubro",
# Uzbek "31-oktabr" (README.uz.md writes the day and the month joined by a hyphen), French "9 novembre",
# Spanish "9 de noviembre" (README.es.md, which is not the Portuguese "novembro"), Hebrew "14 בנובמבר"
# (README.he.md, where the month carries the ב prefix a Hebrew date puts in front of it), Greek
# "14 Νοεμβρίου" (README.el.md, the genitive a Greek date uses) and Hungarian "2026. december 6-i"
# (README.hu.md, year first and the day after the month).
MONTHS = (
    ("January", "February", "March", "April", "May", "June", "July", "August", "September", "October",
     "November", "December"),
    ("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober",
     "November", "Dezember"),
    ("januari", "februari", "maart", "april", "mei", "juni", "juli", "augustus", "september", "oktober",
     "november", "december"),
    ("січня", "лютого", "березня", "квітня", "травня", "червня", "липня", "серпня", "вересня", "жовтня",
     "листопада", "грудня"),
    ("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım",
     "Aralık"),
    ("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro",
     "novembro", "dezembro"),
    ("yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentabr", "oktabr", "noyabr",
     "dekabr"),
    ("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre",
     "novembre", "décembre"),
    ("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre",
     "noviembre", "diciembre"),
    # Hebrew writes the month of a date with the ב prefix in front of its name: "14 בנובמבר 2026".
    ("בינואר", "בפברואר", "במרץ", "באפריל", "במאי", "ביוני", "ביולי", "באוגוסט", "בספטמבר", "באוקטובר",
     "בנובמבר", "בדצמבר"),
    ("Ιανουαρίου", "Φεβρουαρίου", "Μαρτίου", "Απριλίου", "Μαΐου", "Ιουνίου", "Ιουλίου", "Αυγούστου",
     "Σεπτεμβρίου", "Οκτωβρίου", "Νοεμβρίου", "Δεκεμβρίου"),
    ("január", "február", "március", "április", "május", "június", "július", "augusztus", "szeptember",
     "október", "november", "december"),
)


def month_numbers():
    """{month name, casefolded: its number}, the nine languages the front pages are written in."""
    out = {}
    for names in MONTHS:
        for number, name in enumerate(names, 1):
            out.setdefault(name.casefold(), number)
    return out


MONTH_NAMES = month_numbers()


def paragraphs(text):
    """The page's paragraphs, blank line by blank line."""
    return [block.strip() for block in re.split(r"\n\s*\n", text) if block.strip()]


def story_paragraph(text):
    """The paragraph that repeats the press numbers: it links docs/PRESS.md and names YouTube."""
    for paragraph in paragraphs(text):
        if PRESS_LINK.search(paragraph) and "YouTube" in paragraph:
            return paragraph
    return None


def date_clause(text):
    """The parenthetical that follows the press link in the story paragraph, or None.

    Only the text just after the link is read. A page may date something else in the story - README.he.md
    dates the stars it had on 30 October in the sentence before - and that is not this date.
    """
    paragraph = story_paragraph(text)
    if paragraph is None:
        return None
    link = PRESS_LINK.search(paragraph)
    if link is None:  # story_paragraph() only answers a paragraph that holds the link
        return None
    after = paragraph[link.end():]
    found = CLAUSE.search(after[:120])
    return found.group(1) if found else None


def clause_date(clause):
    """(year, month, day) the clause names, or None when it names no date this check can read.

    Read around a month name: the day is the last number before it and the year the first four-digit
    number after it, which covers "31 October 2026", "31. Oktober 2026", "станом на 31 жовтня 2026 року",
    "rakamlar 31 Ekim 2026 itibarıyla" and "dados de 31 de outubro de 2026" without a rule per language.
    The year is read before the month too when it is not after it: README.uz.md writes
    "(raqamlar 2026-yil 31-oktabr holatiga)", the year first, so looking only after the month read that
    page as dating nothing at all. The day is read after the month too when it is not before it:
    README.hu.md writes "(a számok 2026. december 6-i állapot szerint)", year, month, day. The day
    before the month may not be the tail of that year: without the lookbehind, the last two digits of
    "2026. " read as day 26 and the Hungarian clause parsed to 26 December instead of the 6th.
    """
    if not clause:
        return None
    low = clause.casefold()
    found = []
    for word, month in MONTH_NAMES.items():
        match = re.search(rf"(?<!\w){re.escape(word)}(?!\w)", low)
        if match:
            found.append((match.start(), match.end(), month))
    for start, end, month in sorted(found):
        day = (re.search(r"(?<!\d)(\d{1,2})\D{0,8}$", low[:start])
               or re.search(r"^\D{0,8}?(\d{1,2})(?!\d)", low[end:]))
        year = re.search(r"\d{4}", low[end:]) or re.search(r"\d{4}", low[:start])
        if day and year:
            return (int(year.group()), month, int(day.group(1)))
    return None


def dated_pages(root=ROOT):
    """[(name, date)] for every front page whose story dates the numbers, in name order."""
    out = []
    for path in sorted(Path(root).glob("README*.md")):
        date = clause_date(date_clause(path.read_text(encoding="utf-8")))
        if date is not None:
            out.append((path.name, date))
    return out


def article_text(text):
    """docs/PRESS.md up to the Videos section, which is the articles' half of the page."""
    lines = text.splitlines()
    for number, line in enumerate(lines):
        if line.startswith("## Videos"):
            return "\n".join(lines[:number])
    return text


def newest_article(text):
    """(month, day) of the newest article row, or None when the page has no dated row."""
    rows = []
    for day, month in DATE_CELL.findall(article_text(text)):
        if month in ARTICLE_MONTHS:
            rows.append((ARTICLE_MONTHS[month], int(day)))
    return max(rows) if rows else None


def stale_pages(root=ROOT, press=None):
    """[(name, its date, the newest article row)] for every dated page behind that row.

    The rows in docs/PRESS.md carry a day and a month, no year, so the comparison is the month and the
    day: a page dated in another year is a typo a reader sees, not one this check can read.
    """
    press = Path(press) if press is not None else Path(root) / "docs" / "PRESS.md"
    newest = newest_article(press.read_text(encoding="utf-8"))
    if newest is None:
        return []
    out = []
    for name, (year, month, day) in dated_pages(root):
        if (month, day) < newest:
            out.append((name, (year, month, day), newest))
    return out


class TreeTest(unittest.TestCase):
    """The ten pages on main today, and the day their numbers were counted."""

    def test_no_page_dates_the_press_numbers_before_the_newest_article(self):
        behind = stale_pages()
        named = "; ".join(f"{name} says {day}/{month}/{year}, the newest article row is {newest[1]}/{newest[0]}"
                          for name, (year, month, day), newest in behind)
        self.assertEqual([], behind,
                         f"{named}: a count read that day cannot hold an article published later, so the "
                         f"page's date has to move with the sweep")

    def test_the_pages_that_date_the_numbers_today(self):
        self.assertEqual(
            {"README.md", "README.de.md", "README.el.md", "README.es.md", "README.fr.md", "README.he.md", "README.hu.md",
             "README.nl.md",
             "README.pt-BR.md", "README.tr.md", "README.uk.md", "README.uz.md"},
            {name for name, _ in dated_pages()},
            "the front pages that close the coverage sentence with a date; a translation that copies the "
            "clause is read without being added here, and one that stops dating its numbers is a change")

    def test_the_dated_pages_name_a_month_the_press_page_uses(self):
        for name, (year, month, day) in dated_pages():
            self.assertIn(month, set(ARTICLE_MONTHS.values()), f"{name}'s month is one the press page uses")
            self.assertEqual(2026, year,
                             f"{name} dates the press numbers in a year the lists do not cover")

    def test_the_recipe_counts_the_other_dated_pages_as_the_check_does(self):
        # docs/workflows/press.md tells a contributor how the date check reads a page's parenthetical, and
        # names the Uzbek shape beside the count of other dated pages. The count went stale when the
        # Hungarian translation dated its numbers; read it from the pages instead of trusting a number in
        # prose, so the next page that dates them fails here until the recipe follows.
        text = RECIPE.read_text(encoding="utf-8")
        found = re.search(r"date check reads that shape like the other ([a-z-]+)", text)
        word = found.group(1) if found else ""
        self.assertIn(word, COUNT_WORDS, f"docs/workflows/press.md no longer counts the other dated pages "
                                         f"(reads {word!r}), or names a word this test cannot read")
        self.assertEqual(
            len(dated_pages()) - 1, COUNT_WORDS[word],
            f"docs/workflows/press.md counts the other dated pages as {word} and {len(dated_pages())} "
            "front pages date their numbers")


class ReaderTest(unittest.TestCase):
    """The clause is read in every language the pages write it in, and only where it dates the numbers."""

    STORY = "The coverage: 412 articles from 54 countries and 229 videos, all in [docs/PRESS.md](docs/PRESS.md)"

    def test_each_page_s_clause_parses_to_its_own_day(self):
        expected = {
            "README.md": (2026, 12, 6),
            "README.de.md": (2026, 12, 6),
            "README.es.md": (2026, 12, 6),
            "README.el.md": (2026, 12, 6),
            "README.fr.md": (2026, 12, 6),
            "README.he.md": (2026, 12, 6),
            "README.nl.md": (2026, 12, 6),
            "README.uk.md": (2026, 12, 6),
            "README.tr.md": (2026, 12, 6),
            "README.pt-BR.md": (2026, 12, 6),
            "README.uz.md": (2026, 12, 6),
            "README.hu.md": (2026, 12, 6),
        }
        for name, date in expected.items():
            text = (ROOT / name).read_text(encoding="utf-8")
            self.assertEqual(date, clause_date(date_clause(text)), f"{name}'s dated clause")

    def test_a_clause_in_each_language_reads_the_same_way(self):
        for clause, date in (
            ("numbers as of 31 October 2026", (2026, 10, 31)),
            ("Stand: 31. Oktober 2026", (2026, 10, 31)),
            ("stand 31 oktober 2026", (2026, 10, 31)),
            ("станом на 31 жовтня 2026 року", (2026, 10, 31)),
            ("rakamlar 31 Ekim 2026 itibarıyla", (2026, 10, 31)),
            ("dados de 31 de outubro de 2026", (2026, 10, 31)),
            ("raqamlar 2026-yil 31-oktabr holatiga", (2026, 10, 31)),
            ("chiffres au 31 octobre 2026", (2026, 10, 31)),
            ("datos del 31 de octubre de 2026", (2026, 10, 31)),
            ("המספרים נכון ל־31 באוקטובר 2026", (2026, 10, 31)),
            ("a számok 2026. december 6-i állapot szerint", (2026, 12, 6)),
        ):
            self.assertEqual(date, clause_date(clause), clause)

    def test_a_page_that_dates_something_else_is_not_read(self):
        # A story that dates its star count in the sentence before and closes on the press link with no
        # parenthetical is dating something else, not the press numbers: nothing to hold.
        text = ("# CleanYourTV\n\nנכון ל־30 באוקטובר 2026 הוא צבר יותר מ־46 אלף כוכבים.\n"
                "סיקור בתקשורת: 412 כתבות ו־229 סרטונים ב־YouTube. [docs/PRESS.md](docs/PRESS.md)\n\n## Contributing\n")
        self.assertIsNone(date_clause(text))
        self.assertIsNone(clause_date(date_clause(text)))

    def test_an_unknown_month_is_not_read_as_a_date(self):
        self.assertIsNone(clause_date("numbers as of 31 Octember 2026"))

    def test_a_page_a_day_behind_the_newest_row_is_reported(self):
        with tempfile.TemporaryDirectory() as root:
            root = Path(root)
            (root / "docs").mkdir()
            (root / "docs" / "PRESS.md").write_text(
                "# Press\n\n412 articles.\n\n| Outlet | [Headline](https://example.com/a) | 31&nbsp;Oct |\n"
                "\n## Videos\n\n| Channel | [Title](https://example.com/v) | 28&nbsp;Oct | Views |\n",
                encoding="utf-8")
            (root / "README.md").write_text(
                "# CleanYourTV\n\nThe lists now cover 450 TV models from 122 brands. The coverage: 412 articles "
                "from 54 countries and 229 videos on YouTube and Bilibili, all in [docs/PRESS.md](docs/PRESS.md) "
                "(numbers as of 30 October 2026).\n", encoding="utf-8")
            self.assertEqual([("README.md", (2026, 10, 30), (10, 31))], stale_pages(root))

    def test_the_same_page_a_day_later_is_not_reported(self):
        with tempfile.TemporaryDirectory() as root:
            root = Path(root)
            (root / "docs").mkdir()
            (root / "docs" / "PRESS.md").write_text(
                "# Press\n\n| Outlet | [Headline](https://example.com/a) | 31&nbsp;Oct |\n"
                "\n## Videos\n\n| Channel | [Title](https://example.com/v) | 28&nbsp;Oct | Views |\n",
                encoding="utf-8")
            (root / "README.md").write_text(
                "# CleanYourTV\n\nThe coverage: 412 articles from 54 countries and 229 videos on YouTube and "
                "Bilibili, all in [docs/PRESS.md](docs/PRESS.md) (numbers as of 31 October 2026).\n",
                encoding="utf-8")
            self.assertEqual([], stale_pages(root))

    def test_the_video_rows_are_not_the_articles_half(self):
        text = ("# Press\n\n| Outlet | [Headline](https://example.com/a) | 29&nbsp;Oct |\n"
                "\n## Videos\n\n| Channel | [Title](https://example.com/v) | 31&nbsp;Oct | Views |\n")
        self.assertEqual((10, 29), newest_article(text))
