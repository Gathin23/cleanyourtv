# Haier Smart TV S4 50" (Android TV 14)

A 50-inch Haier sold in Russia as the Smart TV S4. It reports itself as `Haier Android TV FF Pro`, product
`HaierATVT31FFM`, device `daan`, on a Haier/CVTE board with a MediaTek m7632, Android TV 14, firmware
`UKNV.260410.001`, about 1.8 GB of RAM. Older listings of the S4 say Android TV 11; this unit shipped with 14, so
check yours before applying the list. The closest set in this repo is the [Haier H75S5UG](../haier-h75s5ug/README.md),
which shares most of the Haier and CVTE packages on another board (`dupont`, `HaierATVT32DVB`).

The list disables 20 packages. It was applied from stock in small batches with a screenshot after each, the owner
pressed Home, Input/Source, volume and Back on the real remote after the Haier batches, after the Google batches
and after the launcher, and the set was rebooted after each of those three steps.

## What was different on this set

- **The factory manager turns Netflix and the Assistant back on at every boot.** `com.at.factory.factorymanager`
  comes to the front for under a second while the TV starts, and afterwards `com.netflix.ninja` and
  `com.google.android.katniss` are enabled again: `pm dump` names it as `lastDisabledCaller` for both. Factory
  mode is off (`customer_factory_mode= false` in `/vendor/tvcertificate/fdata.ini`, `ro.boot.vendor.factorymode`
  0), so this is the firmware's own boot step, and the two lines are commented out in the list. With the
  CleanYourTV launcher, `hidden_apps` keeps Netflix off Home instead.
- **hOn and Gaming Bar still run.** `com.haierubic.usmartdevice` and `com.haier.gamingbar` are persistent
  system-uid apps, and the firmware starts their processes at boot even while they are disabled (about 5 MB PSS
  each). Their activities and receivers stay off.
- **Remote buttons:** Home, Input/Source, volume, Back and the settings button kept working after every batch.
  The EVO, Kinopoisk and Gaming Bar buttons were not pressed on this set (its owner uses none of them); expect
  them to do nothing, since `com.haier.apps.evoSmart` holds the EVO key receiver, `com.haier.apps` holds
  `KinopoiskActivity` and `com.haier.gamingbar` the Gaming Bar.
  `ru.haier.evo` ships a Home-button accessibility service, but it was not enabled on this set, so the Home key
  did not depend on it.
- **On the stock home, the recommendation packages carry the top-bar icons.** When the batch of
  `com.google.android.tvrecommendations`, `com.mediatek.android.leanbacklauncher.partnercustomizer` and
  `com.google.android.partnersetup` was applied, the Inputs and Wi-Fi icons left the stock home's top bar,
  so that batch was undone while the stock home was in use; the three are commented out in the list. The sponsored
  RUTUBE row and Google Play's promotional channel were switched off in the stock home's own "Customize channels"
  instead.
- **The "Shop" tab is the stock launcher's own.** Disabling `com.google.android.videos` does not remove it; it
  goes only with `com.google.android.tvlauncher`.
- **ADB:** Developer options has USB debugging and Wireless debugging but no Network debugging switch. While USB
  debugging is on, adbd also listens on port 5555 (plaintext, `service.adb.tcp.port=5555`), across reboots;
  Wireless debugging switches itself off at every boot. Revoking the authorizations drops the ADB session at once,
  so switch USB debugging off with the remote afterwards; `tools/adb-closed.py <tv ip>` then reported 5555 closed,
  also after a reboot.
- **Standby:** right after it is switched off the set stays reachable on the network (Low Power Standby), and the
  phone-remote protocol (`com.google.android.tv.remote.service`) can switch it back on. After some hours it drops
  into a deeper standby where the Wi-Fi chip answers only ARP; a Wake-on-LAN magic packet to its Wi-Fi MAC brings
  the network back within a second (the screen stays off), after which the remote protocol works again. Over that
  protocol this firmware honours only `KEYCODE_POWER` for power, not `KEYCODE_WAKEUP` or `KEYCODE_SLEEP`.
- **`com.google.android.tungsten.setupwraith` owns the saved Wi-Fi network** on this set
  (`dumpsys wifi | grep -o 'cname=[^ ]*'`). It does not claim Home here, but do not disable it.

## The launcher

`launcher/build-and-install.sh` installed the launcher, confirmed it as Home and then disabled
`com.google.android.tvlauncher`; Home moved at once and stayed after a reboot. HOME was claimed only by the stock
launcher and `com.android.tv.settings/.system.FallbackHome` beforehand.

The HDMI ports are `com.mediatek.tvinput/.hdmi.HDMIInputService/HW5` to `HW8` for HDMI 1 to 4. For a set used
mostly as a computer monitor, `boot_to_live_tv` with a `launch_actions` input target opens that port after every
boot (the factory manager's flash comes after it and the input stays in front):

```xml
<string-array name="dock_apps">
    <item>com.mediatek.wwtv.tvcenter</item>
    ...
</string-array>
<bool name="boot_to_live_tv">true</bool>
<string-array name="launch_actions">
    <item>com.mediatek.wwtv.tvcenter=input:com.mediatek.tvinput/.hdmi.HDMIInputService/HW6</item>
</string-array>
```

Remove `com.mediatek.wwtv.tvcenter` from `hidden_apps` when it is in the dock; `app_labels` can rename the tile.

## Undo

`TV_HOST=<tv ip> tools/restore.sh examples/haier-s4-50/debloat.txt com.google.android.tvlauncher`
