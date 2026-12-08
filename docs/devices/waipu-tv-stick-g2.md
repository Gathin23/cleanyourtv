# waipu.tv Stick G2 (SEID00DWP, Amlogic S905X5M, Android 14)

Device notes based on initial testing on 2026-12-05 and reboot verification on 2026-12-06 with the stock waipu app enabled. These are observed results, not a recommended debloat list.

## Device identification

| Field | Value |
|---|---|
| Retail name | waipu.tv Stick G2 |
| Manufacturer | SEI |
| Device/product | `SEID00DWP` |
| SoC | Amlogic `AMLS905X5M` |
| Android | 14 (SDK 34) |
| Build | `UKG3.250518.001/2597` |
| Fingerprint | `waiputv/SEID00DWP/SEID00DWP:14/UKG3.250518.001/2597:user/release-keys` |
| Security patch | 2026-06-05 |
| ABI | `armeabi-v7a`, `armeabi` (32-bit only) |
| Display density | 320 dpi |

## Package-manager restrictions

The firmware refuses the usual package-disable command:

```sh
pm disable-user --user 0 <package>
```

It returns:

`Warning! This command is illegal!`

`pm uninstall --user 0 <package>` is also refused for preinstalled packages classified by the firmware as core applications. An uninstall attempt for another package also returned `DELETE_FAILED_INTERNAL_ERROR`.

As a result, the normal `tools/disable.sh` workflow, which uses `pm disable-user`, cannot be used to disable packages on this firmware in the usual way.

### Manual package suspension

The following commands worked during testing:

```sh
pm suspend --user 0 <package>
cmd appops set <package> RUN_ANY_IN_BACKGROUND ignore
cmd appops write-settings
```

The package manager returned `new suspended state: true` and the AppOps changes were accepted.

To verify the state, inspect the `User 0` section of:

```sh
dumpsys package <package>
```

Suspended packages showed `suspended=true`. On this firmware, `pm list packages -d` remained empty even for suspended packages and is therefore not a reliable verification method.

To reverse a manual suspension:

```sh
pm unsuspend --user 0 <package>
cmd appops set <package> RUN_ANY_IN_BACKGROUND allow
cmd appops write-settings
```

These are manual package-manager changes, separate from CleanYourTV's normal disable/restore workflow. Keep track of packages suspended manually and reverse them explicitly when needed. Do not assume the standard restore workflow reverses manual suspensions.

No package list is proposed here. Package choices depend on which device features the owner uses. In particular, keep the stock waipu app installed and enabled if waipu Live TV is required.

## CleanYourTV launcher and Home

CleanYourTV 3.6 was installed while leaving the stock Home package installed and enabled. The installation command used was:

```sh
TV_ADB_BINARY="$(command -v adb)" \
TV_HOST=<wireless-debugging TLS endpoint> \
STOCK_LAUNCHER=none \
HOME_KEY_SERVICE=1 \
launcher/build-and-install.sh
```

The installation completed successfully. The resolved Home activity was:

`com.gathin.tvhome/.MainActivity`

`HomeKeyService` was enabled and appeared as a bound accessibility service.

A reboot with the stock waipu app (`de.exaring.waipu`) enabled confirmed that CleanYourTV remained the active Home launcher. The CleanYourTV home screen stayed displayed. The Live TV entry under Sources opened the waipu app, and pressing the Home key returned to CleanYourTV.

Owners who want waipu Live TV should keep `de.exaring.waipu` installed and enabled. The theme can retain the Live TV integration:

```json
{
  "live_tv_package": "de.exaring.waipu",
  "power_on_home": true
}
```

This confirms that the active waipu boot receiver and CleanYourTV HomeKeyService work together on this exact model in the tested configuration.

## Vendor and hardware services

The following vendor and hardware-related packages were present and left untouched during testing:

- `com.nes.coreservice`
- `com.nes.tvglobalkeyhandler`
- `com.nes.blerc`
- `com.nes.remoteota.waipu`
- `com.nes.skywayclient`
- `com.nes.leanbacklauncher.partnercustomizer`
- `com.standard.irtvcontrol`
- `com.sei.hdmi.services`
- `com.droidlogic.updater`
- `com.dolby.android.audio.service`

`com.utsmta.app` was also left untouched as a factory-test component.

`com.nes.coreservice` was present during the reboot check; the installed CleanYourTV launcher remained available afterwards.

## Wireless debugging

The device uses Android 14 Wireless debugging with a paired TLS ADB connection.

When invoking repository tools that use ADB, provide the local ADB binary explicitly:

```sh
TV_ADB_BINARY="$(command -v adb)"
```

Set `TV_HOST` to the current Wireless debugging TLS endpoint. The address and port are session-specific and should not be copied into device documentation.
