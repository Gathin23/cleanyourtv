# Alwtniet HY350MAX projector

Tested on one HY350MAX running Android 14 (SDK 34), build `Projector_20260821.111618`.
The owner confirmed that the four-app CleanYourTV dock appeared automatically after a reboot,
before anyone pressed Home. This required a [custom Direct Boot build](https://github.com/9Droid/cleanyourtv/commit/96565756b974dc9fd1d7fcdf80c62bd40a9bc01b).

**Keep `com.htc.magcubicos` enabled.** The blue stock Home and the manufacturer's settings live
in the same package. Keeping it preserves access to manual keystone, zoom and projection controls.
The Settings button in this build opens `com.htc.magcubicos/.activity.settings.MainSettingActivity`.

## Find Wireless debugging

1. Check **Settings → System information → About devices** for the model and UI version.
   The vendor menu under **Other settings → Developer mode** shows **USB debug** and **ADB debug**.
   The pairing screen is in Android's own Developer options.
2. On this unit the **Quick Access Developer Options** shortcut
   (`com.invicttusx.developeroptions_v1_sca_ut_gtv`) opened
   `com.android.tv.settings/.system.development.DevelopmentActivity`. Open **Wireless debugging**
   there and select **Pair device with pairing code**.
3. Follow the [paired Google ADB instructions](../../tools/native-adb.md). Enter the code when
   `adb pair` prompts. Use the connection port on the main Wireless debugging page for
   `adb connect`. This unit advertised encrypted ADB on 5555. Check the displayed port each time.
4. Follow the [backup procedure](../../PROMPT.md) before changing Home. Record the original
   Home component and check that the projector accepts APKs. No package disables are required
   for the startup fix.

## Why Home worked only after pressing the button

The ordinary build became the default and the physical Home key opened it. The boot log showed
MagcubicOS starting about four seconds before Android finished unlocking user storage. At that
point the only eligible Home activities were MagcubicOS and Android's fallback. The firmware
also cleared the accessibility service list shortly after `HomeKeyService` bound.

The build below makes the Home activity available during Direct Boot. It shows the black
window background until Android unlocks user storage, then recreates Home to load the locale,
preferences and app grid. Both accessibility helpers were off for the successful reboot.

## Build and verify

The following commands use PowerShell, Git, JDK 17, Android SDK 34, Google platform-tools and
the [repository setup instructions](../../README.md). Use a separate checkout for this build.
The Gradle property belongs to the linked source revision. Keep the same signing key for updates.

```powershell
git clone --branch hy350max-direct-boot --single-branch https://github.com/9Droid/cleanyourtv.git hy350max
Set-Location hy350max
git switch --detach 96565756b974dc9fd1d7fcdf80c62bd40a9bc01b
python -m venv tools/venv
tools/venv/Scripts/python.exe -m pip install -r tools/requirements.txt
$env:TV_ADB_BINARY = (Get-Command adb.exe).Source
$env:TV_HOST = '<tv ip>:<connection-port>'
& $env:TV_ADB_BINARY connect $env:TV_HOST
$env:ORG_GRADLE_PROJECT_directBootHome = 'true'
.\launcher\build-and-install.ps1 -TvHost $env:TV_HOST -StockLauncher none
```

Check the Home resolver with the Direct Boot aware flag (`524288`), then check the ordinary
resolver. Both returned `com.gathin.tvhome/.MainActivity` on the tested build.

```powershell
& $env:TV_ADB_BINARY -s $env:TV_HOST shell cmd package resolve-activity --brief --query-flags 524288 -a android.intent.action.MAIN -c android.intent.category.HOME
& $env:TV_ADB_BINARY -s $env:TV_HOST shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
tools/venv/Scripts/python.exe -I tools/tv.py --screenshot shots/home.png HOME
& $env:TV_ADB_BINARY -s $env:TV_HOST shell dumpsys activity activities | Select-String mFocusedApp
```

Check the dock, physical Home key and projector settings. Reboot and let the projector settle
without pressing Home. Wireless debugging closed on this unit during reboot, so the owner
confirmed the startup screen directly. If the blue Home returns, check the firmware and both
resolver results before changing anything else.

## Inputs and optional cleanup

The Inputs button opens `com.softwinner.awsource/.MainActivity`. Its picker showed three HDMI
entries and two CVBS entries. HDMI 2 opened `com.softwinner.awlivetv/.MainActivity` on this unit.
The screenshot was empty and external video and audio were unverified. Keep the input packages.

In a separate cleanup, the owner disabled the memory cleaner (`com.htc.clearmemory`), TCL Browser
(`com.tcl.browser`), Office (`com.mobisystems.office`), DLNA (`com.mphotool.dlna`) and two
updaters (`com.hy.hyotaupdate` and `com.softwinner.update`). All six stayed disabled after reboot.
This was a short test on one unit. Keep the updaters enabled for firmware updates and retain
DLNA if you use it. AirPlay, Miracast, voice search, the vendor store, Chrome and streaming apps
stayed enabled.

## Restore Home and close access

To switch back on this firmware, reconnect and run the following commands. Use the
[restore instructions](../restore.md) for any separate package list you applied.

```powershell
& $env:TV_ADB_BINARY -s $env:TV_HOST shell cmd package set-home-activity --user 0 com.htc.magcubicos/.activity.MainActivity
& $env:TV_ADB_BINARY -s $env:TV_HOST shell input keyevent HOME
```

After setup or recovery, note the connection port with `adb mdns services`, forget the paired
computer, turn off Wireless debugging, revoke USB debugging authorizations and turn off both
vendor debug switches. Run `tools/venv/Scripts/python.exe -I tools/adb-closed.py <tv ip> <port>`
before rebooting. After reboot, confirm Wireless debugging is still off and run
`tools/venv/Scripts/python.exe -I tools/adb-closed.py <tv ip>` to check 5555. Only a connection
refusal confirms closure.
