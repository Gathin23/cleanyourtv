# Capacity Stats

Optional standalone Android TV module card, maintained by [lionlev21](https://github.com/lionlev21).
Build with JDK 17 and Android SDK 34: `./gradlew testReleaseUnitTest lintRelease assembleRelease`.
The small gradlew scripts reuse the repository’s pinned Gradle wrapper with this folder as the project;
no wrapper JAR is copied into the add-on and no launcher source is included. Keep this folder inside
the repository when building. Install the APK you build with ADB or your preferred installer.
No binaries or prebuilt APKs are committed.

The launcher discovers the static module card and asks whether to show it. Opening the card shows
live readings in this app. Module spec 1 has static captions: it cannot show live counters on Home.
No launcher changes are required. English, Hebrew, Italian and Spanish UI.
Reads refresh every ten seconds only while this screen is resumed; monitoring ends on exit.

## Monitor

A terminal-style dashboard shows processor identity reported by the firmware, available app ABIs and
core count, RAM/storage bars, and Android processes sorted by their last proportional-set-size (PSS)
sample. The AGE column is the age of Android's measurement, which may be minutes old even when the
dashboard was just refreshed. PSS is not RSS or a count of all RAM, and native processes outside
ActivityManager are not included. Up/Down scrolls the process list; Back leaves the monitor.
Processes with no positive PSS sample yet, particularly just after boot, appear with a dash for
PSS, percentage and age, after the measured rows. They are not presented as zero RAM usage.

CPU hardware identity is separate from utilization: on the TCL tested here Android blocks the
global CPU counters for ordinary apps, so the monitor does not display a fabricated percentage.

## Close background apps

**Close background apps** takes a fresh diagnostic snapshot and lists enabled TV apps with a
resident process, including Home and preinstalled apps such as YouTube. Cached processes count as
resident; this does not mean an app is playing or visible. Apps with no process, disabled apps and
force-stopped apps are omitted. The process table also includes active services without a TV icon.
On Android 8–13, select eligible apps, review
the names, then confirm to request `ActivityManager.killBackgroundProcesses` for those packages.
Nothing is selected by default. Android decides which background processes can be killed and may
restart them; the API does not report success per app. The result shows request/denial counts and
available RAM snapshots before/after, not a claim of memory saved. A permission-error count of zero
does not prove closure: firmware can reject the request silently. **App settings** is available
from the review and result dialogs: choose a selected app to open its Android details page, then
use **Force stop** with the remote. This is a manual Settings action, never a privileged force-stop
performed by Capacity Stats. Old PSS samples may remain in
the monitor until Android collects new ones.

**Exceptions** lists the currently resident TV apps and stores checked apps locally. Existing
exceptions remain saved when their app exits. Excepted apps stay visible with an exception label
but cannot be selected for closure. This does not prevent Android from reclaiming their memory.
Home, the monitor itself, Android/TCL/launcher/Cast infrastructure and Tatami stay visible with a
protected label and cannot be selected. Preinstalled streaming apps such as YouTube can use the
manual Settings route; direct requests remain restricted to non-system apps. A fresh snapshot is
also checked before requesting closure or opening app details. Cleanup is blocked while audio playback is detected; that check cannot identify
every silent playback session. There is no automatic cleaner, force-stop, data deletion or disk
cache clearing in the standard cleanup flow. Android 14+ routes selection directly to app settings because the public API cannot
close other apps. Some older firmwares backport the same restriction: the TCL 65QM751G tested here
logs `Invalid packageName` and keeps the target PID alive, despite reporting Android 12. Use the
manual Settings route on that firmware; direct requests are not effective there.

From either action button, Down enters the first process row. Up from the first row returns to
the actions, and Down from the last reaches Back. Up from Back re-enters at the first row.
Refreshing the table preserves the focused PID when possible.
Buttons and process rows use a bright green focus with dark text; dialog lists use a green outline
which disappears when focus moves to a dialog button. Checked exceptions are independent of focus.

## Permissions

The optional **Stop assistant** is off by default. Enable it here and in Android Accessibility
to allow it to read and click TV Settings controls. The service requires the system-only
`BIND_ACCESSIBILITY_SERVICE` binding permission. It only looks at the active window during a
request. It recognises a specific English TV Settings layout. Unexpected screens or timeouts
cancel the request. Disable it in Accessibility to revoke access.

Choose **Force stop** or hold OK on **Close background apps**. Select one eligible app or,
with assistance enabled, review the list and confirm **Stop all**. Unsaved work may be lost.
A matching, same-signed Home build also provides shortcuts when holding OK on an app.
Manual mode leaves confirmation to Settings. Protected, system and excepted apps are excluded
from the assisted path. No network, telemetry or ads. The monitor reads local
/proc/meminfo and the data filesystem's capacity. Available/total and used/total RAM are labeled
separately; “used” is total minus available, not process RSS. On old kernels, available is estimated
as MemFree + Buffers + Cached, bounded by MemTotal. Missing/invalid values are omitted.

| Permission | Why |
|---|---|
| `DUMP` | Read ActivityManager diagnostic process/PSS samples. |
| `PACKAGE_USAGE_STATS` | Android also requires usage-statistics access for that diagnostic dump. |
| `KILL_BACKGROUND_PROCESSES` | Manual requests to close selected background apps on Android 8–13; a normal install-time permission. |

RAM and storage totals work without these grants; the process ranking needs both. Grant once from the
repository root while ADB is authorized, then close debugging again; root and a persistent ADB
connection are not needed. Firmware may restrict diagnostics even with these permissions.

```powershell
$env:TV_HOST = '<tv ip>'
.\tools\venv\Scripts\python.exe -I tools\tv.py 'pm grant com.lionlev.tv.capacity android.permission.DUMP'
.\tools\venv\Scripts\python.exe -I tools\tv.py 'pm grant com.lionlev.tv.capacity android.permission.PACKAGE_USAGE_STATS'
```

Undo the diagnostic access with `pm revoke com.lionlev.tv.capacity android.permission.DUMP`
and `pm revoke com.lionlev.tv.capacity android.permission.PACKAGE_USAGE_STATS` through the same tool.

## Validation

Tested on a **Sony KD-50X85J running Android TV 12**.

6 JVM tests, lintRelease and release build passed. On real hardware verified both RAM ratios, storage, Hebrew direction, module-card recognition and stopping the worker on Back.

The terminal-style monitor was also tested on a **TCL 65QM751G, Android 12**, firmware
`STT2.230203.001 release-keys`: processor identity, PSS ranking and sample age, diagnostic grants
persisting after reboot. 11 JVM tests and the release build pass; lint reports zero errors.

Version 1.2: 14 JVM tests, lintRelease (zero errors) and assembleRelease pass. On the same TCL,
verified Down entering row 1, exception persistence across reopening, exception filtering, and
opening the selected app details. A manual Settings force-stop of Weather removed its PID;
reopening Weather worked. The public API request was rejected by this firmware as noted above.

Version 1.3: 16 JVM tests, lintRelease (zero errors) and assembleRelease pass. On the TCL verified
button/process/list focus, row-1 entry, Home shown as protected, YouTube shown after opening and
omitted after a manual Settings force-stop. The picker uses a fresh running-process snapshot.
