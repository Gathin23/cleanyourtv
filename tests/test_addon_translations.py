"""Every add-on's language folders carry the English strings, and keep their arguments.

A string a `values-xx/strings.xml` leaves out is not a build error: Android falls back to the add-on's
`values/strings.xml`, so a language folder that stopped at an earlier version of a screen shows half its
words in English on a TV and nothing notices. `lintRelease` reports it as MissingTranslation, but an
add-on is built by hand, and the weather add-on's `values-de` and `values-fr` drifted that way (the
lint errors #5109 names).

So this reads every add-on under `addons/`: each `values-*/strings.xml` is held to that add-on's
`values/strings.xml`:

  * every string the English file marks translatable (the default) has an entry in the folder;
  * a translated string names no argument the English one does not take and does not change a
    conversion letter (`%1$d` written `%1$s`) - Java's Formatter throws on that line, and only on a TV
    set to that language;
  * a translated `<plurals>` carries the `other` item Android requires, and the items it shares with
    English keep their arguments.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ADDONS = ROOT / "addons"
# %1$s, %s, %1$.1f, %1$d%% - group 1 is the argument index, group 2 the conversion letter.
SPECIFIER = re.compile(r"%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?([a-zA-Z%])")


def catalog(path):
    """(strings, plurals, plural_translatable) for one strings.xml.

    strings is {name: (text, translatable)}, plurals is {(plurals name, quantity): text} and
    plural_translatable is {plurals name: translatable}.
    """
    root = ET.parse(path).getroot()
    strings, plurals, plural_translatable = {}, {}, {}
    for element in root:
        name = element.get("name")
        if not name:
            continue
        if element.tag == "string":
            strings[name] = (element.text or "", element.get("translatable") != "false")
        elif element.tag == "plurals":
            plural_translatable[name] = element.get("translatable") != "false"
            for item in element.findall("item"):
                quantity = item.get("quantity")
                if quantity:
                    plurals[(name, quantity)] = item.text or ""
    return strings, plurals, plural_translatable


def specifiers(body):
    """{argument position: conversion letter} in the order Java reads them.

    An explicit index (`%2$s`) does not advance Java's own counter for the unindexed specifiers (`%s`),
    so the two are counted apart, as Formatter does. `%%` is a literal per cent sign, not an argument.
    """
    out, implicit = {}, 0
    for match in SPECIFIER.finditer(body):
        index, conversion = match.group(1), match.group(2)
        if conversion == "%":
            continue
        if index is None:
            implicit += 1
            out[implicit] = conversion
        else:
            out[int(index)] = conversion
    return out


def specifier_problems(english, translated):
    """[why] for each argument the translation names that the English string does not take."""
    takes = specifiers(english)
    highest = max(takes, default=0)
    out = []
    for position, conversion in sorted(specifiers(translated).items()):
        if position not in takes:
            word = "argument" if highest == 1 else "arguments"
            out.append(f"names argument {position} and the English string takes {highest} {word}")
        elif takes[position] != conversion:
            out.append(f"gives argument {position} as %{conversion} where the English string takes "
                       f"%{takes[position]}")
    return out


def problems(res):
    """[one line per translation that is missing or states its arguments wrongly] for one res/ folder."""
    default_strings, default_plurals, default_plural_names = catalog(
        Path(res) / "values" / "strings.xml")
    out = []
    folders = sorted(p for p in Path(res).iterdir()
                     if p.is_dir() and p.name.startswith("values-") and (p / "strings.xml").is_file())
    for folder in folders:
        page = f"{folder.name}/strings.xml"
        strings, plurals, plural_names = catalog(folder / "strings.xml")
        for name, (body, translatable) in sorted(default_strings.items()):
            if not translatable:
                continue
            if name not in strings:
                out.append(f"{page}: `{name}` is missing, so Android shows the English text there")
                continue
            for why in specifier_problems(body, strings[name][0]):
                out.append(f"{page}: `{name}` {why}; values/strings.xml says {body.strip()!r}")
        for name in sorted({n for n, _ in default_plurals}):
            if name in plural_names or not default_plural_names.get(name, True):
                continue
            out.append(f"{page}: the plurals `{name}` is missing, so Android shows the English "
                       "text there")
        for (name, quantity), body in sorted(plurals.items()):
            if (name, quantity) not in default_plurals:
                continue
            for why in specifier_problems(default_plurals[(name, quantity)], body):
                out.append(f"{page}: the `{quantity}` item of `{name}` {why}; values/strings.xml says "
                           f"{default_plurals[(name, quantity)].strip()!r}")
        for name in sorted(plural_names):
            if (name, "other") not in plurals:
                out.append(f"{page}: the plurals `{name}` has no `other` item, which Android requires")
    return out


class AddonTranslationsTest(unittest.TestCase):
    def test_every_addon_language_folder_carries_the_english_strings(self):
        checked = []
        for addon in sorted(p for p in ADDONS.iterdir() if p.is_dir()):
            res = addon / "app" / "src" / "main" / "res"
            if not (res / "values" / "strings.xml").is_file():
                continue
            if not any(p.name.startswith("values-") and (p / "strings.xml").is_file()
                       for p in res.iterdir() if p.is_dir()):
                continue
            checked.append(addon.name)
            found = problems(res)
            self.assertEqual([], found, f"addons/{addon.name}:\n  " + "\n  ".join(found))
        self.assertGreaterEqual(len(checked), 20, "no add-on's language folders were read")

    def test_the_readers_read_the_shipped_tree(self):
        strings = folders = 0
        for addon in ADDONS.iterdir():
            res = addon / "app" / "src" / "main" / "res"
            if not (res / "values" / "strings.xml").is_file():
                continue
            for folder in res.iterdir():
                if folder.is_dir() and folder.name.startswith("values-") \
                        and (folder / "strings.xml").is_file():
                    folders += 1
                    strings += len(catalog(folder / "strings.xml")[0])
        self.assertGreaterEqual(folders, 30, "the add-on language folders were not read")
        self.assertGreaterEqual(strings, 900, "the add-on translations were not read")


class TranslationReaderTest(unittest.TestCase):
    """The same readers over a tree written here, so a reader that stops checking fails these."""

    def tree(self, english, translated, english_plurals=None, translated_plurals=None):
        root = Path(tempfile.mkdtemp())
        for folder, strings, plurals in (("values", english, english_plurals),
                                         ("values-de", translated, translated_plurals)):
            body = "".join(f'  <string name="{name}"{attrs}>{text}</string>\n'
                           for name, (text, attrs) in strings.items())
            body += plurals or ""
            (root / folder).mkdir()
            (root / folder / "strings.xml").write_text(
                f"<resources>\n{body}</resources>\n", encoding="utf-8")
        return root

    def test_a_missing_translation_is_reported(self):
        res = self.tree({"setting_units": ("Temperature units", ""), "option_on": ("On", "")},
                        {"option_on": ("An", "")})
        found = problems(res)
        self.assertEqual(1, len(found), found)
        self.assertIn("`setting_units` is missing", found[0])

    def test_a_string_marked_not_translatable_is_left_alone(self):
        res = self.tree({"app_name": ("Panchang", ' translatable="false"'),
                         "today": ("Today", "")},
                        {"today": ("Heute", "")})
        self.assertEqual([], problems(res))

    def test_a_missing_plurals_is_reported(self):
        english = ('  <plurals name="day_count">\n'
                   '    <item quantity="one">%1$d day</item>\n'
                   '    <item quantity="other">%1$d days</item>\n  </plurals>\n')
        res = self.tree({}, {}, english_plurals=english)
        found = problems(res)
        self.assertEqual(1, len(found), found)
        self.assertIn("the plurals `day_count` is missing", found[0])

    def test_a_conversion_letter_that_moved_is_reported(self):
        res = self.tree({"high_low": ("%1$d° / %2$d°", "")},
                        {"high_low": ("%1$s° / %2$d°", "")})
        found = problems(res)
        self.assertEqual(1, len(found), found)
        self.assertIn("gives argument 1 as %s where the English string takes %d", found[0])

    def test_an_argument_the_english_string_does_not_take_is_reported(self):
        res = self.tree({"setting_value": ("%1$s · %2$s", "")},
                        {"setting_value": ("%1$s · %2$s · %3$s", "")})
        found = problems(res)
        self.assertEqual(1, len(found), found)
        self.assertIn("names argument 3 and the English string takes 2 arguments", found[0])

    def test_a_dropped_specifier_is_left_alone(self):
        res = self.tree({"setting_value": ("%1$s · %2$s", "")},
                        {"setting_value": ("%1$s", "")})
        self.assertEqual([], problems(res))

    def test_a_plural_without_other_is_reported(self):
        english = ('  <plurals name="day_count">\n'
                   '    <item quantity="one">%1$d day</item>\n'
                   '    <item quantity="other">%1$d days</item>\n  </plurals>\n')
        german = ('  <plurals name="day_count">\n'
                  '    <item quantity="one">%1$d Tag</item>\n  </plurals>\n')
        res = self.tree({}, {}, english_plurals=english, translated_plurals=german)
        found = problems(res)
        self.assertEqual(1, len(found), found)
        self.assertIn("the plurals `day_count` has no `other` item", found[0])


if __name__ == "__main__":
    unittest.main()
