"""tools/philips-api.py reads the TV's address the way tools/tv.py, adb-closed.py and relay.py do.

All four take TV_HOST. tv.py and the other two strip the spaces and newlines around the address - a
copy out of a web page or a chat message comes with them, and tv.py and adb-closed.py both have cases
that pin the stripped form. philips-api.py read the word as it was, so `TV_HOST=" 192.168.1.50 "`
built `https:// 192.168.1.50 :1926/6/system`, urllib refused the URL for the space in it, and the run
ended with "nothing answered on 1926 and 1925 ... the set may be off, asleep or still starting" -
a diagnosis of the TV's network and power for a word that named the TV correctly, in the report the
owner reads before checking whether org.droidtv.xtv is still enabled. A TV_HOST of only spaces did
the same instead of printing the usage line.

The padded forms are read as the address they carry: the two ports are asked on the address alone, a
usage line is printed for a word that is nothing but whitespace before any URL is built, and a shape
that was refused before - a URL, a path, IP:port, a trailing colon - is still refused with the same
sentence, since the outer spaces are not what is wrong with it.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import contextlib
import importlib.util
import io
import json
import sys
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("philips_api", ROOT / "tools" / "philips-api.py")
philips_api = importlib.util.module_from_spec(spec)
spec.loader.exec_module(philips_api)

SYSTEM = json.dumps({
    "name": "77OLED806/12",
    "api_version": {"Major": 6, "Minor": 1, "Patch": 0},
    "featuring": {"systemfeatures": {"pairing_type": "digest_auth_pairing"},
                  "jsonfeatures": {"ambilight": ["LoungeLight"]}},
})


def run(answers, argv=("philips-api.py",)):
    """(exit code, stdout, urls asked, stderr); a URL the test does not answer times out."""
    asked = []

    def fake_get(url, timeout=8):
        asked.append(url)
        return answers.get(url, (None, "timed out", TimeoutError("timed out")))

    out, err = io.StringIO(), io.StringIO()
    with mock.patch.object(philips_api, "get", fake_get), contextlib.redirect_stdout(out), \
            contextlib.redirect_stderr(err):
        code = philips_api.main(list(argv))
    return code, out.getvalue(), asked, err.getvalue()


class APaddedAddressIsTheAddressInside(unittest.TestCase):
    def test_spaces_and_newlines_around_the_given_address_are_stripped(self):
        for word in (" 192.168.1.50 ", "\t192.168.1.50\n", " \n192.168.1.50\t"):
            with self.subTest(word=word):
                base = "https://192.168.1.50:1926/6/"
                answers = {base + "system": (200, SYSTEM, None)}
                answers.update({base + p: (401, "", None) for p in philips_api.PROBE})
                code, out, asked, err = run(answers, argv=("philips-api.py", word))
                self.assertEqual(code, 0, out + err)
                self.assertIn("API on https://192.168.1.50:1926", out)
                self.assertEqual([f"{base}system"], [u for u in asked if u.endswith("/6/system")])

    def test_a_padded_tv_host_in_the_environment_is_stripped_too(self):
        base = "https://192.168.1.50:1926/6/"
        answers = {base + "system": (200, SYSTEM, None)}
        answers.update({base + p: (401, "", None) for p in philips_api.PROBE})
        with mock.patch.dict("os.environ", {"TV_HOST": " 192.168.1.50\n"}):
            code, out, asked, err = run(answers)
        self.assertEqual(code, 0, out + err)
        self.assertEqual([f"{base}system"], [u for u in asked if u.endswith("/6/system")])

    def test_a_padded_address_is_not_blamed_on_the_tv(self):
        # The shape before the fix: a space in the URL, urllib's refusal, and the report the owner
        # gets for a TV that is off or asleep.
        code, out, asked, err = run({}, argv=("philips-api.py", " 192.168.1.50 "))
        self.assertEqual(code, 2)
        self.assertEqual(["https://192.168.1.50:1926/6/system", "http://192.168.1.50:1925/6/system"], asked)
        self.assertIn("could not check 192.168.1.50:", err)
        self.assertNotIn("control characters", out + err)

    def test_a_word_of_only_whitespace_prints_the_usage_line_and_asks_nothing(self):
        for label, argv, env in (
            ("argv", ("philips-api.py", "   "), {"TV_HOST": ""}),
            ("argv-newline", ("philips-api.py", "\n\t "), {"TV_HOST": ""}),
            ("env", ("philips-api.py",), {"TV_HOST": "  \n"}),
        ):
            with self.subTest(source=label):
                with mock.patch.dict("os.environ", env):
                    code, out, asked, err = run({}, argv=argv)
                self.assertEqual(code, 2)
                self.assertEqual([], asked, "a URL was built from a blank address: %s" % asked)
                self.assertEqual("", out)
                self.assertIn("philips-api.py [tv ip]", err)
                self.assertIn("the IP defaults to TV_HOST", err)

    def test_a_refused_shape_with_spaces_around_it_keeps_its_own_sentence(self):
        for word, want in ((" 192.168.1.50:1926 ", "192.168.1.50:1926 carries a port"),
                           (" http://192.168.1.50 ", "is a URL, not the TV's address"),
                           (" 192.168.1.50/tv ", "has a / in it"),
                           (" fe80::1 ", "is an IPv6 address written without brackets")):
            with self.subTest(word=word):
                code, out, asked, err = run({}, argv=("philips-api.py", word))
                self.assertEqual(code, 2)
                self.assertEqual([], asked)
                self.assertIn(want, err)
                self.assertNotIn("control characters", out + err)

    def test_a_padded_tv_host_with_a_port_is_refused_with_the_address_to_pass(self):
        with mock.patch.dict("os.environ", {"TV_HOST": " 192.168.1.50:1926 "}):
            code, out, asked, err = run({})
        self.assertEqual(code, 2)
        self.assertEqual([], asked)
        self.assertIn("192.168.1.50:1926 carries a port", err)
        self.assertIn("pass the TV's address alone: 192.168.1.50.", err)

    def test_a_trailing_space_after_the_colon_is_the_trailing_colon_it_is(self):
        # Whitespace is stripped before the shape is read, as in adb-closed.py: "192.168.1.50: " is
        # "192.168.1.50:", a colon with nothing after it, and is named that way without a URL asked.
        code, out, asked, err = run({}, argv=("philips-api.py", "192.168.1.50: "))
        self.assertEqual(code, 2)
        self.assertEqual([], asked)
        self.assertIn("192.168.1.50: ends in a colon with nothing after it", err)


if __name__ == "__main__":
    unittest.main()
