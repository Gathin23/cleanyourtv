# METZ 40MTC6120Z (METZ 2K TV)

- **Model:** METZ 40MTC6120Z, 40" 1280x720 (`ro.product.model` reads `METZ 2K TV`, product `Metz_EU`)
- **Board:** Skyworth `shinagawa`, MediaTek, about 900 MB RAM. It's the same board as
  [VISIO 32"](../visio-32/README.md), on a newer build.
- **OS:** Android TV 11 (SDK 30), firmware `RTO9.250817.002`
- **ADB:** turning on USB debugging alone opens network ADB on port 5555. There is no Wireless debugging
  menu, so switch USB debugging off again when you are done.
- **Tested:** 2026-11-07, with the reference launcher as Home and a reboot after the last change. None of
  the 18 packages the owner disabled came back after the reboot (`debloat.txt` leaves four of them commented out).
- **Other firmware:** reports of the METZ 2K TV filed through the Clean Your TV phone app show the same
  Android 11 build, and also an older Android 9 build (`PTM6.200722.178`, a `userdebug` image with the
  Leanback launcher). This list was not tried on the Android 9 build: run `pm list packages` there and
  comment out what that build doesn't have before applying it.

## Notes

- **Home:** the reference launcher installs and takes Home with `launcher/build-and-install.sh`, which
  disables `com.google.android.tvlauncher`. Only that launcher and `com.android.tv.settings` claim HOME
  (`cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME`).
  `setupwraith` doesn't claim it on this build, but it owned the Wi-Fi network saved at first setup, so leave
  it enabled. The takeover works with it on: `dumpsys activity activities | grep mFocusedApp` showed
  `com.gathin.tvhome` after Home presses and after a reboot.
- **Power-on:** the firmware always opens Live TV (`com.mediatek.wwtv.tvcenter`) after a cold boot.
  `TvSettingsPlus` has a "Power on behavior" entry, but its slice URI (`power_boot_resume_slice_uri`) is
  empty on this build, so there is no firmware setting to change. A short press on the remote's power button
  only puts the set to sleep (`SHORT_PRESS_POWER_GO_TO_SLEEP`), and waking it brings back whatever was on
  screen, launcher included. A long press opens the power menu with a real power-off.
- **Remote buttons:** Input opens `tvcenter`'s own input panel, and Netflix opens Netflix, both without the
  launcher's helpers. The YouTube button sends `KEYCODE_TV_INPUT_COMPOSITE_1` (247), scancode 506.
  `com.mediatek.tv.service`'s HotKeyDispatcher catches it and starts `com.google.android.youtube.tv` by
  package name, so with YouTube disabled the button does nothing. `scan:506:<package>` in `app_keys`
  (`launcher/app/src/main/res/values/config.xml`) with `HOME_KEY_SERVICE=1` remapped it to another app,
  confirmed with the real remote.
- **Key helpers cost volume repeat:** with `HomeKeyService` bound, a held Volume Up moved one step per press.
  `consume_volume_keys` didn't bring the ramp back, the same result as the TCL G08 in
  `docs/devices/tcl-55p71b-g09-key-repeat.md`. So `power_on_home` and the YouTube remap come at the price of
  the volume ramp. The owner kept the helpers off.
- **Screenshots:** `tools/tv.py --screenshot` worked on this firmware. Live TV and HDMI come back empty, as
  usual.
- **MetzFirewall (`com.heyzqt.wifimonitor`, kept):** a disassembly of `/system/app/MetzFirewall` shows a
  GDPR consent gate.
  - At boot it only acts on the first launch or if the notice was declined (`settings global
    privacy_status` = 0).
  - It checks the internet with one ICMP ping each to public NIST and University of Erlangen time servers,
    then shows Metz's "Data Privacy Information" dialog.
  - Accept calls `INetworkManagementService.setFirewallEnabled(false)`. Decline calls
    `setFirewallEnabled(true)`, which cuts the network.
  - No HTTP, no upload, no identifiers. With the notice accepted it doesn't run.
- **Factory:** `com.coocaa.factory` ships on this set. Leave it alone and never open it.
- **Memory:** available memory went from about 289 MB to 365 MB after the list and the launcher swap. The
  stock launcher used about 108 MB and the Assistant (`katniss`) about 74 MB.
