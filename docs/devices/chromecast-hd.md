# Chromecast HD (Google TV): CleanYourTV as Home

Notes from setting a Chromecast HD dongle (Android TV 14 / SDK 34) to use
`com.gathin.tvhome` as Home instead of the stock Google TV launcher. This is a
record of one unit, not a list to apply blindly to every Chromecast HD.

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

Build and install the launcher, then disable the stock launchers so the Home
button lands on CleanYourTV:

```sh
TV_HOST=<tv ip> TV_PORT=<adb port> TV_ADB_BINARY=<path to adb> \
  ./launcher/build-and-install.sh
```

```sh
ADB="adb -s <tv ip>:<adb port>"
$ADB shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
$ADB shell pm disable-user --user 0 com.google.android.tvlauncher || true
$ADB shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
$ADB shell cmd role add-role-holder --user 0 android.app.role.HOME com.gathin.tvhome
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

If another third-party launcher is present and you want it gone, disable it for
user 0 after checking which package it is:

```sh
$ADB shell pm list packages | grep -i launcher
$ADB shell pm disable-user --user 0 <other-launcher-package>
```

Then re-check the Home button resolves to `com.gathin.tvhome/.MainActivity`.

## Verification checklist

```sh
# Home resolves to CleanYourTV
$ADB shell cmd package resolve-activity -c android.intent.category.HOME

# Stock launchers disabled
$ADB shell pm list packages | grep -E "gathin|launcherx|setupwraith"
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
