# Chromecast HD (Google TV): CleanYourTV as Home

Notes from setting a Chromecast HD dongle (Android TV 14 / SDK 34) to use
`com.gathin.tvhome` as Home instead of the stock Google TV launcher. This is a
record of one unit, not a list to apply blindly to every Chromecast HD. The
tested package list for this model (`boreal`, Chromecast with Google TV HD) is
[`examples/google-chromecast-gtv-hd/`](../../examples/google-chromecast-gtv-hd/debloat.txt), whose
header records the setupwraith behaviour in more detail.

## Identify the device

| Field | What to check |
|---|---|
| Model | `Chromecast HD` (Google TV / Chromecast with Google TV dongle) |
| Android | TV 14, SDK 34 |
| Home package (stock) | `com.google.android.apps.tv.launcherx` |
| Setup package | `com.google.android.tungsten.setupwraith` |

Confirm on the unit before disabling anything:

```sh
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py \
  'cmd package resolve-activity -c android.intent.category.HOME'
```

## Make CleanYourTV Home

Before `com.google.android.tungsten.setupwraith` is disabled, check that it does not own the saved
Wi-Fi network: Android deletes an app's saved networks when the app is disabled, and this dongle has
no Ethernet, so that takes Wi-Fi and ADB with it. `$ADB` below is `adb -s <tv ip>:<adb port>`:

```sh
ADB="adb -s <tv ip>:<adb port>"
$ADB shell dumpsys wifi | grep -o 'cname=[^ ]*'
```

If that names `com.google.android.tungsten.setupwraith`, the network was saved during the first-run
wizard: forget it in Settings > Network & Internet and join it again (it then reads
`android.uid.system:1000`). `tools/disable.sh` skips setupwraith while it still owns the network and
says so; `FORCE_SETUPWRAITH=1` overrides that and drops the network.

Then apply the tested list and run the install script. `tools/disable.sh` disables setupwraith, which
answers HOME ahead of launcherx, and `launcher/build-and-install.sh` disables
`com.google.android.apps.tv.launcherx` itself after installing the launcher, re-enabling it if Home
does not end up on the new one:

```sh
TV_HOST=<tv ip> tools/disable.sh examples/google-chromecast-gtv-hd/debloat.txt
TV_HOST=<tv ip> TV_PORT=<adb port> TV_ADB_BINARY=<path to adb> \
  ./launcher/build-and-install.sh
```

Disabling `com.google.android.tungsten.setupwraith` can break casting on
Chromecast / Google TV devices (the Cast receiver depends on setupwraith). If
you need casting, keep setupwraith enabled and use another way to keep
CleanYourTV as Home.

Verify the physical Home button resolves to `com.gathin.tvhome/.MainActivity`:

```sh
$ADB shell input keyevent 3
$ADB shell cmd package resolve-activity -c android.intent.category.HOME
```

If another launcher is the one that answers HOME, the install script stops and names it: pass it as
`STOCK_LAUNCHER=<package>` and the script disables that package after the handover.

## Verification checklist

```sh
# Home resolves to CleanYourTV
$ADB shell cmd package resolve-activity -c android.intent.category.HOME

# Stock launchers are in the disabled list
$ADB shell pm list packages -d | grep -E "launcherx|setupwraith"
```

## Rollback

Re-enable stock launchers if you want to go back:

```sh
$ADB shell pm enable com.google.android.apps.tv.launcherx
$ADB shell pm enable com.google.android.tvlauncher
$ADB shell pm enable com.google.android.tungsten.setupwraith
```

Debugging considerations: if you turned on wireless debugging, turn it off and
revoke authorizations when finished, then reboot. The launcher keeps working
after ADB debugging is disabled.
