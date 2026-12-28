"""A regional override holds that region's own wording, never the English default.

`values-pt-rPT` is European Portuguese beside `values-pt`, which is Brazilian, and its own header
says it keeps "only the strings that differ from values-pt ... Everything not listed here falls back
to values-pt". Android resolves the region folder first and the language folder second, so an entry
that copies `values/strings.xml` is read *instead of* the translation underneath it. The Clock row
landed that way: `clock_format_system`, `clock_format_12` and `clock_format_24` shipped in
`values-pt-rPT` as `System`, `12-hour` and `24-hour`, while Brazilian Portuguese reads `Sistema`,
`12 horas` and `24 horas` - so a TV set to Portuguese (Portugal) showed those three labels in English
in the launcher's own settings. Nothing read either file.

Two rules, both read out of that header and out of how Android resolves the folder:

- every entry names a string `values/strings.xml` carries, since aapt drops an unknown name without a
  word and the wording then appears nowhere at all;
- an entry is not the English text where the language folder has a translation for it: a copy of the
  default is a leftover, while a word the fallback shares (`VPN`, `Wi-Fi`, `Sistema` in a language
  that spells it that way) is the same text in both and is not.

The region folders with no language folder beside them are full translations, not overrides: Chinese
ships as `values-zh-rCN` and `values-zh-rTW`, two complete scripts, and Latin American Spanish as the
`b+` form `values-b+es+419`. Android never falls back from one of those into a folder that does not
exist, so they are skipped by name rather than by luck.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "launcher" / "app" / "src" / "main" / "res"
DEFAULT = RES / "values" / "strings.xml"

# Android's region qualifier: values-pt-rPT is European Portuguese beside values-pt.
REGION_FOLDER = re.compile(r"^values-([a-z]{2,3})-r[A-Z]{2}$")


def read(path=DEFAULT):
    """{name: text} for the `<string>` entries of one strings.xml, as aapt reads them."""
    root = ET.parse(path).getroot()
    return {str(element.get("name")): (element.text or "")
            for element in root
            if element.tag == "string" and element.get("name")}


def overrides(res=RES):
    """[(region folder, language folder)] where a language folder sits beside the region one.

    `values-pt-rPT` resolves through `values-pt`, so the pair is an override and an entry that repeats
    the default is read instead of the translation. A region folder with no language folder is a
    translation in its own right and has nothing to fall back to.
    """
    found = []
    for path in sorted(res.glob("values-*/strings.xml")):
        match = REGION_FOLDER.match(path.parent.name)
        if not match:
            continue
        language = res / f"values-{match.group(1)}"
        if (language / "strings.xml").exists():
            found.append((path.parent.name, language.name))
    return found


def problems(default, fallback, override, folder="values-pt-rPT", language="values-pt"):
    """Every way one override departs from the two rules, one sentence each; empty when it is right."""
    out = []
    for key, text in sorted(override.items()):
        text = text.strip()
        if key not in default:
            out.append(f"{folder} has {key}, which values/strings.xml does not, "
                       f"so aapt drops it and the wording appears nowhere")
            continue
        english = default[key].strip()
        translated = fallback.get(key, "").strip()
        if text == english and translated and translated != english:
            out.append(f"{folder} has {key} as the English default ({text!r}) where {language} has "
                       f"{translated!r}: the region value wins, so the label is in English")
    return out


class RegionalOverrideTest(unittest.TestCase):
    """The tree as it ships."""

    def test_the_tree_has_a_regional_override(self):
        pairs = overrides()
        self.assertIn(("values-pt-rPT", "values-pt"), pairs,
                      "no regional override found: the folder was renamed, and this file no longer "
                      "reads the pair it was written for")

    def test_no_entry_copies_the_english_default(self):
        default = read()
        for folder, language in overrides():
            fallback = read(RES / language / "strings.xml")
            self.assertEqual(
                problems(default, fallback, read(RES / folder / "strings.xml"), folder, language), [])

    def test_every_entry_is_a_string_the_launcher_has(self):
        default = read()
        for folder, _ in overrides():
            unknown = sorted(set(read(RES / folder / "strings.xml")) - set(default))
            self.assertEqual(unknown, [], f"{folder} names strings values/strings.xml does not have")


class ReaderTest(unittest.TestCase):
    """The same two rules over strings written here, so a rule that stops being read stops being green."""

    def setUp(self):
        self.default = {"clock_format_system": "System", "vpn": "VPN", "app_name": "Home"}
        self.fallback = {"clock_format_system": "Sistema", "vpn": "VPN", "app_name": "Início"}

    def test_a_leftover_in_english_is_reported(self):
        out = problems(self.default, self.fallback, {"clock_format_system": "System"})
        self.assertEqual(len(out), 1)
        self.assertIn("clock_format_system", out[0])
        self.assertIn("Sistema", out[0])

    def test_european_wording_is_accepted(self):
        self.assertEqual(problems(self.default, self.fallback,
                                   {"clock_format_system": "Sistema (PT)",
                                    "app_name": "Início"}), [])

    def test_a_word_both_languages_share_is_not_a_leftover(self):
        # values-pt says `VPN` too, so the region copying `VPN` changes nothing: same text either way.
        self.assertEqual(problems(self.default, self.fallback, {"vpn": "VPN"}), [])

    def test_a_key_the_launcher_does_not_have_is_reported(self):
        out = problems(self.default, self.fallback, {"clock_formatt": "Sistema"})
        self.assertEqual(len(out), 1)
        self.assertIn("clock_formatt", out[0])

    def test_a_region_folder_with_no_language_folder_is_not_an_override(self):
        # values-zh-rCN and values-zh-rTW: Chinese ships as two complete scripts, not a base and a
        # variant, so the pair is not offered for reading.
        self.assertEqual([p for p in overrides() if p[0].startswith("values-zh")], [])


if __name__ == "__main__":
    unittest.main()
