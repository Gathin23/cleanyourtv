"""launcher/build-and-install.ps1 writes an sdk.dir that survives a non-ASCII Windows user name.

The default SDK folder is under %LOCALAPPDATA%, so under the user's name. `Out-File -Encoding ascii` turned every
non-ASCII letter into `?` (C:\\Users\\José became C:\\Users\\Jos?) and Gradle then looked for an SDK that is not
there. local.properties is a Java properties file, where \\uXXXX keeps the letter and the file stays ASCII.

The script runs as far as Gradle against stand-ins. It needs `pwsh`, or Windows PowerShell on Windows.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
import venv


ROOT = Path(__file__).resolve().parents[1]
SHELL = shutil.which("pwsh") or (shutil.which("powershell") if os.name == "nt" else None)


class LocalPropertiesTest(unittest.TestCase):
    def test_sdk_dir_keeps_non_ascii_letters(self):
        if not SHELL:
            self.skipTest("build-and-install.ps1 needs pwsh on PATH (or powershell on Windows)")
        with tempfile.TemporaryDirectory() as tmp:
            base = Path(tmp)
            launcher = base / "launcher"
            launcher.mkdir()
            shutil.copy2(ROOT / "launcher" / "build-and-install.ps1", launcher)
            (launcher / "app").mkdir()
            shutil.copy2(ROOT / "launcher" / "app" / "build.gradle", launcher / "app")
            tools = base / "tools"
            tools.mkdir()
            (tools / "tv.py").write_text("")   # the SDK level query before the build answers nothing
            if os.name == "nt":
                venv.create(tools / "venv")
            else:
                python = tools / "venv" / "Scripts" / "python.exe"
                python.parent.mkdir(parents=True)
                python.write_text("#!/bin/sh\n")
                python.chmod(0o755)
            java = base / "jdk" / "bin" / "java.exe"
            java.parent.mkdir(parents=True)
            java.write_text("")
            # The build fails on purpose: local.properties is written by then, and nothing is pushed.
            gradlew = launcher / "gradlew.bat"
            gradlew.write_text("@exit /b 1\n" if os.name == "nt" else "#!/bin/sh\nexit 1\n")
            gradlew.chmod(0o755)
            sdk = str(base / "José Пётр" / "Sdk")
            env = dict(os.environ, JAVA_HOME=str(base / "jdk"), ANDROID_HOME=sdk)
            env.pop("SKIP_BUILD", None)

            result = subprocess.run(
                [SHELL, "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
                 str(launcher / "build-and-install.ps1"), "-TvHost", "192.0.2.1"],
                env=env, capture_output=True, timeout=120)

            written = launcher / "local.properties"
            self.assertTrue(written.is_file(), result.stdout + result.stderr)
            # An ASCII file whose escapes Java reads back as the folder that was given.
            text = written.read_bytes().decode("ascii").strip()
            self.assertEqual(text.encode("ascii").decode("unicode_escape"), "sdk.dir=" + sdk)


if __name__ == "__main__":
    unittest.main()
