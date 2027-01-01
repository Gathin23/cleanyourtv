"""The install scripts log timestamped phases, a first-build notice and Gradle's own output (#4860).

On a first run launcher/build-and-install.sh and launcher/build-and-install.ps1 could sit silent for
45+ minutes: Gradle ran with -q, hiding its output, and nothing was printed before the build. Both
scripts now print a [HH:MM:SS] phase line before each step, warn when the Gradle wrapper distribution
is not cached yet, and keep Gradle's task output (still --console=plain, without -q).

The runtime behaviour of build-and-install.sh is pinned in test_launcher_handover; this file holds the
static checks that cover both scripts, including the PowerShell twin the host cannot run.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
SH = ROOT / "launcher" / "build-and-install.sh"
PS1 = ROOT / "launcher" / "build-and-install.ps1"
WRAPPER = ROOT / "launcher" / "gradle" / "wrapper" / "gradle-wrapper.properties"


def code(path):
    return "\n".join(line for line in path.read_text(encoding="utf-8").splitlines()
                     if not line.lstrip().startswith("#"))


SH_CODE = code(SH)
PS1_CODE = code(PS1)

# The phase lines, in the order the script runs them.
PHASES = [
    "Checking the TV",
    "Building the launcher APK",
    "Checking which launcher owns Home",
    "Pushing the APK to the TV",
    "Installing the APK",
    "Starting the launcher",
    "Disabling the stock launcher",
    "Setting Home",
    "Checking Home",
    "Finishing the install",
]


class PhaseLogTest(unittest.TestCase):
    def test_both_scripts_define_a_timestamped_say_helper(self):
        self.assertRegex(SH_CODE, r"(?m)^say\(\) \{")
        self.assertIn("date +%H:%M:%S", SH_CODE)
        self.assertRegex(PS1_CODE, r"(?m)^function Say\(\[string\]\$Message\) \{")
        self.assertIn("{0:HH:mm:ss}", PS1_CODE)

    def test_the_phase_lines_run_in_step_order(self):
        for name, code_text in (("build-and-install.sh", SH_CODE), ("build-and-install.ps1", PS1_CODE)):
            with self.subTest(script=name):
                positions = [code_text.index(phase) for phase in PHASES]
                self.assertEqual(positions, sorted(positions),
                                 f"the phase lines in {name} are not in step order")
        self.assertIn('say "Checking the TV"', SH_CODE)
        self.assertIn("Say 'Checking the TV'", PS1_CODE)

    def test_gradle_prints_its_own_output(self):
        self.assertIn("./gradlew assembleRelease --console=plain", SH_CODE)
        self.assertIn(r".\gradlew.bat assembleRelease --console=plain", PS1_CODE)
        self.assertIn('-PlauncherApplicationId="$APP_ID"', SH_CODE)
        self.assertIn('"-PlauncherApplicationId=$appId"', PS1_CODE)
        for name, code_text in (("build-and-install.sh", SH_CODE), ("build-and-install.ps1", PS1_CODE)):
            with self.subTest(script=name):
                self.assertNotIn("-q --console=plain", code_text)
                self.assertNotIn("assembleRelease -q", code_text)

    def test_the_first_build_notice_reads_the_wrapper_distribution(self):
        self.assertIn("gradle-wrapper.properties", SH_CODE)
        self.assertIn("wrapper/dists/$GRADLE_DIST", SH_CODE)
        self.assertIn("First build: downloading Gradle", SH_CODE)
        self.assertIn(r"gradle\wrapper\gradle-wrapper.properties", PS1_CODE)
        self.assertIn(r"wrapper\dists\' + $gradleDist", PS1_CODE)
        self.assertIn("First build: downloading Gradle", PS1_CODE)
        # The version in the notice is read from the wrapper file, not a second copy in the scripts.
        self.assertIn("gradle-8.9-bin.zip", WRAPPER.read_text(encoding="utf-8"))
        for name, code_text in (("build-and-install.sh", SH_CODE), ("build-and-install.ps1", PS1_CODE)):
            with self.subTest(script=name):
                self.assertNotIn("gradle-8.9", code_text)

    def test_the_added_powershell_lines_stay_windows_powershell_5_1_safe(self):
        # No PowerShell 7-only operators (??, ternary) in the helper, the notice or the total line.
        for line in PS1_CODE.splitlines():
            if any(key in line for key in ("Say ", "function Say", "$span", "Done in", "gradleDist")):
                self.assertNotIn("??", line)
                self.assertNotRegex(line, r"\? .+ : ")


if __name__ == "__main__":
    unittest.main()
