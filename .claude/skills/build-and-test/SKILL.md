---
name: build-and-test
description: Build the launcher or the prayer app and run the Gradle or Python tests on Windows, with the list of tests already known to fail. Use when building an APK, running any test, or judging whether a test failure is new.
---

# Build and test (Windows, PowerShell)

```powershell
$env:JAVA_HOME = '<JDK 17>'; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# In launcher\ or companion\ (two separate Gradle projects)
.\gradlew.bat assembleRelease testReleaseUnitTest lintRelease
.\gradlew.bat testReleaseUnitTest --tests '*VersesTest'       # one class; companion: '*EgyptTest'

# From the repo root: one Python test file
tools\venv\Scripts\python.exe -m unittest discover -s tests -p test_addons.py
```

## Known failures

- On Windows, eight Python test files fail in untouched upstream too: `flamechart`, `gen_tables_font_redraw`,
  `gen_tables_inputs`, `manage_set`, `manage_tv_status`, `privacy_write_name`, `race_calendar_refusals`, `trace`.
- This fork's choices fail four more: `app_library_contract`, `theme_key_defaults`, `translation_recipe_files`, and
  `launcher_no_network` (the launcher asks for the companion's READ permission; it still has no `INTERNET`).
- `test_ps1_invocations` takes many minutes; run its tests one by one in parallel.
