# Xiaomi TV Box S (2nd Gen, `MiTV-AFKR0` / `jaws`) — Android 14 notes

Troubleshooting and non-root testing notes collected on **Xiaomi TV Box S (2nd Gen)** (`MiTV-AFKR0` / `jaws`, 2 GB RAM) running Android 14 (build `UKG3.250107.001.V816.0.1.0.UZFAABX`).

These notes cover launcher handover, accessibility service ordering, and non-root shell testing limits. For the package list, see [`examples/xiaomi-mi-box-s-2nd-gen/`](../../examples/xiaomi-mi-box-s-2nd-gen/).

## 1. Keeping `launcherx` enabled for notification access

On Android 14, disabling `com.google.android.apps.tv.launcherx` removes its bound `NotificationListenerService` (`TvNotificationListenerService`), which can trigger the system's missing notification-access dialog on return to Home or wake.

If you want to keep notification access live while still using CleanYourTV as your daily Home screen, leave the stock launcher enabled and install with both key services:

```powershell
launcher\build-and-install.ps1 -TvHost <tv-ip> -StockLauncher none -HomeKeyService -InputKeyService
```

Then set `stock_home_redirect` in your launcher config to `"com.google.android.apps.tv.launcherx"` so `HomeKeyService` redirects stock Home launches back to CleanYourTV.

## 2. Re-check `enabled_accessibility_services` order after reinstalling

Reinstalling `com.gathin.tvhome` over running accessibility services can flip the order of entries in `settings get secure enabled_accessibility_services` (observed flipping from `HomeKeyService:InputKeyService` to `InputKeyService:HomeKeyService`).

After any reinstall or upgrade, verify both services are enabled, bound with `capabilities=8`, and in the expected order:

```sh
settings get secure enabled_accessibility_services
settings get secure accessibility_enabled
dumpsys accessibility
```

Expected:

- `enabled_accessibility_services` = `com.gathin.tvhome/.HomeKeyService:com.gathin.tvhome/.InputKeyService`
- `accessibility_enabled` = `1`
- Both services listed under `Bound services:` with `Crashed services:{}`

## 3. Non-root Android 14 testing limits

- **`cmd dreams start-dreaming` requires root.** Calling `adb shell cmd dreams start-dreaming` as shell (`uid 2000`) fails with `SecurityException: Must be root to call Dream shell commands`. To test live screensaver playback and wake-to-HOME behavior with Aerial Views without root, launch Aerial Views' own preview activity (`Test screensaver settings` / `.ui.screensaver.TestActivity`) from its main screen.
- **Stock launcher `DispatchActivity` is not exported to shell.** On Android 14, `com.google.android.apps.tv.launcherx/.coreservices.bootmode.DispatchActivity` cannot be started directly via `adb shell am start` from `uid 2000`. Verify wake-redirect behavior via live wake/HOME transitions and `logcat` instead.
