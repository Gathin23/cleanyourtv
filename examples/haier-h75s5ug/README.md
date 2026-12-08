# Haier H75S5UG (Android TV 14)

A 75-inch Haier on the Haier/CVTE `dupont` platform (product `HaierATVT32DVB`), MediaTek m7332, Android TV 14,
firmware UKNV.260408.001, about 1.4 GB of RAM. The [platform note](../../docs/devices/haier-haieratvt32dvb.md)
describes the same product and build on a unit that had been modified before it was probed; this set was cleaned
from stock, with a backup first, a press on the real remote after each of four batches, and two reboots. The
[Candy sibling](../candy-android-tv-dvb/debloat.txt) shares most of its Haier and CVTE packages.

## What was different on this set

- **Keep `com.haier.apps`.** The remote's Shahid button runs through `com.haier.apps/.ShahidActivity`, so
  disabling it as a promo app, as other Haier lists do, leaves that button dead.
- **The remote, traced button by button:**

  | Button | Handled by |
  |---|---|
  | Netflix (`KEYCODE_STEM_1`) | `com.mediatek.tv.service` (NetflixKeyReceiver) |
  | Blue house (`KEYCODE_MEDIA_EJECT`) | MediaTek hotkey dispatcher → `com.haier.apps/.EvoSmartActivity` → a Zeasn privacy screen |
  | Shahid | `com.haier.apps/.ShahidActivity` |
  | TV, Input | `com.mediatek.wwtv.tvcenter` |
  | Gear, bookmark | `com.haier.tv.hmagicboard` |

  The blue house button opens nothing useful by default; `app_keys` with `KEYCODE_MEDIA_EJECT` and the key helper
  can point it at an app.
- **`set-home-activity` alone does not move Home.** It prints Success and changes nothing while
  `com.google.android.tvlauncher` is enabled, because that launcher holds HOME at priority 2.
  `launcher/build-and-install.sh` disables it after confirming the new launcher, and Home moves then.
- **`com.google.android.tvrecommendations` comes back at every boot**, with the boot-time app manager already off.
  It stays in the list: with the stock home disabled it has nothing to show.
- **`com.at.factory.factorymanager` flashes on screen for under a second at boot.** Checked after both reboots:
  factory mode is off and nothing was changed by it. It is the firmware's own boot behaviour.
- **Wireless debugging turns itself off at every boot**, while Network debugging (port 5555) stays on. Switch it
  off when you are done and check with `tools/adb-closed.py <tv ip>`.
- **Memory:** the stock home used 106.5 MB and the CleanYourTV launcher about 58 MB.

## Undo

`TV_HOST=<tv ip> tools/restore.sh examples/haier-h75s5ug/debloat.txt com.google.android.tvlauncher`
