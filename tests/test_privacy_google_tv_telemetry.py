"""tools/privacy.py names the Google TV telemetry packages that lists in examples/ already disable.

The Chromecast with Google TV HD and 4K and Google TV Streamer lists disable
com.google.android.tv.remotecontrol.logging, the 4K lists com.google.android.apps.tv.netoscope as
well, and many lists com.android.tv.feedbackconsent and com.google.android.partnersetup. The audit
knew only com.google.android.feedback, and none of the four matches its name hint, so on a
Chromecast with Google TV 4K (Google TV 14) the report left all four out, and --write left out
partnersetup, which was still enabled there.

com.android.tv.feedbackconsent runs in android.uid.system: AOSP's manifest says so, and that
Chromecast prints appId=1000 for it. Its dump therefore ends with the system UID's grants,
RECORD_AUDIO among them, although it asks only for READ_LOGS and DUMP. The dumps here follow that
TV's, in the shape test_privacy_android14_uid.py builds, so the report, and the list --write leaves
on a stock Google TV 14 where feedbackconsent is still on, must say it shares the system UID and
never that it declares RECORD_AUDIO. That needs the appId= fix tested there: without it, both read
"declares RECORD_AUDIO".

tools/tv.py is the fake from test_privacy_audit.py, so the real audit runs and only ADB is
simulated.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_privacy_android14_uid import dump, entry  # noqa: E402
from test_privacy_audit import FAKE_TV  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import privacy  # noqa: E402
import recovery  # noqa: E402

LOGGING = "com.google.android.tv.remotecontrol.logging"
NETOSCOPE = "com.google.android.apps.tv.netoscope"
CONSENT = "com.android.tv.feedbackconsent"
PARTNER = "com.google.android.partnersetup"
FEEDBACK = "com.google.android.feedback"
LOGKIT = "com.tcl.logkit"
SAMBA = "tv.samba.ssm"
NEW = [LOGGING, NETOSCOPE, CONSENT, PARTNER]
# The four as that Chromecast prints them: their own appId and part of what they request. None of
# them asks for RECORD_AUDIO; feedbackconsent is in the system UID, which holds it.
DUMPS = {
    LOGGING: dump("appId", 10046, ["android.permission.RECEIVE_BOOT_COMPLETED",
                                   "android.permission.BLUETOOTH_CONNECT"], name=LOGGING),
    NETOSCOPE: dump("appId", 10042, ["android.permission.DUMP", "android.permission.INTERNET",
                                     "android.permission.ACCESS_WIFI_STATE"], name=NETOSCOPE),
    CONSENT: dump("appId", 1000, ["android.permission.READ_LOGS", "android.permission.DUMP"],
                  shared="android.uid.system", name=CONSENT),
    PARTNER: dump("appId", 10045, ["android.permission.RECEIVE_BOOT_COMPLETED",
                                   "android.permission.INTERNET"], name=PARTNER),
}


def disabled_by_folder():
    """examples/<folder> -> the packages its lists disable."""
    folders = {}
    for path in sorted((ROOT / "examples").glob("*/*.txt")):
        folders.setdefault(path.parent.name, set()).update(recovery.read_list(path))
    return folders


def brands(examples=None):
    """examples/<folder> -> the brand its tv.json names, for the folders that ship one.

    A note that counts "TCL lists" is counting folders, so the brand a folder's own tv.json
    carries is what decides one, not the folder's name: examples/semp-tcl-50p8m is a TCL set.
    """
    known = {}
    for path in sorted((Path(examples) if examples else ROOT / "examples").glob("*/tv.json")):
        known[path.parent.name] = json.loads(path.read_text(encoding="utf-8")).get("brand")
    return known


class AuditTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name)
        self.repo = self.base / "repo"
        tools = self.repo / "tools"
        tools.mkdir(parents=True)
        shutil.copy2(ROOT / "tools" / "privacy.py", tools / "privacy.py")
        (tools / "tv.py").write_text(FAKE_TV, encoding="utf-8")
        self.script = tools / "privacy.py"
        self.state_path = self.base / "tv-state.json"
        # The state of the Chromecast with Google TV 4K after its list: partnersetup is still on.
        self.tv(disabled=[FEEDBACK, LOGGING, NETOSCOPE, CONSENT])

    def tv(self, disabled):
        self.state_path.write_text(json.dumps({
            "installed": [FEEDBACK] + NEW + ["com.example.plain"],
            "disabled": disabled,
            "voice": {},
            "dumps": DUMPS,
            "appops": {},
        }), encoding="utf-8")

    def run_script(self, *args):
        env = dict(os.environ, TV_HOST="192.168.1.50", FAKE_TV_STATE=str(self.state_path))
        return subprocess.run([sys.executable, str(self.script), *args], cwd=self.repo, env=env,
                              capture_output=True, text=True, stdin=subprocess.DEVNULL, timeout=120)

    def test_the_report_lists_them_under_telemetry(self):
        result = self.run_script()
        self.assertEqual(result.returncode, 0, result.stderr)
        telemetry = result.stdout.split("Telemetry and analytics\n", 1)[1].split("\n\n", 1)[0]
        for name in (LOGGING, NETOSCOPE, CONSENT):
            self.assertIn(f"disabled  {name}", telemetry)
        self.assertIn(f"enabled   {PARTNER}", telemetry)
        self.assertIn("RLZ partner-attribution pings", telemetry)
        self.assertNotIn("Matched by name only", result.stdout)

    def test_write_adds_the_one_still_enabled(self):
        target = self.base / "privacy.txt"
        result = self.run_script("--write", str(target))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(recovery.read_list(target), [PARTNER])

    def test_feedbackconsent_shares_the_system_uid(self):
        result = self.run_script()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("shares the system UID (uid 1000)", entry(result.stdout, CONSENT))
        # None of the four asks for the microphone, so no line may say one does.
        self.assertNotIn("declares RECORD_AUDIO", result.stdout)

    def test_a_stock_tv_s_list_does_not_claim_the_microphone(self):
        # Before any list all five are on, so --write names feedbackconsent too, with its first
        # evidence line, in a file that may be shared (docs/workflows/tv-list.md).
        self.tv(disabled=[])
        target = self.base / "privacy.txt"
        result = self.run_script("--write", str(target))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(sorted(recovery.read_list(target)), sorted([FEEDBACK] + NEW))
        written = target.read_text(encoding="utf-8")
        line = next(line for line in written.splitlines() if line.startswith(CONSENT))
        self.assertIn("(shares the system UID (uid 1000)", line)
        self.assertNotIn("declares RECORD_AUDIO", written)


class CatalogueTest(unittest.TestCase):
    def test_they_are_telemetry_rows(self):
        for name in NEW:
            with self.subTest(package=name):
                self.assertEqual(privacy.CATALOGUE[name][0], "telemetry")
                self.assertFalse(privacy.NAME_HINT.search(name), "the catalogue is what finds it")

    def test_no_row_is_a_package_disable_sh_refuses(self):
        # --write puts every catalogue row the TV has into the list, and tools/disable.sh refuses a
        # list that names a core package (#884).
        self.assertEqual(recovery.core_packages(list(privacy.CATALOGUE)), [])

    def test_the_lists_a_note_names_disable_the_package(self):
        folders = disabled_by_folder()
        named = {
            LOGGING: ("Chromecast HD and 4K and Google TV Streamer lists",
                      ("google-chromecast-gtv-hd", "google-chromecast-gtv-4k",
                       "google-tv-streamer-4k-kirkwood")),
            NETOSCOPE: ("Chromecast with Google TV 4K lists", ("google-chromecast-gtv-4k",)),
        }
        for name, (words, expected) in named.items():
            self.assertIn(words, privacy.CATALOGUE[name][1])
            for folder in expected:
                with self.subTest(package=name, folder=folder):
                    self.assertIn(name, folders[folder])

    def test_the_shares_in_the_notes_match_examples(self):
        folders = disabled_by_folder()
        total = len(folders)
        both = sum(1 for names in folders.values() if CONSENT in names and FEEDBACK in names)
        partner = sum(1 for names in folders.values() if PARTNER in names)
        self.assertIn("about one in five lists", privacy.CATALOGUE[CONSENT][1])
        self.assertTrue(0.15 <= both / total <= 0.25, f"{both} of {total} lists")
        # 219 of the 548 lists disable it - two in five (0.3996), not a third as the note said when
        # the tree was smaller, so the note and this band move together, as the TCL one below does.
        # The ceiling used to be 0.40 with the tree at 0.3996: a list PR that added one folder naming
        # the package put it at 220 of 549 (0.4007) and reddened the suite for a list that is fine
        # (#4950). The band sits 0.06 either side of the words, as that TCL band does, so an
        # ordinary list no longer decides the check.
        self.assertIn("about two in five of the lists", privacy.CATALOGUE[PARTNER][1])
        self.assertTrue(0.34 <= partner / total <= 0.46, f"{partner} of {total} lists")

    def test_the_tcl_share_in_the_logkit_note_matches_the_tcl_lists(self):
        # The third share in the catalogue, and the one nothing measured: the note said "most TCL
        # lists" while 36 of the 89 folders whose tv.json says TCL disable it, which is about two
        # in five. The other two shares are read above; a note that counts folders needs this one.
        folders = disabled_by_folder()
        named = brands()
        tcl = [name for name in folders if named.get(name) == "TCL"]
        self.assertGreaterEqual(len(tcl), 60, "the brand reader has to find the TCL folders")
        disabled = sum(1 for name in tcl if LOGKIT in folders[name])
        self.assertIn("about two in five TCL lists", privacy.CATALOGUE[LOGKIT][1])
        self.assertTrue(0.34 <= disabled / len(tcl) <= 0.46,
                        f"{disabled} of {len(tcl)} TCL lists disable it")

    def test_the_sony_and_philips_shares_in_the_samba_note_match_their_lists(self):
        # The note gave an exact count ("34 Sony and 5 Philips lists") that nothing refreshed, so one
        # more Sony list made it wrong without reddening anything (#5031). The reader wants to know
        # whether a Sony or Philips set usually carries it, so the note states the share, as the
        # TCL and partnersetup rows do, and this holds that share against the folders themselves.
        folders = disabled_by_folder()
        named = brands()
        for brand, words, low, high in (
            ("Sony", "about two in three Sony lists", 0.60, 0.73),
            ("Philips", "about one in five Philips lists", 0.14, 0.26),
        ):
            with self.subTest(brand=brand):
                own = [name for name in folders if named.get(name) == brand]
                self.assertGreaterEqual(len(own), 20, "the brand reader has to find the folders")
                disabled = sum(1 for name in own if SAMBA in folders[name])
                self.assertIn(words, privacy.CATALOGUE[SAMBA][1])
                self.assertTrue(low <= disabled / len(own) <= high,
                                f"{disabled} of {len(own)} {brand} lists disable it")


class BrandReaderTest(unittest.TestCase):
    """brands() decides which folders a note counting "TCL lists" counts, so it is read too."""

    def tree(self, **folders):
        base = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, base, True)
        for name, body in folders.items():
            (base / name).mkdir()
            if body is not None:
                (base / name / "tv.json").write_text(body, encoding="utf-8")
        return base

    def test_it_reads_the_brand_a_folder_ships(self):
        base = self.tree(**{
            "tcl-43c645": '{"brand": "TCL"}',
            "semp-tcl-50p8m": '{"brand": "TCL", "model": "50P8M"}',
            "sony-kd-55x8509c": '{"brand": "Sony", "model": "KD-55X8509C"}',
        })
        known = brands(base)
        self.assertEqual(known["tcl-43c645"], "TCL")
        # The brand decides a TCL set, not the folder's name: this one does not start with tcl-.
        self.assertEqual(known["semp-tcl-50p8m"], "TCL")
        self.assertEqual(known["sony-kd-55x8509c"], "Sony")

    def test_a_folder_without_a_tv_json_is_not_counted(self):
        base = self.tree(**{"bare": None, "tcl-43c645": '{"brand": "TCL"}'})
        self.assertNotIn("bare", brands(base))
        self.assertEqual(list(brands(base)), ["tcl-43c645"])


if __name__ == "__main__":
    unittest.main()
