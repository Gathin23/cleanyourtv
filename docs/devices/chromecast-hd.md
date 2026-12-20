# Chromecast HD (Google TV): CleanYourTV as Home with the urban-daily theme

Notes from setting a Chromecast HD dongle (Android TV 14 / SDK 34) to use
`com.gathin.tvhome` as Home instead of the stock Google TV launcher, with the
custom `urban-daily` theme pushed from this repo. This is a record of one unit,
not a list to apply blindly to every Chromecast HD.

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
$ADB shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
$ADB shell pm disable-user --user 0 com.google.android.tvlauncher || true
$ADB shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
$ADB shell cmd role add-role-holder --user 0 android.app.role.HOME com.gathin.tvhome
```

Verify the physical Home button resolves to `com.gathin.tvhome/.MainActivity`:

```sh
$ADB shell input keyevent 3
$ADB shell cmd package resolve-activity -c android.intent.category.HOME
```

If another third-party launcher is present and you want it gone, list it and
uninstall for user 0:

```sh
$ADB shell pm list packages | grep -i launcher
$ADB shell pm uninstall --user 0 <other-launcher-package>
```

Then re-check the Home button resolves to `com.gathin.tvhome/.MainActivity`.

## Apply the urban-daily theme

```sh
TV_HOST=<tv ip> TV_PORT=<adb port> TV_ADB_BINARY=<path to adb> \
  ./tools/theme.sh themes/urban-daily
```

The theme folder holds `config.json` plus four urban wallpapers in
`wallpapers/`. Reset anytime with `./tools/theme.sh --reset`.

Theme notes:
- `dock_apps` is empty in the committed theme: add the package IDs you want on
  the dock, then re-push the theme.
- Wallpaper rotation is configured in **minutes** (`wallpaper_rotation_minutes`),
  not seconds - the launcher config does not support a 5-second interval.
- Wi-Fi shows the connected network name (SSID) instead of "Wi‑Fi": this needs
  the app's `ACCESS_FINE_LOCATION` grant **and** device location turned on:

  ```sh
  $ADB shell pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION
  $ADB shell settings put secure location_mode 3
  $ADB shell cmd location set-location-enabled true
  $ADB shell am force-stop com.gathin.tvhome
  ```

  Without location enabled, Android redacts the SSID to the app and the button
  falls back to "Wi‑Fi".

- `wifi_status_color: false` keeps the Wi-Fi icon white; this drops the
  online/validated/offline color indicators the launcher otherwise paints.

## AdGuard private DNS

```sh
$ADB shell settings put global private_dns_mode hostname
$ADB shell settings put global private_dns_specifier dns.adguard-dns.com
```

## Install an app from a local APK

```sh
$ADB install -r <path to apk>
```

If install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE ... signatures do not
match`, uninstall the existing package first (this can clear app data), then
install again:

```sh
$ADB uninstall <package> || true
$ADB install -r <path to apk>
```

The package ID can change between versions of the same app - if you reference it
in `dock_apps`, use the package ID of the installed version and re-push the
theme.

## Verification checklist

```sh
# Home resolves to CleanYourTV
$ADB shell cmd package resolve-activity -c android.intent.category.HOME

# Stock launchers disabled
$ADB shell pm list packages | grep -E "gathin|launcherx|setupwraith"

# Private DNS
$ADB shell settings get global private_dns_mode
$ADB shell settings get global private_dns_specifier

# Wi-Fi SSID readable by the launcher
$ADB shell dumpsys package com.gathin.tvhome | grep ACCESS_FINE_LOCATION
$ADB shell cmd location is-location-enabled
```

## Rollback

Re-enable stock launchers if you want to go back:

```sh
$ADB shell pm enable com.google.android.apps.tv.launcherx
$ADB shell pm enable com.google.android.tvlauncher
$ADB shell pm enable com.google.android.tungsten.setupwraith
```

Remove the theme overlay:

```sh
TV_HOST=<tv ip> TV_PORT=<adb port> TV_ADB_BINARY=<path to adb> \
  ./tools/theme.sh --reset
```

Debugging considerations: if you turned on wireless debugging, turn it off and
revoke authorizations when finished, then reboot. The launcher keeps working
after ADB debugging is disabled.
